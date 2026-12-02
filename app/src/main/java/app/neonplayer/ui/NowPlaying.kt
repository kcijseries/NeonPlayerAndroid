@file:OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)

package app.neonplayer.ui

import android.app.Activity
import android.media.AudioManager
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.Player
import app.neonplayer.AppViewModel
import app.neonplayer.R
import app.neonplayer.data.Track
import app.neonplayer.playback.SleepTimer
import kotlinx.coroutines.delay

enum class Panel { COVER, QUEUE, LYRICS }

/** Polls the controller for (position, duration) while the screen is composed. */
@Composable
fun rememberProgress(vm: AppViewModel): State<Pair<Long, Long>> {
    val state = remember { mutableStateOf(0L to 0L) }
    LaunchedEffect(vm.controller) {
        val c = vm.controller ?: return@LaunchedEffect
        while (true) {
            state.value = c.currentPosition to c.duration.coerceAtLeast(0L)
            delay(250)
        }
    }
    return state
}

@Composable
fun SeekBar(vm: AppViewModel, modifier: Modifier = Modifier) {
    val progress by rememberProgress(vm)
    var dragging by remember { mutableStateOf(false) }
    var dragValue by remember { mutableFloatStateOf(0f) }
    val (pos, dur) = progress
    val shown = if (dragging) dragValue else if (dur > 0) pos.toFloat() / dur else 0f
    Column(modifier) {
        Slider(
            value = shown.coerceIn(0f, 1f),
            onValueChange = { dragging = true; dragValue = it },
            onValueChangeFinished = { vm.seekTo((dragValue * dur).toLong()); dragging = false },
            colors = SliderDefaults.colors(
                thumbColor = Cyan, activeTrackColor = Cyan, inactiveTrackColor = Color(0x667B2FF7)),
        )
        Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(fmtTime(if (dragging) (dragValue * dur).toLong() else pos), color = Violet, fontSize = 12.sp)
            Text(fmtTime(dur), color = Violet, fontSize = 12.sp)
        }
    }
}

/** In-app control of the media stream volume (follows the hardware volume keys too). */
@Composable
fun VolumeBar(modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    val am = remember { ctx.getSystemService(AudioManager::class.java) }
    val max = remember { am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1) }
    var vol by remember { mutableIntStateOf(am.getStreamVolume(AudioManager.STREAM_MUSIC)) }
    LaunchedEffect(Unit) {
        while (true) { vol = am.getStreamVolume(AudioManager.STREAM_MUSIC); delay(500) }
    }
    Row(modifier.fillMaxWidth().padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(R.string.vol), color = Cyan, fontSize = 11.sp, fontWeight = FontWeight.Bold,
            modifier = Modifier.width(38.dp))
        Slider(
            value = vol.toFloat(),
            onValueChange = { vol = it.toInt(); am.setStreamVolume(AudioManager.STREAM_MUSIC, vol, 0) },
            valueRange = 0f..max.toFloat(),
            steps = (max - 1).coerceAtLeast(0),
            colors = SliderDefaults.colors(thumbColor = Pink, activeTrackColor = Pink,
                inactiveTrackColor = Color(0x667B2FF7)),
            modifier = Modifier.weight(1f).height(28.dp),
        )
        Text("${vol * 100 / max}%", color = Violet, fontSize = 11.sp, modifier = Modifier.width(38.dp),
            textAlign = androidx.compose.ui.text.style.TextAlign.End)
    }
}

@Composable
fun TransportRow(vm: AppViewModel, big: Dp = 72.dp, small: Dp = 52.dp, modifier: Modifier = Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
        HexButton(Glyph.SHUFFLE, small, { vm.toggleShuffle() }, active = vm.shuffle)
        HexButton(Glyph.PREV, small, { vm.controller?.seekToPrevious() })
        HexButton(if (vm.isPlaying) Glyph.PAUSE else Glyph.PLAY, big, { vm.togglePlay() }, c1 = Cyan, c2 = Magenta)
        HexButton(Glyph.NEXT, small, { vm.controller?.seekToNext() })
        HexButton(
            if (vm.repeat == Player.REPEAT_MODE_ONE) Glyph.REPEAT_ONE else Glyph.REPEAT, small,
            { vm.cycleRepeat() }, active = vm.repeat != Player.REPEAT_MODE_OFF)
    }
}

