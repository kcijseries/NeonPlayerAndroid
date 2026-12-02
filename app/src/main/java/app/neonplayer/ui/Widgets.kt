package app.neonplayer.ui

import android.graphics.Bitmap
import android.os.SystemClock
import android.util.LruCache
import android.util.Size
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size as GSize
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.neonplayer.data.Track
import app.neonplayer.playback.SpectrumTap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

// ---------------------------------------------------------------- covers

private val coverCache = LruCache<String, ImageBitmap>(96)

@Composable
fun rememberCover(track: Track?, px: Int): ImageBitmap? {
    val ctx = LocalContext.current
    return produceState<ImageBitmap?>(null, track?.id, px) {
        if (track == null) { value = null; return@produceState }
        val key = if (track.albumId > 0) "a${track.albumId}@$px" else "t${track.id}@$px"
        val hit = coverCache.get(key)
        if (hit != null) { value = hit; return@produceState }
        value = withContext(Dispatchers.IO) {
            try {
                val bmp: Bitmap = ctx.contentResolver.loadThumbnail(track.uri, Size(px, px), null)
                bmp.asImageBitmap().also { coverCache.put(key, it) }
            } catch (e: Exception) { null }
        }
    }.value
}

@Composable
fun CoverImage(track: Track?, px: Int, modifier: Modifier = Modifier) {
    val bmp = rememberCover(track, px)
    if (bmp != null) {
        Image(bmp, null, modifier, contentScale = ContentScale.Crop)
    } else {
        Box(modifier.background(Brush.linearGradient(listOf(Color(0xFF2A1068), Color(0xFF6A1B6E)))),
            contentAlignment = Alignment.Center) {
            Text("♫", color = Color(0x99FFFFFF), fontSize = 28.sp)
        }
    }
}

// ---------------------------------------------------------------- spectrum

/** Segmented cyan-to-magenta equalizer with a short reflection (the 2.0/2.1 classic look). */
@Composable
fun SpectrumView(modifier: Modifier = Modifier, bars: Int = 44, reflect: Boolean = true, seg: Dp = 6.dp) {
    val levels = remember(bars) { FloatArray(bars) }
    var tick by remember { mutableLongStateOf(0L) }
    LaunchedEffect(bars) {
        while (true) {
            delay(40)
            val src = SpectrumTap.fresh()
            for (i in 0 until bars) {
                if (src != null) {
                    val k = src.size.toFloat() / bars
                    val lo = (i * k).toInt()
                    val hi = maxOf(lo + 1, ((i + 1) * k).toInt()).coerceAtMost(src.size)
                    var t = 0f
                    for (j in lo until hi) if (src[j] > t) t = src[j]
                    levels[i] = if (t > levels[i]) t else levels[i] * 0.8f + t * 0.2f
                } else {
                    levels[i] *= 0.88f
                }
            }
            tick = SystemClock.uptimeMillis()
        }
    }
    Canvas(modifier) {
        @Suppress("UNUSED_VARIABLE") val invalidate = tick
        val w = size.width; val h = size.height
        val topH = if (reflect) h * 0.72f else h
        val bw = w / bars
        val segPx = seg.toPx()
        val step = segPx + 2.dp.toPx()
        val maxSeg = maxOf(1, (topH / step).toInt())
        for (i in 0 until bars) {
            val col = lerp(Cyan, Magenta, i / maxOf(1, bars - 1).toFloat())
            val n = maxOf(1, (levels[i] * maxSeg).toInt())
            val x = i * bw
            for (s in 0 until n) {
                drawRect(col, Offset(x, topH - (s + 1) * step), GSize(bw - 2.dp.toPx(), segPx))
                if (reflect && s * step < h - topH) {
                    val a = 0.35f * (1f - s * step / maxOf(1f, h - topH))
                    drawRect(col.copy(alpha = a), Offset(x, topH + 2.dp.toPx() + s * step),
                        GSize(bw - 2.dp.toPx(), segPx))
                }
            }
        }
    }
}

// ---------------------------------------------------------------- icons / hex buttons

enum class Glyph { PLAY, PAUSE, NEXT, PREV, SHUFFLE, REPEAT, REPEAT_ONE, CLOSE, BACK }

