package app.neonplayer.playback

import android.media.audiofx.Equalizer
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import app.neonplayer.data.Prefs

/** System equalizer bound to the player's audio session; state is observable from Compose. */
object EqController {
    var available by mutableStateOf(false)
        private set
    var enabled by mutableStateOf(false)
        private set
    val levels = mutableStateListOf<Int>()          // millibels per band
    var freqsHz: List<Int> = emptyList()
        private set
    var minLevel = -1500
        private set
    var maxLevel = 1500
        private set
    var presets: List<String> = emptyList()
        private set

    private var eq: Equalizer? = null
    private var prefs: Prefs? = null

    fun attach(p: ExoPlayer, prefs: Prefs) {
        this.prefs = prefs
        p.addListener(object : Player.Listener {
            override fun onAudioSessionIdChanged(audioSessionId: Int) { create(audioSessionId) }
        })
        create(p.audioSessionId)
    }

    private fun create(sessionId: Int) {
        try { eq?.release() } catch (_: Exception) {}
        eq = null
        available = false
        if (sessionId == C.AUDIO_SESSION_ID_UNSET || sessionId == 0) return
        try {
            val e = Equalizer(0, sessionId)
            val bands = e.numberOfBands.toInt()
            val range = e.bandLevelRange
            minLevel = range[0].toInt(); maxLevel = range[1].toInt()
            freqsHz = (0 until bands).map { e.getCenterFreq(it.toShort()) / 1000 }
            presets = (0 until e.numberOfPresets.toInt()).map { e.getPresetName(it.toShort()) }
            val saved = prefs?.eqLevels ?: emptyList()
            levels.clear()
            for (b in 0 until bands) {
                val lv = saved.getOrNull(b)?.coerceIn(minLevel, maxLevel) ?: e.getBandLevel(b.toShort()).toInt()
                e.setBandLevel(b.toShort(), lv.toShort())
                levels.add(lv)
            }
            enabled = prefs?.eqEnabled ?: false
            e.enabled = enabled
            eq = e
            available = true
        } catch (ex: Exception) {
            available = false
        }
    }

    fun updateEnabled(on: Boolean) {
        enabled = on
        try { eq?.enabled = on } catch (_: Exception) {}
        prefs?.eqEnabled = on
    }

    fun setLevel(band: Int, mB: Int) {
        if (band !in levels.indices) return
        val v = mB.coerceIn(minLevel, maxLevel)
        levels[band] = v
        try { eq?.setBandLevel(band.toShort(), v.toShort()) } catch (_: Exception) {}
        prefs?.eqLevels = levels.toList()
    }

    fun usePreset(index: Int) {
        val e = eq ?: return
        try {
            e.usePreset(index.toShort())
            for (b in levels.indices) levels[b] = e.getBandLevel(b.toShort()).toInt()
            prefs?.eqLevels = levels.toList()
            updateEnabled(true)
        } catch (_: Exception) {}
    }

    fun reset() { for (b in levels.indices) setLevel(b, 0) }
}
