package app.neonplayer.playback

import android.os.SystemClock
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Pass-through audio processor that computes a real-time 44-band spectrum (log-spaced 40 Hz..16 kHz,
 * +3 dB/octave tilt, -75..-5 dB window) - the same analysis the desktop NeonPlayer engine used.
 * Audio is not modified. The UI polls [levels]; [stamp] tells how fresh they are.
 */
@UnstableApi
object SpectrumTap : BaseAudioProcessor() {
    const val BANDS = 44
    private const val N = 2048

    @Volatile var levels: FloatArray = FloatArray(BANDS)
    @Volatile var stamp: Long = 0L

    private val ring = FloatArray(N)
    private var wpos = 0
    private var channels = 2
    private var isFloat = false
    private var lastCompute = 0L

    private val window = FloatArray(N) { (0.5 - 0.5 * cos(2.0 * PI * it / N)).toFloat() }
    private val cosT = FloatArray(N / 2) { cos(2.0 * PI * it / N).toFloat() }
    private val sinT = FloatArray(N / 2) { (-sin(2.0 * PI * it / N)).toFloat() }
    private val re = FloatArray(N)
    private val im = FloatArray(N)
    private var lo = IntArray(BANDS)
    private var hi = IntArray(BANDS)
    private var tilt = FloatArray(BANDS)

    fun fresh(): FloatArray? = if (SystemClock.uptimeMillis() - stamp < 300) levels else null

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT && inputAudioFormat.encoding != C.ENCODING_PCM_FLOAT) {
            return AudioProcessor.AudioFormat.NOT_SET      // stay inactive for unsupported formats
        }
        isFloat = inputAudioFormat.encoding == C.ENCODING_PCM_FLOAT
        channels = max(1, inputAudioFormat.channelCount)
        setup(inputAudioFormat.sampleRate)
        return inputAudioFormat
    }

    private fun setup(sr: Int) {
        val top = min(16000.0, sr / 2.0 - 1.0)
        val edges = DoubleArray(BANDS + 1) { 40.0 * (top / 40.0).pow(it.toDouble() / BANDS) }
        val bins = N / 2 + 1
        val idx = IntArray(BANDS + 1) { i ->
            // first FFT bin whose centre frequency >= edge (numpy.searchsorted equivalent)
            min(bins, kotlin.math.ceil(edges[i] * N / sr).toInt())
        }
        for (i in 1..BANDS) if (idx[i] < idx[i - 1]) idx[i] = idx[i - 1]    // running maximum
        for (b in 0 until BANDS) {
            lo[b] = min(idx[b], bins - 1)
            hi[b] = min(bins, max(idx[b + 1], lo[b] + 1))
            val mid = sqrt(edges[b] * edges[b + 1])
            tilt[b] = (3.0 * (kotlin.math.ln(mid / 1000.0) / kotlin.math.ln(2.0))).toFloat()
        }
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val size = inputBuffer.remaining()
        if (size == 0) return
        feed(inputBuffer.duplicate().order(ByteOrder.nativeOrder()))
        val out = replaceOutputBuffer(size)
        out.put(inputBuffer)
        out.flip()
        val now = SystemClock.uptimeMillis()
        if (now - lastCompute >= 25) {
            lastCompute = now
            compute(now)
        }
    }

    private fun feed(b: ByteBuffer) {
        val bytesPerSample = if (isFloat) 4 else 2
        val frame = bytesPerSample * channels
        var frames = b.remaining() / frame
        while (frames-- > 0) {
            var sum = 0f
            for (c in 0 until channels) sum += if (isFloat) b.getFloat() else b.getShort() / 32768f
            ring[wpos] = sum / channels
            wpos = (wpos + 1) and (N - 1)
        }
    }

    override fun onFlush() { ring.fill(0f); wpos = 0 }
    override fun onReset() { ring.fill(0f); wpos = 0; levels = FloatArray(BANDS) }

    private fun compute(now: Long) {
        for (i in 0 until N) {
            re[i] = ring[(wpos + i) and (N - 1)] * window[i]
            im[i] = 0f
        }
        fft()
        val out = FloatArray(BANDS)
        val norm = N / 4f
        for (b in 0 until BANDS) {
            var m = 0f
            for (k in lo[b] until hi[b]) {
                val mag = sqrt(re[k] * re[k] + im[k] * im[k]) / norm
                if (mag > m) m = mag
            }
            val db = 20f * log10(m + 1e-6f) + tilt[b]
            out[b] = ((db + 75f) / 70f).coerceIn(0f, 1f)
        }
        levels = out
        stamp = now
    }

    /** In-place iterative radix-2 FFT over [re]/[im]. */
    private fun fft() {
        var j = 0
        for (i in 1 until N) {
            var bit = N shr 1
            while (j and bit != 0) { j = j xor bit; bit = bit shr 1 }
            j = j xor bit
            if (i < j) {
                val tr = re[i]; re[i] = re[j]; re[j] = tr
                val ti = im[i]; im[i] = im[j]; im[j] = ti
            }
        }
        var len = 2
        while (len <= N) {
            val half = len / 2
            val step = N / len
            var i = 0
            while (i < N) {
                var k = 0
                for (m in 0 until half) {
                    val wr = cosT[k]; val wi = sinT[k]
                    val a = i + m; val b = a + half
                    val xr = re[b] * wr - im[b] * wi
                    val xi = re[b] * wi + im[b] * wr
                    re[b] = re[a] - xr; im[b] = im[a] - xi
                    re[a] += xr; im[a] += xi
                    k += step
                }
                i += len
            }
            len = len shl 1
        }
    }
}
