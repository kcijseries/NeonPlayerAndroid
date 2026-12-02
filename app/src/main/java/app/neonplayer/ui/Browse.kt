@file:OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)

package app.neonplayer.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.neonplayer.AppViewModel
import app.neonplayer.Mode
import app.neonplayer.R
import app.neonplayer.data.Kind
import app.neonplayer.data.Library
import app.neonplayer.data.Tile
import app.neonplayer.data.Track

class Action(@StringRes val label: Int, val run: () -> Unit)

@Composable
fun tileTitle(t: Tile): String = t.title.ifBlank {
    when (t.kind) {
        Kind.GENRE -> stringResource(R.string.unknown_genre)
        Kind.ALBUM -> "?"
        else -> stringResource(R.string.unknown_artist)
    }
}

@Composable
fun tileSub(t: Tile): String = when {
    t.various -> stringResource(R.string.various_artists)
    t.kind == Kind.ALBUM -> t.sub.ifBlank { stringResource(R.string.unknown_artist) }
    else -> stringResource(R.string.tracks_n, t.tracks.size)
}

fun openTile(vm: AppViewModel, t: Tile) {
    if (t.kind == Kind.FOLDER && t.node != null) vm.folderStack.add(t.node) else vm.openTile = t
}

// ------------------------------------------------------------------ small controls

@Composable
fun NeonButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, primary: Boolean = false) {
    Box(
        modifier.neonPanel(if (primary) Cyan else Pink, if (primary) Magenta else Cyan, cut = 8.dp,
            fill = if (primary) Color(0x4000E5FF) else Color(0x66100A2C))
            .clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center,
    ) { Text(text, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1) }
}

@Composable
fun ActionMenu(expanded: Boolean, onDismiss: () -> Unit, actions: List<Action>) {
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        actions.forEach { a ->
            DropdownMenuItem(text = { Text(stringResource(a.label)) }, onClick = { onDismiss(); a.run() })
        }
    }
}

// ------------------------------------------------------------------ tiles

