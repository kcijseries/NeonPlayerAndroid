package app.neonplayer.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.neonplayer.AppViewModel
import app.neonplayer.R
import app.neonplayer.lyrics.Lyrics
import app.neonplayer.lyrics.LyricsRepo
import app.neonplayer.playback.NowMeta

/** Time-synced (.lrc) or plain lyrics for the playing track; tap a synced line to seek. */
@Composable
fun LyricsPanel(vm: AppViewModel, modifier: Modifier = Modifier) {
    val t = vm.nowTrack ?: return
    val ctx = LocalContext.current
    var reload by remember { mutableIntStateOf(0) }
    val embedded = if (NowMeta.embeddedFor == t.id.toString()) NowMeta.embeddedLyrics else null
    val lyrics by produceState<Lyrics?>(null, t.id, embedded, reload, vm.lyricsTree) {
        value = LyricsRepo.load(ctx, t, embedded)
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null && LyricsRepo.importFile(ctx, t.id, uri)) reload++
    }
    val l = lyrics
    if (l == null) {
        Column(modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally) {
            Text(stringResource(R.string.no_lyrics), color = Violet, textAlign = TextAlign.Center)
            Spacer(Modifier.height(14.dp))
            NeonButton(stringResource(R.string.import_lrc), { picker.launch(arrayOf("*/*")) })
        }
        return
    }
    val progress by rememberProgress(vm)
    val active = if (l.synced) l.activeIndex(progress.first) else -1
    val state = rememberLazyListState()
    LaunchedEffect(active) { if (active >= 0) state.animateScrollToItem((active - 2).coerceAtLeast(0)) }
    LazyColumn(modifier.fillMaxSize(), state, contentPadding = PaddingValues(horizontal = 16.dp, vertical = 24.dp)) {
        itemsIndexed(l.lines) { i, line ->
            val isActive = i == active
            Text(
                line.text.ifBlank { " " },
                color = when { isActive -> Cyan; l.synced && i < active -> Violet; else -> TextMain },
                fontSize = if (isActive) 20.sp else 16.sp,
                fontWeight = if (isActive) FontWeight.Bold else FontWeight.Normal,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().clickable(enabled = l.synced) { vm.seekTo(line.timeMs) }
                    .padding(vertical = 6.dp),
            )
        }
        item {
            Column(Modifier.fillMaxWidth().padding(top = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                NeonButton(stringResource(R.string.import_lrc), { picker.launch(arrayOf("*/*")) })
            }
        }
    }
}
