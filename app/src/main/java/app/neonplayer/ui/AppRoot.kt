package app.neonplayer.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.neonplayer.AppViewModel
import app.neonplayer.Mode
import app.neonplayer.R

@Composable
fun AppRoot(vm: AppViewModel, granted: Boolean, onGrant: () -> Unit) {
    NeonTheme(vm.uiScale) {
        NeonBackground {
            if (!granted) PermissionScreen(onGrant) else Shell(vm)
        }
    }
}

@Composable
private fun PermissionScreen(onGrant: () -> Unit) {
    Column(
        Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.systemBars).padding(32.dp),
        verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Logo(30)
        Spacer(Modifier.height(28.dp))
        Text(stringResource(R.string.grant_title), color = Color.White, fontWeight = FontWeight.Bold,
            fontSize = 20.sp, textAlign = TextAlign.Center)
        Spacer(Modifier.height(10.dp))
        Text(stringResource(R.string.grant_body), color = TextMain, textAlign = TextAlign.Center)
        Spacer(Modifier.height(24.dp))
        NeonButton(stringResource(R.string.grant_button), onGrant, primary = true)
    }
}

@Composable
fun Logo(size: Int = 22) {
    Text(buildAnnotatedString {
        withStyle(SpanStyle(color = Cyan)) { append("NEON") }
        withStyle(SpanStyle(color = Pink)) { append("PLAYER") }
    }, fontWeight = FontWeight.Bold, fontSize = size.sp, maxLines = 1)
}

@Composable
private fun modeLabel(m: Mode): String = stringResource(when (m) {
    Mode.FOLDERS -> R.string.nav_folders
    Mode.ARTISTS -> R.string.nav_artists
    Mode.ALBUMS -> R.string.nav_albums
    Mode.GENRES -> R.string.nav_genres
    Mode.PLAYLISTS -> R.string.nav_playlists
    Mode.FAVORITES -> R.string.nav_favorites
    Mode.RECENT -> R.string.nav_recent
})

private fun glyphOf(m: Mode): String = when (m) {
    Mode.FOLDERS -> "▤"; Mode.ARTISTS -> "☺"; Mode.ALBUMS -> "◉"; Mode.GENRES -> "▥"
    Mode.PLAYLISTS -> "☰"; Mode.FAVORITES -> "♥"; Mode.RECENT -> "◔"
}

@Composable
private fun Shell(vm: AppViewModel) {
    var showSettings by remember { mutableStateOf(false) }
    var showSleep by remember { mutableStateOf(false) }
    var showSave by remember { mutableStateOf(false) }
    var dockOpen by remember { mutableStateOf(true) }

    BackHandler(enabled = vm.showPlayer) { vm.showPlayer = false }
    BackHandler(enabled = !vm.showPlayer && vm.canGoBack) { vm.goBack() }

    BoxWithConstraints(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.systemBars).imePadding()) {
        val wide = maxWidth >= 600.dp          // tablets (and large foldables / landscape)
        val dock = maxWidth >= 900.dp && dockOpen
        val dockPossible = maxWidth >= 900.dp

        if (wide) {
            Row(Modifier.fillMaxSize().padding(10.dp), horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)) {
                Sidebar(vm, dockPossible, dockOpen, { dockOpen = !dockOpen }, { showSettings = true })
                Column(Modifier.weight(1f).fillMaxHeight()) {
                    Header(vm, wide = true) { showSettings = true }
                    Box(Modifier.weight(1f).fillMaxWidth().neonPanel(Cyan, Purple, cut = 18.dp)) { Content(vm) }
                }
                if (dock) Dock(vm)
            }
        } else {
            Column(Modifier.fillMaxSize()) {
                Header(vm, wide = false) { showSettings = true }
                Box(Modifier.weight(1f).fillMaxWidth()) { Content(vm) }
                if (vm.nowTrack != null) MiniBar(vm)
                NavBar(vm)
            }
        }

        AnimatedVisibility(
            visible = vm.showPlayer,
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut(),
        ) {
            NowPlayingScreen(vm, onSleep = { showSleep = true }, onSavePlaylist = { showSave = true })
        }
    }

    if (showSettings) SettingsDialog(vm, { showSettings = false }, { vm.loadLibrary() })
    if (showSleep) SleepDialog { showSleep = false }
    if (showSave) SavePlaylistDialog({ vm.savePlaylist(it) }, { showSave = false })
}

