package app.neonplayer.playback

import android.media.audiofx.LoudnessEnhancer
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.Tracks
import androidx.media3.exoplayer.ExoPlayer
import app.neonplayer.data.Prefs
import kotlin.math.log10
import kotlin.math.pow

/**
 * ReplayGain from file tags (ID3 TXXX, Vorbis comments, MP4 freeform atoms).
 * Negative gains lower the player volume; positive gains use a LoudnessEnhancer, limited by the peak tag.
 */
object ReplayGain {
    const val OFF = 0
    const val TRACK = 1
    const val ALBUM = 2

    private var prefs: Prefs? = null
    private var player: ExoPlayer? = null
    private var enhancer: LoudnessEnhancer? = null
    @Volatile private var tags: TagInfo? = null

    fun attach(p: ExoPlayer, prefs: Prefs) {
        this.player = p
        this.prefs = prefs
        p.addListener(object : Player.Listener {
            override fun onTracksChanged(tracks: Tracks) {
                tags = TagReader.read(tracks)
                NowMeta.update(p.currentMediaItem?.mediaId, tags)
                reapply()
            }
            override fun onAudioSessionIdChanged(audioSessionId: Int) { rebuildEnhancer(audioSessionId) }
        })
        rebuildEnhancer(p.audioSessionId)
    }

    private fun rebuildEnhancer(sessionId: Int) {
        try { enhancer?.release() } catch (_: Exception) {}
        enhancer = null
        if (sessionId == C.AUDIO_SESSION_ID_UNSET || sessionId == 0) return
        enhancer = try { LoudnessEnhancer(sessionId) } catch (e: Exception) { null }
    }

    fun reapply() {
        val mode = prefs?.rgMode ?: OFF
        val t = tags
        var gain: Float? = null
        var peak: Float? = null
        if (mode != OFF && t != null) {
            gain = if (mode == ALBUM) t.albumGain ?: t.trackGain else t.trackGain ?: t.albumGain
            peak = if (mode == ALBUM) t.albumPeak ?: t.trackPeak else t.trackPeak ?: t.albumPeak
        }
        var g = (gain ?: 0f).coerceIn(-30f, 15f)
        if (peak != null && peak > 0f) g = minOf(g, -20f * log10(peak))     // never clip
        if (g <= 0f) {
            VolumeMixer.rg = 10f.pow(g / 20f)
            setEnhancer(0)
        } else {
            VolumeMixer.rg = 1f
            setEnhancer((g * 100).toInt())
        }
        VolumeMixer.apply()
    }

    private fun setEnhancer(mB: Int) {
        val e = enhancer ?: return
        try {
            e.setTargetGain(mB)
            e.enabled = mB > 0
        } catch (_: Exception) {}
    }
}
