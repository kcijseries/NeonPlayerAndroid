package app.neonplayer.playback

import android.graphics.drawable.Icon
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import app.neonplayer.R
import app.neonplayer.data.Prefs

/** Quick Settings tile: tap to play / pause (starts a shuffle of the library when nothing is queued). */
class PlayTileService : TileService() {
    override fun onStartListening() = refresh()

    override fun onClick() {
        val p = PlayerHolder.player
        if (p != null && p.mediaItemCount > 0) {
            if (p.isPlaying) p.pause() else { p.prepare(); p.play() }
        } else {
            Actions.send(this, Actions.TOGGLE)
        }
        refresh()
    }

    private fun refresh() {
        val tile = qsTile ?: return
        val prefs = Prefs(this)
        val playing = PlayerHolder.player?.isPlaying ?: prefs.widgetPlaying
        tile.state = if (playing) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.label = getString(R.string.app_name)
        tile.subtitle = prefs.widgetTitle.ifBlank { null }
        tile.icon = Icon.createWithResource(this, if (playing) R.drawable.ic_pause else R.drawable.ic_play)
        tile.updateTile()
    }
}