@Composable
private fun Content(vm: AppViewModel) {
    val lib = vm.library
    when {
        lib == null -> Message(stringResource(R.string.loading))
        lib.tracks.isEmpty() -> Message(stringResource(R.string.no_music))
        else -> BrowserContent(vm, lib)
    }
}

// ------------------------------------------------------------------ header / search

@Composable
private fun Header(vm: AppViewModel, wide: Boolean, onSettings: () -> Unit) {
    val open = vm.openTile
    val crumb = when {
        open != null -> tileTitle(open)
        vm.folderStack.isNotEmpty() -> vm.folderStack.last().name
        else -> modeLabel(vm.mode)
    }
    Column(Modifier.fillMaxWidth().padding(horizontal = if (wide) 2.dp else 12.dp, vertical = 6.dp)) {
        Row(Modifier.fillMaxWidth().height(46.dp), verticalAlignment = Alignment.CenterVertically) {
            if (vm.canGoBack) {
                Box(Modifier.size(40.dp).clickable { vm.goBack() }, contentAlignment = Alignment.Center) {
                    GlyphIcon(Glyph.BACK, Cyan, Modifier.size(30.dp))
                }
            } else if (!wide) {
                Logo()
                Spacer(Modifier.width(10.dp))
            }
            Text(crumb.uppercase(), color = Cyan, fontWeight = FontWeight.Bold, fontSize = 15.sp,
                maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            if (wide) { SearchField(vm, Modifier.width(280.dp)); Spacer(Modifier.width(10.dp)) }
            ViewToggle(vm)
            if (!wide) {
                Spacer(Modifier.width(6.dp))
                Box(Modifier.size(40.dp).clickable(onClick = onSettings), contentAlignment = Alignment.Center) {
                    Text("⚙", color = Color.White, fontSize = 22.sp)
                }
            }
        }
        if (!wide) { Spacer(Modifier.height(6.dp)); SearchField(vm, Modifier.fillMaxWidth()) }
    }
}

@Composable
private fun SearchField(vm: AppViewModel, modifier: Modifier) {
    BasicTextField(
        value = vm.query,
        onValueChange = { vm.query = it },
        singleLine = true,
        textStyle = TextStyle(color = Color.White, fontSize = 14.sp, fontFamily = NeonFont),
        cursorBrush = SolidColor(Cyan),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        modifier = modifier.height(42.dp).neonPanel(Cyan, Purple, cut = 10.dp, fill = Color(0x80100A2C)),
        decorationBox = { inner ->
            Row(Modifier.fillMaxSize().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("⌕", color = Cyan, fontSize = 18.sp)
                Spacer(Modifier.width(8.dp))
                Box(Modifier.weight(1f)) {
                    if (vm.query.isEmpty()) {
                        Text(stringResource(R.string.search_hint), color = Color(0x99E8E6FF), fontSize = 13.sp,
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    inner()
                }
                if (vm.query.isNotEmpty()) {
                    Text("✕", color = Violet, fontSize = 16.sp,
                        modifier = Modifier.clickable { vm.query = "" }.padding(start = 8.dp))
                }
            }
        },
    )
}

@Composable
private fun ViewToggle(vm: AppViewModel) {
    Row {
        for (list in listOf(false, true)) {
            val sel = vm.listMode == list
            Box(
                Modifier.size(40.dp).clickable { vm.updateListMode(list) }
                    .background(if (sel) Color(0x3300E5FF) else Color.Transparent),
                contentAlignment = Alignment.Center,
            ) { Text(if (list) "☰" else "▦", color = if (sel) Cyan else Violet, fontSize = 20.sp) }
        }
    }
}

// ------------------------------------------------------------------ navigation

@Composable
private fun Sidebar(vm: AppViewModel, dockPossible: Boolean, dockOpen: Boolean, onDock: () -> Unit, onSettings: () -> Unit) {
    Column(Modifier.width(230.dp).fillMaxHeight().neonPanel(Pink, Cyan, cut = 18.dp).padding(14.dp)) {
        Logo(22)
        Spacer(Modifier.height(16.dp))
        Mode.values().forEach { m ->
            NavRow(glyphOf(m), modeLabel(m), vm.mode == m && vm.query.isBlank()) { vm.navigateToMode(m) }
        }
        Spacer(Modifier.height(8.dp))
        NavRow("♫", stringResource(R.string.now_playing), vm.isPlaying, enabled = vm.nowTrack != null) {
            vm.showPlayer = true
        }
        if (dockPossible) NavRow("▤", stringResource(R.string.queue), dockOpen) { onDock() }
        NavRow("⚙", stringResource(R.string.settings), false) { onSettings() }
    }
}

@Composable
private fun NavRow(glyph: String, label: String, selected: Boolean, enabled: Boolean = true, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().height(44.dp)
            .background(if (selected) Color(0x3300E5FF) else Color.Transparent)
            .clickable(enabled = enabled, onClick = onClick).padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val c = if (!enabled) Color(0x66E8E6FF) else if (selected) Cyan else TextMain
        Text(glyph, color = if (selected) Pink else c, fontSize = 17.sp, modifier = Modifier.width(34.dp))
        Text(label, color = c, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun NavBar(vm: AppViewModel) {
    Row(
        Modifier.fillMaxWidth().background(Color(0xCC0A0624)).horizontalScroll(rememberScrollState()),
    ) {
        Mode.values().forEach { m ->
            val sel = vm.mode == m && vm.query.isBlank()
            Column(
                Modifier.width(78.dp).clickable { vm.navigateToMode(m) }.padding(vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(glyphOf(m), color = if (sel) Pink else Violet, fontSize = 18.sp)
                Text(modeLabel(m), color = if (sel) Cyan else TextMain, fontSize = 10.sp, maxLines = 1,
                    overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

// ------------------------------------------------------------------ now-playing mini bar / queue dock

@Composable
private fun MiniBar(vm: AppViewModel) {
    val t = vm.nowTrack ?: return
    val progress by rememberProgress(vm)
    Column(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 4.dp).neonPanel(cut = 10.dp)
        .clickable { vm.showPlayer = true }) {
        Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            CoverImage(t, 120, Modifier.size(44.dp))
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(t.title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 1,
                    overflow = TextOverflow.Ellipsis)
                Text(t.artist.ifBlank { stringResource(R.string.unknown_artist) }, color = Violet, fontSize = 11.sp,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            HexButton(if (vm.isPlaying) Glyph.PAUSE else Glyph.PLAY, 44.dp, { vm.togglePlay() }, c1 = Cyan, c2 = Magenta)
            Spacer(Modifier.width(6.dp))
            HexButton(Glyph.NEXT, 40.dp, { vm.controller?.seekToNext() })
        }
        val frac = if (progress.second > 0) (progress.first.toFloat() / progress.second).coerceIn(0f, 1f) else 0f
        Box(Modifier.fillMaxWidth(frac).height(2.dp).background(Cyan))
    }
}

@Composable
private fun Dock(vm: AppViewModel) {
    Column(Modifier.width(300.dp).fillMaxHeight().neonPanel(Purple, Pink, cut = 18.dp)) {
        Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.queue).uppercase(), color = Cyan, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            Spacer(Modifier.weight(1f))
            Text("${vm.queue.size}", color = Violet, fontSize = 12.sp)
        }
        QueueList(vm, Modifier.weight(1f), compact = true)
        val t = vm.nowTrack
        Column(Modifier.fillMaxWidth().padding(10.dp)) {
            if (t != null) {
                Row(Modifier.clickable { vm.showPlayer = true }, verticalAlignment = Alignment.CenterVertically) {
                    CoverImage(t, 120, Modifier.size(44.dp))
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(t.title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1,
                            overflow = TextOverflow.Ellipsis)
                        Text(t.artist, color = Violet, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            } else {
                Text(stringResource(R.string.nothing_playing), color = Violet, fontSize = 13.sp)
            }
            SeekBar(vm)
            VolumeBar()
            TransportRow(vm, big = 52.dp, small = 40.dp, modifier = Modifier.fillMaxWidth())
        }
    }
}
