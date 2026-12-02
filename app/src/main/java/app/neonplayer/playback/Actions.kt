package app.neonplayer.playback

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.ContextCompat

/** Intent actions understood by [PlaybackService] (used by widgets, shortcuts and the QS tile). */
object Actions {
    const val TOGGLE = "app.neonplayer.action.TOGGLE"
    const val NEXT = "app.neonplayer.action.NEXT"
    const val PREV = "app.neonplayer.action.PREV"
    const val SHUFFLE_ALL = "app.neonplayer.action.SHUFFLE_ALL"
    const val SHUFFLE_FAVORITES = "app.neonplayer.action.SHUFFLE_FAVORITES"
    const val RESUME = "app.neonplayer.action.RESUME"
    const val PLAY_ALBUM = "app.neonplayer.action.PLAY_ALBUM"
    const val EXTRA_ID = "id"

    val ALL = setOf(TOGGLE, NEXT, PREV, SHUFFLE_ALL, SHUFFLE_FAVORITES, RESUME, PLAY_ALBUM)

    /** The data uri makes each (action, id) pair a distinct PendingIntent for app widgets. */
    fun intent(ctx: Context, action: String, id: Long = 0L): Intent =
        Intent(ctx, PlaybackService::class.java)
            .setAction(action)
            .setData(Uri.parse("neonplayer://$action/$id"))
            .putExtra(EXTRA_ID, id)

    fun send(ctx: Context, action: String, id: Long = 0L) {
        ContextCompat.startForegroundService(ctx, intent(ctx, action, id))
    }
}