private fun stableKeys(q: List<Track>): List<String> {
    val seen = HashMap<Long, Int>()
    return q.map { t ->
        val n = (seen[t.id] ?: 0) + 1
        seen[t.id] = n
        "${t.id}#$n"
    }
}

/** The play queue: tap to jump, long-press for actions, drag the handle to reorder. */
@Composable
fun QueueList(vm: AppViewModel, modifier: Modifier = Modifier, compact: Boolean = false) {
    if (vm.queue.isEmpty()) {
        Box(modifier.padding(24.dp), contentAlignment = Alignment.Center) {
            Text(stringResource(R.string.queue_empty), color = Violet, fontSize = 14.sp)
        }
        return
    }
    val state = rememberLazyListState()
    val keys = remember(vm.queue) { stableKeys(vm.queue) }
    var dragKey by remember { mutableStateOf<String?>(null) }
    var dragIdx by remember { mutableIntStateOf(-1) }
    var dragDy by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(vm.queueIndex) {
        if (dragKey == null && vm.queueIndex in vm.queue.indices) state.animateScrollToItem(vm.queueIndex)
    }

    LazyColumn(modifier, state = state) {
        itemsIndexed(vm.queue, key = { i, _ -> keys[i] }) { i, t ->
            val key = keys[i]
            val dragging = dragKey == key
            TrackRow(
                vm, t, "%02d".format(i + 1), current = i == vm.queueIndex, showArtist = true,
                actions = listOf(
                    Action(R.string.play_now) { vm.jumpTo(i) },
                    Action(R.string.move_to_top) { vm.moveToTop(i) },
                    Action(R.string.remove) { vm.removeFromQueue(i) },
                ),
                onClick = { vm.jumpTo(i) }, compact = compact,
                modifier = Modifier.zIndex(if (dragging) 1f else 0f)
                    .graphicsLayer { translationY = if (dragging) dragDy else 0f },
                trailing = {
                    Text("≡", color = if (dragging) Cyan else Violet, fontSize = 24.sp,
                        modifier = Modifier.padding(start = 8.dp).pointerInput(key) {
                            detectDragGestures(
                                onDragStart = {
                                    dragKey = key; dragDy = 0f
                                    dragIdx = state.layoutInfo.visibleItemsInfo.firstOrNull { it.key == key }?.index ?: -1
                                },
                                onDrag = { change, amount ->
                                    change.consume()
                                    dragDy += amount.y
                                    val infos = state.layoutInfo.visibleItemsInfo
                                    val me = infos.firstOrNull { it.key == key }
                                    if (me != null && me.index == dragIdx) {
                                        val center = me.offset + me.size / 2f + dragDy
                                        val target = infos.firstOrNull { center >= it.offset && center < it.offset + it.size }
                                        if (target != null && target.index != me.index) {
                                            vm.moveInQueue(me.index, target.index)
                                            dragDy -= (target.offset - me.offset)
                                            dragIdx = target.index
                                        }
                                    }
                                },
                                onDragEnd = { dragKey = null; dragDy = 0f; dragIdx = -1 },
                                onDragCancel = { dragKey = null; dragDy = 0f; dragIdx = -1 },
                            )
                        })
                },
            )
        }
    }
}

// ------------------------------------------------------------------ screen