@Composable
fun TileItem(vm: AppViewModel, tile: Tile, list: Boolean) {
    var menu by remember { mutableStateOf(false) }
    val actions = buildList {
        add(Action(R.string.play_now) { vm.play(tile.tracks, 0) })
        add(Action(R.string.play_next) { vm.enqueue(tile.tracks, next = true) })
        add(Action(R.string.add_to_queue) { vm.enqueue(tile.tracks) })
        if (tile.kind == Kind.PLAYLIST) add(Action(R.string.delete_playlist) { vm.deletePlaylist(tile.title) })
    }
    Box {
        if (list) {
            Row(
                Modifier.fillMaxWidth().neonPanel(cut = 10.dp)
                    .combinedClickable(onClick = { openTile(vm, tile) }, onLongClick = { menu = true })
                    .padding(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CoverImage(tile.cover, 160, Modifier.size(56.dp))
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(tileTitle(tile), color = Color.White, fontWeight = FontWeight.Bold, maxLines = 1,
                        overflow = TextOverflow.Ellipsis)
                    Text(tileSub(tile), color = Violet, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        } else {
            Column(Modifier.combinedClickable(onClick = { openTile(vm, tile) }, onLongClick = { menu = true })) {
                Box(Modifier.fillMaxWidth().aspectRatio(1f).neonPanel(cut = 16.dp, fill = Color(0x55100A2C))) {
                    CoverImage(tile.cover, 420, Modifier.fillMaxSize())
                }
                Spacer(Modifier.size(6.dp))
                Text(tileTitle(tile), color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp,
                    maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(tileSub(tile), color = Violet, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        ActionMenu(menu, { menu = false }, actions)
    }
}

@Composable
fun TileGrid(vm: AppViewModel, tiles: List<Tile>, emptyText: String? = null) {
    if (tiles.isEmpty()) { Message(emptyText ?: stringResource(R.string.nothing_here)); return }
    LazyVerticalGrid(
        columns = GridCells.Adaptive(if (vm.listMode) 320.dp else 150.dp),
        contentPadding = PaddingValues(12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        items(tiles, key = { it.key }) { TileItem(vm, it, vm.listMode) }
    }
}

@Composable
fun Message(text: String) {
    Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
        Text(text, color = Violet, fontSize = 17.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
    }
}

// ------------------------------------------------------------------ tracks

@Composable
fun TrackRow(
    vm: AppViewModel, t: Track, number: String, current: Boolean, showArtist: Boolean,
    actions: List<Action>, onClick: () -> Unit, compact: Boolean = false, modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null,
) {
    var menu by remember { mutableStateOf(false) }
    Box(modifier) {
        Row(
            Modifier.fillMaxWidth()
                .background(if (current) Color(0x3300E5FF) else Color.Transparent)
                .combinedClickable(onClick = onClick, onLongClick = { menu = true })
                .padding(horizontal = 10.dp, vertical = if (compact) 6.dp else 9.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(number, color = if (current) Cyan else Violet, fontSize = 12.sp, modifier = Modifier.width(30.dp))
            Column(Modifier.weight(1f)) {
                Text(t.title, color = if (current) Cyan else Color.White, fontWeight = FontWeight.Bold,
                    fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (showArtist) {
                    Text(t.artist.ifBlank { stringResource(R.string.unknown_artist) }, color = Violet, fontSize = 11.sp,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            if (t.id in vm.favorites) Text("♥", color = Pink, fontSize = 13.sp, modifier = Modifier.padding(horizontal = 6.dp))
            Text(fmtTime(t.durationMs), color = Violet, fontSize = 12.sp)
            trailing?.invoke()
        }
        ActionMenu(menu, { menu = false }, actions)
    }
}

fun trackActions(vm: AppViewModel, t: Track) = listOf(
    Action(R.string.play_next) { vm.enqueue(listOf(t), next = true) },
    Action(R.string.add_to_queue) { vm.enqueue(listOf(t)) },
)

// ------------------------------------------------------------------ folder / album / playlist detail

@Composable
private fun DetailHeader(vm: AppViewModel, title: String, sub: String, cover: Track?, all: List<Track>) {
    Row(Modifier.fillMaxWidth().padding(bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(110.dp).neonPanel(cut = 14.dp, fill = Color(0x55100A2C))) {
            CoverImage(cover, 320, Modifier.fillMaxSize())
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 20.sp, maxLines = 2,
                overflow = TextOverflow.Ellipsis)
            if (sub.isNotBlank()) Text(sub, color = Violet, fontSize = 13.sp, maxLines = 1)
            Spacer(Modifier.size(8.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                NeonButton("▶  " + stringResource(R.string.play), { vm.play(all, 0, shuffleOn = false) }, primary = true)
                NeonButton(stringResource(R.string.shuffle), { vm.playShuffled(all) })
                NeonButton("+  " + stringResource(R.string.queue_all), { vm.enqueue(all) })
            }
        }
    }
}

/** A folder, album, artist, genre, playlist or the favorites list: optional sub-folder tiles, then tracks. */
@Composable
fun NodeScreen(
    vm: AppViewModel, title: String?, sub: String, children: List<Tile>, tracks: List<Track>,
    all: List<Track>, emptyText: String? = null,
) {
    if (children.isEmpty() && tracks.isEmpty()) { Message(emptyText ?: stringResource(R.string.nothing_here)); return }
    val state = rememberLazyGridState()
    val headerCount = if (title != null) 1 else 0
    val now = vm.nowTrack
    LaunchedEffect(now?.id, tracks) {
        val i = tracks.indexOfFirst { it.id == now?.id }
        if (i >= 0) state.animateScrollToItem(headerCount + children.size + i)
    }
    val showArtist = tracks.map { it.artist }.distinct().size > 1
    LazyVerticalGrid(
        columns = GridCells.Adaptive(if (vm.listMode) 320.dp else 150.dp),
        state = state,
        contentPadding = PaddingValues(12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        if (title != null) item(span = { GridItemSpan(maxLineSpan) }) {
            DetailHeader(vm, title, sub, all.firstOrNull(), all)
        }
        items(children, key = { "c${it.key}" }) { TileItem(vm, it, vm.listMode) }
        itemsIndexed(tracks, key = { i, t -> "t$i-${t.id}" }, span = { _, _ -> GridItemSpan(maxLineSpan) }) { i, t ->
            TrackRow(vm, t, "%02d".format(i + 1), current = t.id == now?.id, showArtist = showArtist,
                actions = trackActions(vm, t), onClick = { vm.play(tracks, i) })
        }
    }
}

// ------------------------------------------------------------------ search

@Composable
fun SearchResults(vm: AppViewModel, lib: Library) {
    val q = vm.query.trim()
    val albums = remember(q, lib) { lib.albums.filter { it.title.contains(q, true) || it.sub.contains(q, true) }.take(40) }
    val artists = remember(q, lib) { lib.artists.filter { it.title.contains(q, true) }.take(40) }
    val tracks = remember(q, lib) {
        lib.tracks.filter { it.title.contains(q, true) || it.artist.contains(q, true) || it.album.contains(q, true) }.take(200)
    }
    if (albums.isEmpty() && artists.isEmpty() && tracks.isEmpty()) { Message(stringResource(R.string.no_results)); return }
    LazyVerticalGrid(
        columns = GridCells.Adaptive(if (vm.listMode) 320.dp else 150.dp),
        contentPadding = PaddingValues(12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        items(albums, key = { "a${it.key}" }) { TileItem(vm, it, vm.listMode) }
        items(artists, key = { "r${it.key}" }) { TileItem(vm, it, vm.listMode) }
        itemsIndexed(tracks, key = { i, t -> "s$i-${t.id}" }, span = { _, _ -> GridItemSpan(maxLineSpan) }) { i, t ->
            TrackRow(vm, t, "%02d".format(i + 1), current = t.id == vm.nowTrack?.id, showArtist = true,
                actions = trackActions(vm, t), onClick = { vm.play(tracks, i) })
        }
    }
}

// ------------------------------------------------------------------ router

@Composable
fun BrowserContent(vm: AppViewModel, lib: Library) {
    val open = vm.openTile
    when {
        vm.query.isNotBlank() -> SearchResults(vm, lib)
        open != null -> NodeScreen(vm, tileTitle(open), tileSub(open), emptyList(), open.tracks, open.tracks)
        else -> when (vm.mode) {
            Mode.FOLDERS -> {
                val node = vm.folderStack.lastOrNull() ?: lib.start
                val isRoot = vm.folderStack.isEmpty()
                NodeScreen(
                    vm, if (isRoot) null else node.name, stringResource(R.string.tracks_n, node.all().size),
                    lib.folderTiles(node), node.tracks, node.all(),
                )
            }
            Mode.ALBUMS -> TileGrid(vm, lib.albums)
            Mode.ARTISTS -> TileGrid(vm, lib.artists)
            Mode.GENRES -> TileGrid(vm, lib.genres)
            Mode.RECENT -> TileGrid(vm, lib.recent)
            Mode.PLAYLISTS -> TileGrid(vm, vm.playlistTiles(), stringResource(R.string.no_playlists))
            Mode.FAVORITES -> {
                val favs = vm.favoriteTracks()
                NodeScreen(vm, null, "", emptyList(), favs, favs, stringResource(R.string.no_favorites))
            }
        }
    }
}
