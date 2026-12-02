package app.neonplayer

import android.app.Application
import android.content.ComponentName
import android.widget.Toast
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import android.content.Intent
import android.net.Uri
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import app.neonplayer.data.FolderNode
import app.neonplayer.data.Kind
import app.neonplayer.data.Library
import app.neonplayer.data.LibraryLoader
import app.neonplayer.data.Playlist
import app.neonplayer.data.Prefs
import app.neonplayer.data.Tile
import app.neonplayer.data.Track
import app.neonplayer.lyrics.LyricsRepo
import app.neonplayer.playback.PlaybackService
import app.neonplayer.playback.ReplayGain
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.launch

enum class Mode { FOLDERS, ARTISTS, ALBUMS, GENRES, PLAYLISTS, FAVORITES, RECENT }

fun Track.toItem(): MediaItem = MediaItem.Builder()
    .setMediaId(id.toString())
    .setUri(uri)
    .setRequestMetadata(MediaItem.RequestMetadata.Builder().setMediaUri(uri).build())
    .setMediaMetadata(
        MediaMetadata.Builder()
            .setTitle(title)
            .setArtist(artist.ifBlank { null })
            .setAlbumTitle(album.ifBlank { null })
            .setArtworkUri(uri)          // resolved to the embedded cover by ArtworkLoader
            .build())
    .build()

class AppViewModel(private val app: Application) : AndroidViewModel(app) {
    val prefs = Prefs(app)

    // --- library ---
    var library by mutableStateOf<Library?>(null)
    var loading by mutableStateOf(false)

    // --- navigation ---
    var mode by mutableStateOf(Mode.FOLDERS)
    val folderStack = mutableStateListOf<FolderNode>()
    var openTile by mutableStateOf<Tile?>(null)
    var query by mutableStateOf("")
    var showPlayer by mutableStateOf(false)
    var listMode by mutableStateOf(prefs.listMode)
    var uiScale by mutableIntStateOf(prefs.uiScale)
    var resume by mutableStateOf(prefs.resume)
    var crossfadeSec by mutableIntStateOf(prefs.crossfadeSec)
    var rgMode by mutableIntStateOf(prefs.rgMode)
    var lyricsTree by mutableStateOf(prefs.lyricsTree)

    // --- playback state (mirrors the MediaController) ---
    private var future: ListenableFuture<MediaController>? = null
    var controller by mutableStateOf<MediaController?>(null)
    var queue by mutableStateOf<List<Track>>(emptyList())
    var queueIndex by mutableIntStateOf(-1)
    var nowTrack by mutableStateOf<Track?>(null)
    var isPlaying by mutableStateOf(false)
    var shuffle by mutableStateOf(false)
    var repeat by mutableIntStateOf(Player.REPEAT_MODE_OFF)

    var favorites by mutableStateOf(prefs.favorites)
    var playlists by mutableStateOf(prefs.playlists)

    private var restored = false