@Composable
fun NowPlayingScreen(vm: AppViewModel, onSleep: () -> Unit, onSavePlaylist: () -> Unit) {
    val t = vm.nowTrack
    var panel by remember { mutableStateOf(Panel.COVER) }
    var showVis by remember { mutableStateOf(false) }
    val fold = rememberFoldState()

    BoxWithConstraints(Modifier.fillMaxSize().background(Color(0xE606041A))) {
        val wide = maxWidth >= 720.dp && maxWidth > maxHeight
        Column(Modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 8.dp)) {
            Row(Modifier.fillMaxWidth().height(52.dp), verticalAlignment = Alignment.CenterVertically) {
                Row(Modifier.clickable { vm.showPlayer = false }.padding(vertical = 8.dp, horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    GlyphIcon(Glyph.BACK, Color.White, Modifier.size(24.dp))
                    Text(stringResource(R.string.library).uppercase(), color = Cyan, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.weight(1f))
                if (SleepTimer.active) {
                    Text(
                        if (SleepTimer.endOfTrack) stringResource(R.string.end_of_track)
                        else fmtTime(SleepTimer.remainingMs),
                        color = Yellow, fontSize = 12.sp, modifier = Modifier.padding(end = 8.dp))
                }
                NeonButton(stringResource(R.string.sleep_timer), onSleep)
                Spacer(Modifier.width(8.dp))
                HexButton(Glyph.CLOSE, 40.dp, { vm.stopAndClose() })
            }

            if (t == null) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(stringResource(R.string.nothing_playing), color = Violet, fontSize = 18.sp)
                }
                return@Column
            }

            when {
                // Foldable half-open on a table: media on the upper half, controls on the lower half.
                fold.tabletop -> Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
                    Column(Modifier.weight(1f).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                            PanelArea(vm, panel, onSavePlaylist, t, coverModifier = Modifier.aspectRatio(1f, true))
                        }
                        NowInfo(vm)
                    }
                    Column(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.Center) {
                        Controls(vm, onVisualizer = { showVis = true })
                        PanelTabs(vm, panel, { panel = it }, includeCover = true)
                    }
                }

                // Tablet / landscape: cover + controls on the left, queue or lyrics on the right.
                wide -> {
                    val wp = if (panel == Panel.COVER) Panel.QUEUE else panel
                    Row(Modifier.fillMaxSize().padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                        Column(Modifier.weight(1f).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally) {
                            NowCover(t, Modifier.weight(1f, fill = false).aspectRatio(1f))
                            Spacer(Modifier.height(10.dp))
                            NowInfo(vm)
                            Controls(vm, onVisualizer = { showVis = true })
                        }
                        Column(Modifier.weight(1f).fillMaxHeight()) {
                            PanelTabs(vm, wp, { panel = it }, includeCover = false)
                            Spacer(Modifier.height(8.dp))
                            Box(Modifier.weight(1f).fillMaxWidth().neonPanel(cut = 14.dp)) {
                                PanelArea(vm, wp, onSavePlaylist, t, coverModifier = Modifier)
                            }
                        }
                    }
                }

                // Phone
                else -> Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        PanelArea(vm, panel, onSavePlaylist, t,
                            coverModifier = Modifier.aspectRatio(1f, matchHeightConstraintsFirst = true))
                    }
                    Spacer(Modifier.height(8.dp))
                    NowInfo(vm)
                    Controls(vm, onVisualizer = { showVis = true })
                    Spacer(Modifier.height(6.dp))
                    PanelTabs(vm, panel, { panel = it }, includeCover = false)
                    Spacer(Modifier.height(6.dp))
                }
            }
        }
        if (showVis) VisualizerFullscreen(vm) { showVis = false }
    }
}

@Composable
private fun Controls(vm: AppViewModel, onVisualizer: () -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        SpectrumView(Modifier.fillMaxWidth().height(72.dp).clickable(onClick = onVisualizer))
        SeekBar(vm)
        VolumeBar()
        TransportRow(vm, modifier = Modifier.fillMaxWidth())
    }
}

