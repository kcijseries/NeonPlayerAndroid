package app.neonplayer.ui

import android.app.Activity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.window.layout.FoldingFeature
import androidx.window.layout.WindowInfoTracker

data class FoldState(val tabletop: Boolean = false, val book: Boolean = false)

/** Posture of a foldable: half-opened with a horizontal hinge = tabletop, with a vertical hinge = book. */
@Composable
fun rememberFoldState(): FoldState {
    val activity = LocalContext.current as? Activity ?: return FoldState()
    val flow = remember(activity) { WindowInfoTracker.getOrCreate(activity).windowLayoutInfo(activity) }
    val info by flow.collectAsState(initial = null)
    val fold = info?.displayFeatures?.filterIsInstance<FoldingFeature>()?.firstOrNull() ?: return FoldState()
    val half = fold.state == FoldingFeature.State.HALF_OPENED
    return FoldState(
        tabletop = half && fold.orientation == FoldingFeature.Orientation.HORIZONTAL,
        book = half && fold.orientation == FoldingFeature.Orientation.VERTICAL,
    )
}
