package app.neonplayer.playback

import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer

/** Process-wide sleep timer. Must be driven from the main thread (the player's application thread). */
object SleepTimer {
    private val player: ExoPlayer? get() = PlayerHolder.player

    var remainingMs by mutableLongStateOf(0L)
        private set
    var endOfTrack by mutableStateOf(false)
        private set
    val active: Boolean get() = remainingMs > 0 || endOfTrack

    private val handler = Handler(Looper.getMainLooper())
    private val tick = object : Runnable {
        override fun run() {
            remainingMs -= 1000
            if (remainingMs <= 0) {
                remainingMs = 0
                player?.pause()
            } else {
                handler.postDelayed(this, 1000)
            }
        }
    }
    private val eotListener = object : Player.Listener {
        override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
            if (reason == Player.PLAY_WHEN_READY_CHANGE_REASON_END_OF_MEDIA_ITEM) cancel()
        }
    }

    fun startMinutes(min: Int) {
        cancel()
        remainingMs = min * 60_000L
        handler.postDelayed(tick, 1000)
    }

    fun startEndOfTrack() {
        cancel()
        val p = player ?: return
        p.pauseAtEndOfMediaItems = true
        p.addListener(eotListener)
        endOfTrack = true
    }

    fun cancel() {
        handler.removeCallbacks(tick)
        remainingMs = 0
        if (endOfTrack) {
            player?.pauseAtEndOfMediaItems = false
            player?.removeListener(eotListener)
            endOfTrack = false
        }
    }
}