/** Cover / queue / lyrics tab buttons. Tapping the active tab on a phone returns to the cover. */
@Composable
private fun PanelTabs(vm: AppViewModel, panel: Panel, onChange: (Panel) -> Unit, includeCover: Boolean) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)) {
        if (includeCover) NeonButton(stringResource(R.string.tab_cover), { onChange(Panel.COVER) },
            primary = panel == Panel.COVER)
        NeonButton(stringResource(R.string.queue) + " (" + vm.queue.size + ")",
            { onChange(if (panel == Panel.QUEUE && !includeCover) Panel.COVER else Panel.QUEUE) },
            primary = panel == Panel.QUEUE)
        NeonButton(stringResource(R.string.lyrics),
            { onChange(if (panel == Panel.LYRICS && !includeCover) Panel.COVER else Panel.LYRICS) },
            primary = panel == Panel.LYRICS)
    }
}

@Composable
private fun PanelArea(vm: AppViewModel, panel: Panel, onSave: () -> Unit, t: Track, coverModifier: Modifier) {
    when (panel) {
        Panel.COVER -> NowCover(t, coverModifier)
        Panel.QUEUE -> Column(Modifier.fillMaxSize().neonPanel(cut = 14.dp)) {
            QueueHeader(vm, onSave)
            QueueList(vm, Modifier.weight(1f))
        }
        Panel.LYRICS -> Box(Modifier.fillMaxSize().neonPanel(cut = 14.dp)) { LyricsPanel(vm) }
    }
}

@Composable
private fun NowCover(t: Track, modifier: Modifier) {
    Box(modifier.neonPanel(Pink, Cyan, cut = 22.dp, fill = Color(0x55100A2C), width = 2.dp)) {
        CoverImage(t, 900, Modifier.fillMaxSize())
    }
}

@Composable
private fun NowInfo(vm: AppViewModel) {
    val t = vm.nowTrack ?: return
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(t.title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 22.sp, maxLines = 2,
                overflow = TextOverflow.Ellipsis)
            Text(t.artist.ifBlank { stringResource(R.string.unknown_artist) }, color = TextMain, fontSize = 16.sp,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (t.album.isNotBlank()) Text(t.album, color = Violet, fontSize = 14.sp, maxLines = 1,
                overflow = TextOverflow.Ellipsis)
        }
        val fav = t.id in vm.favorites
        Text(if (fav) "♥" else "♡", color = if (fav) Pink else Violet, fontSize = 30.sp,
            modifier = Modifier.clickable { vm.toggleFavorite(t) }.padding(10.dp))
    }
}

@Composable
private fun QueueHeader(vm: AppViewModel, onSave: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(R.string.queue).uppercase(), color = Cyan, fontWeight = FontWeight.Bold, fontSize = 13.sp)
        Spacer(Modifier.weight(1f))
        NeonButton(stringResource(R.string.save_dots), onSave)
        Spacer(Modifier.width(8.dp))
        NeonButton(stringResource(R.string.clear), { vm.clearQueue() })
    }
}

/** Full-screen, immersive visualizer. Tap or press back to close; the screen stays on. */
@Composable
fun VisualizerFullscreen(vm: AppViewModel, onClose: () -> Unit) {
    BackHandler(onBack = onClose)
    val view = LocalView.current
    DisposableEffect(Unit) {
        val window = (view.context as? Activity)?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        view.keepScreenOn = true
        controller?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller?.hide(WindowInsetsCompat.Type.systemBars())
        onDispose {
            view.keepScreenOn = false
            controller?.show(WindowInsetsCompat.Type.systemBars())
        }
    }
    val t = vm.nowTrack
    Box(Modifier.fillMaxSize().background(Ink).clickable(onClick = onClose)) {
        Column(Modifier.fillMaxSize().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            SpectrumView(Modifier.weight(1f).fillMaxWidth(), bars = 44, reflect = true, seg = 12.dp)
            if (t != null) {
                Spacer(Modifier.height(12.dp))
                Text(t.title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 20.sp, maxLines = 1,
                    overflow = TextOverflow.Ellipsis)
                Text(t.artist, color = Violet, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}
