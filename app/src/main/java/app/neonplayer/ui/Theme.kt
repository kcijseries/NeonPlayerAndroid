package app.neonplayer.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.Image
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import app.neonplayer.R

val Cyan = Color(0xFF00E5FF)
val Pink = Color(0xFFFF2A9D)
val Purple = Color(0xFF7B2FF7)
val Yellow = Color(0xFFFCEE0A)
val Magenta = Color(0xFFFF00C8)
val Violet = Color(0xFF9B6BFF)
val Ink = Color(0xFF06041A)
val TextMain = Color(0xFFE8E6FF)
val PanelFill = Color(0xB3100A2C)

val NeonFont = FontFamily(Font(R.font.neurofont))

private fun TextStyle.neon() = copy(fontFamily = NeonFont)

private val neonTypography: Typography = Typography().let {
    Typography(
        displayLarge = it.displayLarge.neon(), displayMedium = it.displayMedium.neon(),
        displaySmall = it.displaySmall.neon(), headlineLarge = it.headlineLarge.neon(),
        headlineMedium = it.headlineMedium.neon(), headlineSmall = it.headlineSmall.neon(),
        titleLarge = it.titleLarge.neon(), titleMedium = it.titleMedium.neon(),
        titleSmall = it.titleSmall.neon(), bodyLarge = it.bodyLarge.neon(),
        bodyMedium = it.bodyMedium.neon(), bodySmall = it.bodySmall.neon(),
        labelLarge = it.labelLarge.neon(), labelMedium = it.labelMedium.neon(),
        labelSmall = it.labelSmall.neon(),
    )
}

@Composable
fun NeonTheme(uiScalePercent: Int, content: @Composable () -> Unit) {
    val base = LocalDensity.current
    val scaled = Density(base.density, base.fontScale * (uiScalePercent / 100f))
    CompositionLocalProvider(LocalDensity provides scaled) {
        MaterialTheme(
            colorScheme = darkColorScheme(
                primary = Cyan, secondary = Pink, tertiary = Purple,
                background = Ink, surface = Color(0xFF120B33), onSurface = TextMain,
                onBackground = TextMain, surfaceVariant = Color(0xFF1B1245), onSurfaceVariant = TextMain,
            ),
            typography = neonTypography,
            content = content,
        )
    }
}

/** Rectangle with the top-left and bottom-right corners cut (the desktop app's "chamfer"). */
fun chamfer(cut: Dp): Shape = object : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val c = with(density) { cut.toPx() }.coerceAtMost(minOf(size.width, size.height) / 2f)
        return Outline.Generic(Path().apply {
            moveTo(c, 0f); lineTo(size.width, 0f); lineTo(size.width, size.height - c)
            lineTo(size.width - c, size.height); lineTo(0f, size.height); lineTo(0f, c); close()
        })
    }
}

val HexShape: Shape = object : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val w = size.width; val h = size.height
        return Outline.Generic(Path().apply {
            moveTo(w / 2, 0f); lineTo(w, h * 0.25f); lineTo(w, h * 0.75f)
            lineTo(w / 2, h); lineTo(0f, h * 0.75f); lineTo(0f, h * 0.25f); close()
        })
    }
}

fun Modifier.neonPanel(
    c1: Color = Pink, c2: Color = Cyan, cut: Dp = 14.dp, fill: Color = PanelFill, width: Dp = 1.5.dp,
): Modifier {
    val s = chamfer(cut)
    return this.clip(s).background(fill, s).border(width, Brush.linearGradient(listOf(c1, c2)), s)
}

fun Modifier.neonBorder(c1: Color = Cyan, c2: Color = Magenta, shape: Shape, width: Dp = 1.5.dp): Modifier =
    this.border(width, Brush.linearGradient(listOf(c1, c2)), shape)

@Composable
fun NeonBackground(content: @Composable BoxScope.() -> Unit) {
    Box(Modifier.fillMaxSize().background(Ink)) {
        Image(
            painter = painterResource(R.drawable.skyline),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            alpha = 0.55f,
            modifier = Modifier.fillMaxSize(),
        )
        Box(Modifier.fillMaxSize().background(
            Brush.verticalGradient(listOf(Color(0x99060418), Color(0xCC06041A)))))
        content()
    }
}
