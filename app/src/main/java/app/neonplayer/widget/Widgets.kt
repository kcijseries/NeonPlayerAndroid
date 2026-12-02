package app.neonplayer.widget

import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.provider.MediaStore
import android.util.Size
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.action.Action
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.action.actionStartService
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import app.neonplayer.MainActivity
import app.neonplayer.R
import app.neonplayer.data.Library
import app.neonplayer.data.LibraryLoader
import app.neonplayer.data.Prefs
import app.neonplayer.data.Tile
import app.neonplayer.playback.Actions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val WHITE = ColorProvider(Color.White)
private val CYAN = ColorProvider(Color(0xFF00E5FF))
private val VIOLET = ColorProvider(Color(0xFF9B6BFF))

object WidgetCovers {
    suspend fun load(ctx: Context, trackId: Long, px: Int): Bitmap? = withContext(Dispatchers.IO) {
        try {
            val uri = ContentUris.withAppendedId(MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL), trackId)
            ctx.contentResolver.loadThumbnail(uri, Size(px, px), null)
        } catch (e: Exception) { null }
    }
}

private fun service(ctx: Context, action: String, id: Long = 0L): Action =
    actionStartService(Actions.intent(ctx, action, id), isForegroundService = true)

// ====================================================================== Now playing

class NowPlayingWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Responsive(setOf(DpSize(160.dp, 56.dp), DpSize(250.dp, 120.dp)))

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val prefs = Prefs(context)
        val trackId = prefs.widgetTrackId
        val cover = if (trackId >= 0) WidgetCovers.load(context, trackId, 256) else null
        val title = prefs.widgetTitle
        val artist = prefs.widgetArtist
        val playing = prefs.widgetPlaying
        provideContent { NowPlayingBody(context, title, artist, playing, cover) }
    }
}

@Composable
private fun NowPlayingBody(ctx: Context, title: String, artist: String, playing: Boolean, cover: Bitmap?) {
    val big = LocalSize.current.height >= 100.dp
    val art = if (big) 96.dp else 44.dp
    Row(
        GlanceModifier.fillMaxSize().background(ImageProvider(R.drawable.widget_bg)).padding(8.dp)
            .clickable(actionStartActivity<MainActivity>(Intent(ctx, MainActivity::class.java))),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Image(
            provider = if (cover != null) ImageProvider(cover) else ImageProvider(R.drawable.ic_launcher_foreground),
            contentDescription = null, contentScale = ContentScale.Crop,
            modifier = GlanceModifier.size(art),
        )
        Spacer(GlanceModifier.width(10.dp))
        Column(GlanceModifier.defaultWeight()) {
            Text(
                if (title.isBlank()) ctx.getString(R.string.widget_idle) else title,
                style = TextStyle(color = WHITE, fontSize = 14.sp, fontWeight = FontWeight.Bold), maxLines = 1)
            if (artist.isNotBlank()) Text(artist, style = TextStyle(color = VIOLET, fontSize = 12.sp), maxLines = 1)
            if (big) {
                Spacer(GlanceModifier.size(6.dp))
                Controls(ctx, playing)
            }
        }
        if (!big) Controls(ctx, playing)
    }
}

@Composable
private fun Controls(ctx: Context, playing: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Image(ImageProvider(R.drawable.ic_prev), null,
            GlanceModifier.size(36.dp).clickable(service(ctx, Actions.PREV)))
        Image(ImageProvider(if (playing) R.drawable.ic_pause else R.drawable.ic_play), null,
            GlanceModifier.size(40.dp).clickable(service(ctx, Actions.TOGGLE)))
        Image(ImageProvider(R.drawable.ic_next), null,
            GlanceModifier.size(36.dp).clickable(service(ctx, Actions.NEXT)))
    }
}

class NowPlayingReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = NowPlayingWidget()
}

// ====================================================================== Quick shuffle

class ShuffleWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        provideContent {
            Row(
                GlanceModifier.fillMaxSize().background(ImageProvider(R.drawable.widget_bg)).padding(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PillButton(context.getString(R.string.shuffle), R.drawable.ic_shuffle,
                    service(context, Actions.SHUFFLE_ALL), GlanceModifier.defaultWeight())
                Spacer(GlanceModifier.width(8.dp))
                PillButton(context.getString(R.string.nav_favorites), R.drawable.ic_heart,
                    service(context, Actions.SHUFFLE_FAVORITES), GlanceModifier.defaultWeight())
            }
        }
    }
}

@Composable
private fun PillButton(text: String, icon: Int, action: Action, modifier: GlanceModifier) {
    Row(
        modifier.background(ImageProvider(R.drawable.widget_btn_bg)).padding(horizontal = 10.dp, vertical = 8.dp)
            .clickable(action),
        verticalAlignment = Alignment.CenterVertically,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Image(ImageProvider(icon), null, GlanceModifier.size(20.dp))
        Spacer(GlanceModifier.width(6.dp))
        Text(text, style = TextStyle(color = CYAN, fontSize = 13.sp, fontWeight = FontWeight.Bold), maxLines = 1)
    }
}

class ShuffleReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = ShuffleWidget()
}

// ====================================================================== Recently added albums

class RecentAlbumsWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val tiles: List<Tile> = withContext(Dispatchers.IO) {
            try {
                Library(LibraryLoader.loadBlocking(context)).recent.filter { (it.cover?.albumId ?: 0L) > 0L }.take(18)
            } catch (e: Exception) { emptyList() }
        }
        val covers = tiles.map { it to WidgetCovers.load(context, it.cover!!.id, 192) }
        provideContent { RecentBody(context, covers) }
    }
}

@Composable
private fun RecentBody(ctx: Context, covers: List<Pair<Tile, Bitmap?>>) {
    val size = LocalSize.current
    val cell = 76.dp
    val cols = (size.width / cell).toInt().coerceIn(2, 6)
    val rows = (size.height / cell).toInt().coerceIn(1, 3)
    Column(GlanceModifier.fillMaxSize().background(ImageProvider(R.drawable.widget_bg)).padding(6.dp)) {
        repeat(rows) { r ->
            Row {
                repeat(cols) { c ->
                    val entry = covers.getOrNull(r * cols + c)
                    if (entry != null) {
                        val (tile, bmp) = entry
                        Image(
                            provider = if (bmp != null) ImageProvider(bmp) else ImageProvider(R.drawable.ic_launcher_foreground),
                            contentDescription = tile.title, contentScale = ContentScale.Crop,
                            modifier = GlanceModifier.size(cell - 8.dp).padding(2.dp)
                                .clickable(service(ctx, Actions.PLAY_ALBUM, tile.cover!!.albumId)),
                        )
                    }
                }
            }
        }
    }
}

class RecentAlbumsReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = RecentAlbumsWidget()
}
