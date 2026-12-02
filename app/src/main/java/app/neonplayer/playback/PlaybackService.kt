package app.neonplayer.playback

import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.service.quicksettings.TileService
import androidx.core.content.ContextCompat
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.session.LibraryResult
import androidx.media3.session.MediaLibraryService
import androidx.media3.session.MediaLibraryService.MediaLibrarySession
import androidx.media3.session.MediaSession
import app.neonplayer.MainActivity
import app.neonplayer.data.Library
import app.neonplayer.data.Prefs
import app.neonplayer.data.Track
import app.neonplayer.toItem
import androidx.glance.appwidget.updateAll
import app.neonplayer.widget.NowPlayingWidget
import com.google.common.collect.ImmutableList
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.MoreExecutors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.util.concurrent.Callable
import java.util.concurrent.Executors

/**
 * Background playback + media session + browse tree (Android Auto etc.).
 * Also handles the intent actions fired by widgets, shortcuts and the QS tile (see [Actions]).
 */
@UnstableApi
class PlaybackService : MediaLibraryService() {
    private var session: MediaLibrarySession? = null
    private lateinit var player: ExoPlayer
    private lateinit var prefs: Prefs
    private lateinit var tree: BrowseTree
    private var crossfader: Crossfader? = null
    private val exec = MoreExecutors.listeningDecorator(Executors.newSingleThreadExecutor())
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var lastSurface = Triple(-1L, false, "")