    private val listener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) { syncFrom(player) }
    }

    init { connect() }

    private fun connect() {
        val token = SessionToken(app, ComponentName(app, PlaybackService::class.java))
        val f = MediaController.Builder(app, token).buildAsync()
        future = f
        f.addListener({
            val c = try { f.get() } catch (e: Exception) { null } ?: return@addListener
            c.addListener(listener)
            controller = c
            syncFrom(c)
            maybeRestore()
        }, ContextCompat.getMainExecutor(app))
    }

    override fun onCleared() {
        controller?.removeListener(listener)
        future?.let { MediaController.releaseFuture(it) }
        super.onCleared()
    }

    private fun syncFrom(p: Player) {
        val lib = library
        val list = ArrayList<Track>(p.mediaItemCount)
        for (i in 0 until p.mediaItemCount) {
            val id = p.getMediaItemAt(i).mediaId.toLongOrNull() ?: continue
            lib?.byId?.get(id)?.let { list.add(it) }
        }
        queue = list
        queueIndex = p.currentMediaItemIndex
        nowTrack = p.currentMediaItem?.mediaId?.toLongOrNull()?.let { lib?.byId?.get(it) }
        isPlaying = p.isPlaying
        shuffle = p.shuffleModeEnabled
        repeat = p.repeatMode
    }

    // --- library ---
    fun loadLibrary() {
        if (loading) return
        loading = true
        viewModelScope.launch {
            val tracks = try { LibraryLoader.load(app) } catch (e: Exception) { emptyList() }
            library = Library(tracks)
            loading = false
            controller?.let { syncFrom(it) }
            maybeRestore()
        }
    }

    private fun maybeRestore() {
        val c = controller ?: return
        val lib = library ?: return
        if (restored) return
        restored = true
        if (!prefs.resume || c.mediaItemCount > 0) return
        val tracks = prefs.queueIds.mapNotNull { lib.byId[it] }
        if (tracks.isEmpty()) return
        c.setMediaItems(tracks.map { it.toItem() }, prefs.queueIndex.coerceIn(0, tracks.size - 1), prefs.queuePos)
        c.prepare()
    }

    fun saveSession() {
        val c = controller ?: return
        if (c.mediaItemCount == 0) return
        prefs.queueIds = queue.map { it.id }
        prefs.queueIndex = c.currentMediaItemIndex
        prefs.queuePos = c.currentPosition
    }

    // --- navigation ---
    fun navigateToMode(m: Mode) {
        mode = m
        folderStack.clear()
        openTile = null
        query = ""
    }

    fun goBack(): Boolean = when {
        query.isNotEmpty() -> { query = ""; true }
        openTile != null -> { openTile = null; true }
        folderStack.isNotEmpty() -> { folderStack.removeAt(folderStack.lastIndex); true }
        else -> false
    }

    val canGoBack: Boolean get() = query.isNotEmpty() || openTile != null || folderStack.isNotEmpty()

    fun updateListMode(v: Boolean) { listMode = v; prefs.listMode = v }
    fun setScale(v: Int) { uiScale = v; prefs.uiScale = v }
    fun setResumeOn(v: Boolean) { resume = v; prefs.resume = v }
    fun setCrossfade(sec: Int) { crossfadeSec = sec; prefs.crossfadeSec = sec }
    fun updateReplayGainMode(m: Int) { rgMode = m; prefs.rgMode = m; ReplayGain.reapply() }
    fun setLyricsTree(uri: Uri?) {
        if (uri != null) {
            try {
                app.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } catch (_: Exception) {}
        }
        lyricsTree = uri?.toString() ?: ""
        prefs.lyricsTree = lyricsTree
        LyricsRepo.invalidate()
    }

    // --- playback ---
    fun play(tracks: List<Track>, index: Int = 0, shuffleOn: Boolean? = null) {
        val c = controller ?: return
        if (tracks.isEmpty()) return
        shuffleOn?.let { c.shuffleModeEnabled = it }
        c.setMediaItems(tracks.map { it.toItem() }, index.coerceIn(0, tracks.size - 1), 0L)
        c.prepare()
        c.play()
    }

    fun playShuffled(tracks: List<Track>) {
        if (tracks.isEmpty()) return
        play(tracks, (tracks.indices).random(), shuffleOn = true)
    }

    fun enqueue(tracks: List<Track>, next: Boolean = false) {
        val c = controller ?: return
        if (tracks.isEmpty()) return
        val items = tracks.map { it.toItem() }
        if (c.mediaItemCount == 0) {
            c.setMediaItems(items); c.prepare()
        } else if (next) {
            c.addMediaItems(c.currentMediaItemIndex + 1, items)
        } else {
            c.addMediaItems(items)
        }
        toast(app.getString(R.string.tracks_added, tracks.size))
    }

    fun jumpTo(index: Int) {
        val c = controller ?: return
        c.seekToDefaultPosition(index)
        c.play()
    }

    fun removeFromQueue(index: Int) { controller?.removeMediaItem(index) }

    /** Drag-to-reorder: updates the visible list immediately, then the player. */
    fun moveInQueue(from: Int, to: Int) {
        val c = controller ?: return
        if (from == to || from !in queue.indices || to !in queue.indices) return
        val l = queue.toMutableList()
        l.add(to, l.removeAt(from))
        queue = l
        queueIndex = when {
            queueIndex == from -> to
            from < queueIndex && to >= queueIndex -> queueIndex - 1
            from > queueIndex && to <= queueIndex -> queueIndex + 1
            else -> queueIndex
        }
        c.moveMediaItem(from, to)
    }

    fun moveToTop(index: Int) {
        val c = controller ?: return
        val target = (c.currentMediaItemIndex + 1).coerceAtMost(c.mediaItemCount - 1)
        if (index != target && index != c.currentMediaItemIndex) c.moveMediaItem(index, target)
    }

    fun clearQueue() { controller?.run { stop(); clearMediaItems() } }

    fun stopAndClose() {
        clearQueue()
        showPlayer = false
    }

    fun togglePlay() {
        val c = controller ?: return
        if (c.isPlaying) c.pause() else {
            if (c.playbackState == Player.STATE_IDLE) c.prepare()
            c.play()
        }
    }

    fun toggleShuffle() { controller?.let { it.shuffleModeEnabled = !it.shuffleModeEnabled } }

    fun cycleRepeat() {
        controller?.let {
            it.repeatMode = when (it.repeatMode) {
                Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
                Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
                else -> Player.REPEAT_MODE_OFF
            }
        }
    }

    fun seekTo(ms: Long) { controller?.seekTo(ms) }

    // --- favorites / playlists ---
    fun toggleFavorite(t: Track) {
        favorites = if (t.id in favorites) favorites - t.id else favorites + t.id
        prefs.favorites = favorites
    }

    fun savePlaylist(name: String) {
        val n = name.trim()
        if (n.isEmpty() || queue.isEmpty()) return
        playlists = playlists.filter { it.name != n } + Playlist(n, queue.map { it.id })
        prefs.playlists = playlists
        toast(app.getString(R.string.saved_playlist, n))
    }

    fun deletePlaylist(name: String) {
        playlists = playlists.filter { it.name != name }
        prefs.playlists = playlists
        if (openTile?.key == "playlist:$name") openTile = null
    }

    fun playlistTiles(): List<Tile> {
        val lib = library ?: return emptyList()
        return playlists.map { p ->
            val tracks = p.ids.mapNotNull { lib.byId[it] }
            Tile("playlist:${p.name}", Kind.PLAYLIST, p.name, "", false, tracks)
        }
    }

    fun favoriteTracks(): List<Track> {
        val lib = library ?: return emptyList()
        return favorites.mapNotNull { lib.byId[it] }.sortedBy { it.title.lowercase() }
    }

    private fun toast(s: String) = Toast.makeText(app, s, Toast.LENGTH_SHORT).show()
}
