package app.neonplayer.playback

import android.content.Context
import android.os.Bundle
import android.os.SystemClock
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import app.neonplayer.R
import app.neonplayer.data.Library
import app.neonplayer.data.LibraryLoader
import app.neonplayer.data.Prefs
import app.neonplayer.data.Tile
import app.neonplayer.data.Track
import app.neonplayer.toItem

/**
 * Media browse tree for Android Auto, Bluetooth car kits, Wear OS and other MediaBrowser clients.
 * Ids: "root", "albums", "artists", "playlists", "favorites", "recent", "<tile.key>", "playlist:<name>",
 * and plain numeric strings for tracks.
 */
class BrowseTree(private val ctx: Context) {
    private val prefs = Prefs(ctx)
    @Volatile private var cache: Library? = null
    @Volatile private var cachedAt = 0L

    /** Blocking; call from a background thread. Cached for a minute. */
    fun library(): Library {
        val c = cache
        val now = SystemClock.elapsedRealtime()
        if (c != null && now - cachedAt < 60_000) return c
        return Library(LibraryLoader.loadBlocking(ctx)).also { cache = it; cachedAt = now }
    }

    fun root(): MediaItem = folder("root", ctx.getString(R.string.app_name))

    fun item(id: String): MediaItem? {
        if (id == "root") return root()
        id.toLongOrNull()?.let { tid -> return library().byId[tid]?.let { trackItem(it, null) } }
        return when (id) {
            "albums" -> folder(id, ctx.getString(R.string.nav_albums))
            "artists" -> folder(id, ctx.getString(R.string.nav_artists))
            "playlists" -> folder(id, ctx.getString(R.string.nav_playlists))
            "favorites" -> folder(id, ctx.getString(R.string.nav_favorites))
            "recent" -> folder(id, ctx.getString(R.string.nav_recent))
            else -> tile(id)?.let { folder(id, it.title, it.sub) }
        }
    }

    fun children(parent: String): List<MediaItem> {
        val lib = library()
        return when (parent) {
            "root" -> listOf(
                folder("albums", ctx.getString(R.string.nav_albums)),
                folder("artists", ctx.getString(R.string.nav_artists)),
                folder("playlists", ctx.getString(R.string.nav_playlists)),
                folder("favorites", ctx.getString(R.string.nav_favorites)),
                folder("recent", ctx.getString(R.string.nav_recent)),
            )
            "albums" -> lib.albums.map { folder(it.key, it.title.ifBlank { "?" }, it.sub) }
            "artists" -> lib.artists.map { folder(it.key, it.title.ifBlank { ctx.getString(R.string.unknown_artist) }) }
            "recent" -> lib.recent.map { folder(it.key, it.title.ifBlank { "?" }, it.sub) }
            "playlists" -> prefs.playlists.map { folder("playlist:${it.name}", it.name) }
            "favorites" -> prefs.favorites.mapNotNull { lib.byId[it] }
                .sortedBy { it.title.lowercase() }.map { trackItem(it, parent) }
            else -> tracksOf(parent).map { trackItem(it, parent) }
        }
    }

    private fun tile(key: String): Tile? {
        val lib = library()
        return lib.albums.firstOrNull { it.key == key } ?: lib.artists.firstOrNull { it.key == key }
    }

    private fun tracksOf(parent: String): List<Track> {
        val lib = library()
        if (parent.startsWith("playlist:")) {
            val name = parent.removePrefix("playlist:")
            return prefs.playlists.firstOrNull { it.name == name }?.ids?.mapNotNull { lib.byId[it] } ?: emptyList()
        }
        return tile(parent)?.tracks ?: emptyList()
    }

    /** Fills in the uri / metadata of items that a remote controller sent as bare media ids. */
    fun resolve(items: List<MediaItem>): List<MediaItem> {
        val lib = library()
        return items.map {
            val uri = it.requestMetadata.mediaUri ?: it.localConfiguration?.uri
            if (uri != null) {
                it.buildUpon().setUri(uri).build()
            } else {
                it.mediaId.toLongOrNull()?.let { id -> lib.byId[id]?.toItem() } ?: it
            }
        }
    }

    private fun folder(id: String, title: String, sub: String? = null): MediaItem = MediaItem.Builder()
        .setMediaId(id)
        .setMediaMetadata(
            MediaMetadata.Builder()
                .setTitle(title)
                .setSubtitle(sub?.ifBlank { null })
                .setIsBrowsable(true)
                .setIsPlayable(false)
                .setMediaType(MediaMetadata.MEDIA_TYPE_FOLDER_MIXED)
                .build())
        .build()

    private fun trackItem(t: Track, parent: String?): MediaItem {
        val base = t.toItem()
        val md = base.mediaMetadata.buildUpon()
            .setIsBrowsable(false)
            .setIsPlayable(true)
            .setMediaType(MediaMetadata.MEDIA_TYPE_MUSIC)
            .setExtras(Bundle().apply { if (parent != null) putString("parent", parent) })
            .build()
        return base.buildUpon().setMediaMetadata(md).build()
    }
}