    override fun onCreate() {
        super.onCreate()
        prefs = Prefs(this)
        tree = BrowseTree(this)

        val renderers = object : DefaultRenderersFactory(this) {
            override fun buildAudioSink(
                context: Context,
                enableFloatOutput: Boolean,
                enableAudioTrackPlaybackParams: Boolean,
            ): AudioSink = DefaultAudioSink.Builder(context)
                .setEnableFloatOutput(enableFloatOutput)
                .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
                .setAudioProcessors(arrayOf<AudioProcessor>(SpectrumTap))
                .build()
        }
        player = ExoPlayer.Builder(this, renderers)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .build(), true)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_LOCAL)
            .build()
        PlayerHolder.player = player

        ReplayGain.attach(player, prefs)
        EqController.attach(player, prefs)
        crossfader = Crossfader(this, player, prefs)

        player.addListener(object : Player.Listener {
            override fun onEvents(p: Player, events: Player.Events) { publishSurfaces() }
        })

        val openApp = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)

        session = MediaLibrarySession.Builder(this, player, LibraryCallback())
            .setBitmapLoader(ArtworkLoader(this))
            .setSessionActivity(openApp)
            .build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaLibrarySession? = session

    // ------------------------------------------------------------------ widgets / tile / shortcuts

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action
        if (action != null && action in Actions.ALL) handleAction(action, intent.getLongExtra(Actions.EXTRA_ID, 0L))
        return super.onStartCommand(intent, flags, startId)
    }

    private fun handleAction(action: String, id: Long) {
        when (action) {
            Actions.TOGGLE -> when {
                player.isPlaying -> player.pause()
                player.mediaItemCount > 0 -> { player.prepare(); player.play() }
                else -> resumeOrShuffle()
            }
            Actions.NEXT -> player.seekToNext()
            Actions.PREV -> player.seekToPrevious()
            Actions.RESUME -> if (player.mediaItemCount > 0) { player.prepare(); player.play() } else resumeOrShuffle()
            Actions.SHUFFLE_ALL -> withLibrary { lib -> startPlayback(lib.tracks, shuffle = true) }
            Actions.SHUFFLE_FAVORITES -> withLibrary { lib ->
                val favs = prefs.favorites.mapNotNull { lib.byId[it] }
                startPlayback(if (favs.isEmpty()) lib.tracks else favs, shuffle = true)
            }
            Actions.PLAY_ALBUM -> withLibrary { lib ->
                startPlayback(lib.tracks.filter { it.albumId == id }.sortedBy { it.trackNo }, shuffle = false)
            }
        }
    }

    private fun withLibrary(block: (Library) -> Unit) {
        exec.execute {
            val lib = try { tree.library() } catch (e: Exception) { null }
            ContextCompat.getMainExecutor(this).execute {
                if (lib == null || lib.tracks.isEmpty()) {
                    if (player.mediaItemCount == 0) stopSelf()
                } else block(lib)
            }
        }
    }

    private fun resumeOrShuffle() = withLibrary { lib ->
        val tracks = prefs.queueIds.mapNotNull { lib.byId[it] }
        if (tracks.isNotEmpty()) {
            player.setMediaItems(tracks.map { it.toItem() }, prefs.queueIndex.coerceIn(0, tracks.size - 1), prefs.queuePos)
            player.prepare(); player.play()
        } else startPlayback(lib.tracks, shuffle = true)
    }

    private fun startPlayback(tracks: List<Track>, shuffle: Boolean) {
        if (tracks.isEmpty()) { if (player.mediaItemCount == 0) stopSelf(); return }
        player.shuffleModeEnabled = shuffle
        val start = if (shuffle) tracks.indices.random() else 0
        player.setMediaItems(tracks.map { it.toItem() }, start, 0L)
        player.prepare()
        player.play()
    }

    /** Pushes now-playing info to the app widgets and the Quick Settings tile when something visible changed. */
    private fun publishSurfaces() {
        val item = player.currentMediaItem
        val id = item?.mediaId?.toLongOrNull() ?: -1L
        val playing = player.isPlaying
        val title = item?.mediaMetadata?.title?.toString() ?: ""
        val now = Triple(id, playing, title)
        if (now == lastSurface) return
        lastSurface = now
        prefs.writeWidget(id, title, item?.mediaMetadata?.artist?.toString() ?: "", playing)
        scope.launch { try { NowPlayingWidget().updateAll(this@PlaybackService) } catch (_: Exception) {} }
        try {
            TileService.requestListeningState(this, ComponentName(this, PlayTileService::class.java))
        } catch (_: Exception) {}
    }

    // ------------------------------------------------------------------ browse tree callback

    private inner class LibraryCallback : MediaLibrarySession.Callback {
        override fun onGetLibraryRoot(
            session: MediaLibrarySession, browser: MediaSession.ControllerInfo,
            params: MediaLibraryService.LibraryParams?,
        ): ListenableFuture<LibraryResult<MediaItem>> =
            exec.submit(Callable { LibraryResult.ofItem(tree.root(), params) })

        override fun onGetItem(
            session: MediaLibrarySession, browser: MediaSession.ControllerInfo, mediaId: String,
        ): ListenableFuture<LibraryResult<MediaItem>> = exec.submit(Callable {
            val it = tree.item(mediaId)
            if (it != null) LibraryResult.ofItem(it, null)
            else LibraryResult.ofError<MediaItem>(LibraryResult.RESULT_ERROR_BAD_VALUE)
        })

        override fun onGetChildren(
            session: MediaLibrarySession, browser: MediaSession.ControllerInfo, parentId: String,
            page: Int, pageSize: Int, params: MediaLibraryService.LibraryParams?,
        ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> = exec.submit(Callable {
            val all = tree.children(parentId)
            val from = (page.toLong() * pageSize).coerceIn(0L, all.size.toLong()).toInt()
            val to = if (pageSize <= 0) all.size else (from.toLong() + pageSize).coerceAtMost(all.size.toLong()).toInt()
            LibraryResult.ofItemList(ImmutableList.copyOf(all.subList(from, to)), params)
        })

        override fun onAddMediaItems(
            mediaSession: MediaSession, controller: MediaSession.ControllerInfo, mediaItems: MutableList<MediaItem>,
        ): ListenableFuture<MutableList<MediaItem>> =
            exec.submit(Callable { tree.resolve(mediaItems).toMutableList() })

        override fun onSetMediaItems(
            mediaSession: MediaSession, controller: MediaSession.ControllerInfo, mediaItems: MutableList<MediaItem>,
            startIndex: Int, startPositionMs: Long,
        ): ListenableFuture<MediaSession.MediaItemsWithStartPosition> = exec.submit(Callable {
            val resolved = tree.resolve(mediaItems)
            // A car head unit sends the single tapped track; expand it to its album / playlist siblings.
            val parent = if (resolved.size == 1) resolved[0].mediaMetadata.extras?.getString("parent") else null
            if (parent != null) {
                val siblings = tree.children(parent).filter { it.mediaMetadata.isPlayable == true }
                val idx = siblings.indexOfFirst { it.mediaId == resolved[0].mediaId }
                if (idx >= 0) return@Callable MediaSession.MediaItemsWithStartPosition(siblings, idx, startPositionMs)
            }
            MediaSession.MediaItemsWithStartPosition(resolved, startIndex, startPositionMs)
        })
    }

    // ------------------------------------------------------------------ lifecycle

    override fun onTaskRemoved(rootIntent: Intent?) {
        val p = session?.player
        if (p == null || !p.playWhenReady || p.mediaItemCount == 0) stopSelf()
    }

    override fun onDestroy() {
        crossfader?.release()
        SleepTimer.cancel()
        PlayerHolder.player = null
        scope.cancel()
        session?.run {
            player.release()
            release()
        }
        session = null
        super.onDestroy()
    }
}