@Composable
fun GlyphIcon(glyph: Glyph, color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val w = size.width; val h = size.height
        val sw = w * 0.09f
        fun tri(x0: Float, x1: Float): Path = Path().apply {
            moveTo(x0, h * 0.25f); lineTo(x1, h * 0.5f); lineTo(x0, h * 0.75f); close()
        }
        when (glyph) {
            Glyph.PLAY -> drawPath(tri(w * 0.32f, w * 0.74f), color)
            Glyph.PAUSE -> {
                drawRect(color, Offset(w * 0.29f, h * 0.24f), GSize(w * 0.14f, h * 0.52f))
                drawRect(color, Offset(w * 0.57f, h * 0.24f), GSize(w * 0.14f, h * 0.52f))
            }
            Glyph.NEXT -> {
                drawPath(tri(w * 0.25f, w * 0.62f), color)
                drawRect(color, Offset(w * 0.66f, h * 0.25f), GSize(w * 0.09f, h * 0.5f))
            }
            Glyph.PREV -> {
                drawPath(Path().apply {
                    moveTo(w * 0.75f, h * 0.25f); lineTo(w * 0.38f, h * 0.5f); lineTo(w * 0.75f, h * 0.75f); close()
                }, color)
                drawRect(color, Offset(w * 0.25f, h * 0.25f), GSize(w * 0.09f, h * 0.5f))
            }
            Glyph.SHUFFLE -> {
                val p1 = Path().apply {
                    moveTo(w * 0.15f, h * 0.3f); lineTo(w * 0.4f, h * 0.3f)
                    lineTo(w * 0.6f, h * 0.7f); lineTo(w * 0.78f, h * 0.7f)
                }
                val p2 = Path().apply {
                    moveTo(w * 0.15f, h * 0.7f); lineTo(w * 0.4f, h * 0.7f)
                    lineTo(w * 0.6f, h * 0.3f); lineTo(w * 0.78f, h * 0.3f)
                }
                drawPath(p1, color, style = Stroke(sw)); drawPath(p2, color, style = Stroke(sw))
                for (y in listOf(0.3f, 0.7f)) drawPath(Path().apply {
                    moveTo(w * 0.76f, h * (y - 0.1f)); lineTo(w * 0.9f, h * y); lineTo(w * 0.76f, h * (y + 0.1f)); close()
                }, color)
            }
            Glyph.REPEAT, Glyph.REPEAT_ONE -> {
                drawRoundRect(color, Offset(w * 0.2f, h * 0.3f), GSize(w * 0.6f, h * 0.4f),
                    androidx.compose.ui.geometry.CornerRadius(w * 0.1f), style = Stroke(sw))
                drawPath(Path().apply {
                    moveTo(w * 0.62f, h * 0.18f); lineTo(w * 0.78f, h * 0.3f); lineTo(w * 0.62f, h * 0.42f); close()
                }, color)
                drawPath(Path().apply {
                    moveTo(w * 0.38f, h * 0.58f); lineTo(w * 0.22f, h * 0.7f); lineTo(w * 0.38f, h * 0.82f); close()
                }, color)
            }
            Glyph.CLOSE -> {
                drawLine(color, Offset(w * 0.3f, h * 0.3f), Offset(w * 0.7f, h * 0.7f), sw)
                drawLine(color, Offset(w * 0.7f, h * 0.3f), Offset(w * 0.3f, h * 0.7f), sw)
            }
            Glyph.BACK -> drawPath(Path().apply {
                moveTo(w * 0.62f, h * 0.25f); lineTo(w * 0.36f, h * 0.5f); lineTo(w * 0.62f, h * 0.75f)
            }, color, style = Stroke(sw))
        }
    }
}

@Composable
fun HexButton(
    glyph: Glyph, size: Dp, onClick: () -> Unit, modifier: Modifier = Modifier,
    active: Boolean = false, c1: Color = Pink, c2: Color = Cyan,
) {
    val tint = if (active) Yellow else Color.White
    Box(
        modifier.size(size)
            .clip(HexShape)
            .background(if (active) Color(0x40FCEE0A) else Color(0x66100A2C), HexShape)
            .neonBorder(c1, c2, HexShape, 2.dp)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        GlyphIcon(glyph, tint, Modifier.size(size * 0.62f))
        if (glyph == Glyph.REPEAT_ONE) Text("1", color = tint, fontSize = (size.value * 0.2f).sp, fontWeight = FontWeight.Bold)
    }
}

fun fmtTime(ms: Long): String {
    val s = (ms / 1000).coerceAtLeast(0)
    return "%d:%02d".format(s / 60, s % 60)
}
