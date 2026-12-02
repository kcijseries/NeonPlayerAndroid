package app.neonplayer.playback

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import app.neonplayer.data.Prefs
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Overlapping crossfade between consecutive queue items using a short-lived second player.
 *
 *  idle -> prepared: a few seconds before the fade, the helper player loads the same item, paused,
 *                    positioned at the instant the fade will start
 *  prepared -> fading: helper starts (fading out) while the main player jumps to the next item (fading in)
 *
 * Equal-power curves; with crossfade off (0 s) playback stays natively gapless.
 */
class Crossfader(private val ctx: Context, private val main: ExoPlayer, private val prefs: Prefs) {
    private enum class S { IDLE, PREPARED, FADING }

    private val handler = Handler(Looper.getMainLooper())
    private var fader: ExoPlayer? = null
    private var state = S.IDLE
    private var itemId: String? = null
    private var fadeStart = 0L
    private var fadeMs = 0L
    private var outgoingRg = 1f
    private var selfTransition = false
    private var released = false

    private val tick = object : Runnable {
        override fun run() {
            if (released) return
            try { step() } catch (e: Exception) { cancel() }
            handler.postDelayed(this, if (state == S.FADING) 40L else 150L)
        }
    }

    init {
        main.addListener(object : Player.Listener {
            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                if (selfTransition) selfTransition = false else if (state != S.IDLE) cancel()
            }
            override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
                if (!playWhenReady && state != S.IDLE) cancel()
            }
        })
        handler.post(tick)
    }

    private fun step() {
        val sec = prefs.crossfadeSec
        if (sec <= 0) { if (state != S.IDLE) cancel(); return }
        val ms = sec * 1000L
        when (state) {
            S.IDLE -> {
                if (!main.isPlaying || !main.hasNextMediaItem() || main.repeatMode == Player.REPEAT_MODE_ONE ||
                    main.pauseAtEndOfMediaItems) return
                val dur = main.duration
                if (dur == C.TIME_UNSET || dur < ms * 3) return
                val remain = dur - main.currentPosition
                if (remain in (ms + 1)..(ms + 4000)) prepare(dur - ms)
            }
            S.PREPARED -> {
                if (main.currentMediaItem?.mediaId != itemId) { cancel(); return }
                val dur = main.duration
                if (dur == C.TIME_UNSET) { cancel(); return }
                if (dur - main.currentPosition <= ms) startFade(ms)
            }
            S.FADING -> updateFade()
        }
    }

    private fun prepare(startPos: Long) {
        val item = main.currentMediaItem ?: return
        val f = fader ?: ExoPlayer.Builder(ctx)
            .setAudioAttributes(
                AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MUSIC).build(),
                false)
            .build().also { fader = it }
        f.volume = 0f
        f.setMediaItem(item, startPos)
        f.prepare()
        f.playWhenReady = false
        itemId = item.mediaId
        state = S.PREPARED
    }

    private fun startFade(ms: Long) {
        val f = fader ?: run { cancel(); return }
        outgoingRg = VolumeMixer.rg
        f.seekTo(main.currentPosition)
        f.volume = outgoingRg
        f.play()
        fadeMs = ms
        fadeStart = SystemClock.elapsedRealtime()
        state = S.FADING
        VolumeMixer.fade = 0f
        VolumeMixer.apply()
        selfTransition = true
        main.seekToNext()
    }

    private fun updateFade() {
        val t = ((SystemClock.elapsedRealtime() - fadeStart).toFloat() / fadeMs).coerceIn(0f, 1f)
        VolumeMixer.fade = sin(t * PI.toFloat() / 2f)
        VolumeMixer.apply()
        fader?.volume = outgoingRg * cos(t * PI.toFloat() / 2f)
        if (t >= 1f) cancel()
    }

    private fun cancel() {
        state = S.IDLE
        itemId = null
        selfTransition = false
        fader?.let { try { it.stop(); it.clearMediaItems() } catch (_: Exception) {} }
        VolumeMixer.fade = 1f
        VolumeMixer.apply()
    }

    fun release() {
        released = true
        handler.removeCallbacks(tick)
        fader?.release()
        fader = null
        VolumeMixer.fade = 1f
    }
}
