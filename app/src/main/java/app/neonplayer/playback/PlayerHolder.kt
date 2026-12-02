package app.neonplayer.playback

import androidx.media3.exoplayer.ExoPlayer

/** Process-wide handle to the service's player (service, UI, QS tile and effects all live in one process). */
object PlayerHolder {
    @Volatile var player: ExoPlayer? = null
}

/** Final player volume = ReplayGain factor x crossfade factor. */
object VolumeMixer {
    @Volatile var rg = 1f
    @Volatile var fade = 1f

    fun apply() {
        PlayerHolder.player?.volume = (rg * fade).coerceIn(0f, 1f)
    }
}
