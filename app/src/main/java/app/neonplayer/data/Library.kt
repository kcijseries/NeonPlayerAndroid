package app.neonplayer.data

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class Track(
    val id: Long,
    val uri: Uri,
    val title: String,
    val artist: String,      // "" when unknown (UI shows a localized label)
    val album: String,
    val albumId: Long,
    val genre: String,       // "" when unknown
    val durationMs: Long,
    val folder: String,      // MediaStore RELATIVE_PATH, e.g. "Music/Rock/Album/"
    val dateAdded: Long,     // seconds
    val trackNo: Int,        // disc*1000 + track
    val fileName: String = "", // DISPLAY_NAME, e.g. "01 Song.flac"
) {
    val number: Int get() = trackNo % 1000
}

enum class Kind { FOLDER, ARTIST, ALBUM, GENRE, PLAYLIST }

/** A browsable tile: an album, artist, genre, playlist or folder. */
data class Tile(
    val key: String,
    val kind: Kind,
    val title: String,          // "" -> localized "unknown" label in the UI
    val sub: String,
    val various: Boolean,
    val tracks: List<Track>,
    val node: FolderNode? = null,
) {
    val cover: Track? get() = tracks.firstOrNull()
}

class FolderNode(val name: String, val path: String) {
    val children = LinkedHashMap<String, FolderNode>()
    val tracks = ArrayList<Track>()
    private var cached: List<Track>? = null

    /** All tracks in this folder and below. */
    fun all(): List<Track> = cached ?: buildList {
        addAll(tracks)
        children.values.forEach { addAll(it.all()) }
    }.also { cached = it }
}

class Library(val tracks: List<Track>) {
    val byId: Map<Long, Track> = tracks.associateBy { it.id }

    val albums: List<Tile>
    val artists: List<Tile>
    val genres: List<Tile>
    val recent: List<Tile>
    val start: FolderNode

    init {
        val ci = compareBy<Tile, String>(String.CASE_INSENSITIVE_ORDER) { it.title }
        albums = tracks.groupBy { if (it.albumId > 0) "id:${it.albumId}" else "n:${it.album.lowercase()}" }
            .map { (k, list) ->
                val sorted = list.sortedBy { it.trackNo }
                val names = sorted.map { it.artist }.distinct()
                Tile("album:$k", Kind.ALBUM, sorted.first().album, names.firstOrNull() ?: "", names.size > 1, sorted)
            }.sortedWith(ci)
        artists = tracks.groupBy { it.artist.lowercase() }
            .map { (k, list) ->
                Tile("artist:$k", Kind.ARTIST, list.first().artist, "", false,
                    list.sortedWith(compareBy({ it.album.lowercase() }, { it.trackNo })))
            }.sortedWith(ci)
        genres = tracks.groupBy { it.genre.lowercase() }
            .map { (k, list) ->
                Tile("genre:$k", Kind.GENRE, list.first().genre, "", false,
                    list.sortedWith(compareBy({ it.artist.lowercase() }, { it.album.lowercase() }, { it.trackNo })))
            }.sortedWith(ci)
        recent = albums.sortedByDescending { t -> t.tracks.maxOf { it.dateAdded } }.take(100)

        val root = FolderNode("", "")
        for (t in tracks) {
            var n = root
            val parts = t.folder.split('/').filter { it.isNotEmpty() }
            var path = ""
            for (p in parts) {
                path += "$p/"
                n = n.children.getOrPut(p) { FolderNode(p, path) }
            }
            n.tracks.add(t)
        }
        var s = root
        // skip empty single-child wrapper folders such as "Music/"
        while (s.tracks.isEmpty() && s.children.size == 1) s = s.children.values.first()
        start = s
    }

    fun folderTiles(node: FolderNode): List<Tile> =
        node.children.values.sortedWith(compareBy<FolderNode, String>(String.CASE_INSENSITIVE_ORDER) { it.name })
            .map { Tile("folder:${it.path}", Kind.FOLDER, it.name, "", false, it.all(), it) }
}

object LibraryLoader {
    suspend fun load(ctx: Context): List<Track> = withContext(Dispatchers.IO) { loadBlocking(ctx) }

    /** Synchronous variant for services / widgets (call off the main thread). */
    fun loadBlocking(ctx: Context): List<Track> {
        val out = ArrayList<Track>()
        val collection = MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        val proj = arrayOf(
            MediaStore.Audio.Media._ID, MediaStore.Audio.Media.TITLE, MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM, MediaStore.Audio.Media.ALBUM_ID, MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.RELATIVE_PATH, MediaStore.Audio.Media.DATE_ADDED,
            MediaStore.Audio.Media.TRACK, MediaStore.Audio.Media.GENRE, MediaStore.Audio.Media.DISPLAY_NAME,
        )
        val sel = "${MediaStore.Audio.Media.IS_MUSIC} != 0"
        ctx.contentResolver.query(collection, proj, sel, null,
            "${MediaStore.Audio.Media.ALBUM} COLLATE NOCASE ASC, ${MediaStore.Audio.Media.TRACK} ASC")?.use { c ->
            val iId = c.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
            val iTitle = c.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
            val iArtist = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
            val iAlbum = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
            val iAlbumId = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
            val iDur = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
            val iPath = c.getColumnIndexOrThrow(MediaStore.Audio.Media.RELATIVE_PATH)
            val iDate = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_ADDED)
            val iTrack = c.getColumnIndexOrThrow(MediaStore.Audio.Media.TRACK)
            val iGenre = c.getColumnIndexOrThrow(MediaStore.Audio.Media.GENRE)
            val iName = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DISPLAY_NAME)
            while (c.moveToNext()) {
                val id = c.getLong(iId)
                out.add(Track(
                    id = id,
                    uri = ContentUris.withAppendedId(collection, id),
                    title = clean(c.getString(iTitle)) ?: "?",
                    artist = clean(c.getString(iArtist)) ?: "",
                    album = clean(c.getString(iAlbum)) ?: "",
                    albumId = c.getLong(iAlbumId),
                    genre = clean(c.getString(iGenre)) ?: "",
                    durationMs = c.getLong(iDur),
                    folder = c.getString(iPath) ?: "",
                    dateAdded = c.getLong(iDate),
                    trackNo = c.getInt(iTrack),
                    fileName = c.getString(iName) ?: "",
                ))
            }
        }
        return out
    }

    private fun clean(s: String?): String? =
        s?.trim()?.takeIf { it.isNotEmpty() && it != MediaStore.UNKNOWN_STRING }
}
