package app.remo.tv.ui.components

import android.os.Build
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.remo.tv.ui.theme.Remo
import kotlin.math.cos
import kotlin.math.sin

/**
 * Neon light for the dark theme.
 *
 * [neonGlow] paints a blurred halo of [color] around the element's bounds (a rounded rect with [corner],
 * or a circle when [corner] is null). Blurred shadows on shapes need API 28+ with hardware
 * rendering; older phones simply get no halo. Apply it before clip/background in the chain.
 */
fun Modifier.neonGlow(color: Color, radius: Dp = 14.dp, corner: Dp? = null, intensity: Float = 1f): Modifier =
    if (intensity <= 0.01f || Build.VERSION.SDK_INT < 28) this
    else drawBehind {
        val col = color.copy(alpha = (color.alpha * intensity).coerceIn(0f, 1f))
        drawIntoCanvas { cv ->
            val p = Paint().asFrameworkPaint().apply {
                isAntiAlias = true
                this.color = col.copy(alpha = col.alpha * 0.6f).toArgb()
                setShadowLayer(radius.toPx(), 0f, 0f, col.toArgb())
            }
            if (corner == null) {
                cv.nativeCanvas.drawCircle(size.width / 2f, size.height / 2f, size.minDimension / 2f - 1f, p)
            } else {
                val r = corner.toPx()
                cv.nativeCanvas.drawRoundRect(1f, 1f, size.width - 1f, size.height - 1f, r, r, p)
            }
        }
    }

/** One shared clock for rotating rims so every neon element on screen moves in sync. */
@Composable
fun rememberNeonSpin(periodMs: Int = 6000): State<Float> {
    if (LocalReduceMotion.current) return remember { mutableFloatStateOf(0f) }
    val t = rememberInfiniteTransition(label = "spin")
    return t.animateFloat(0f, 360f, infiniteRepeatable(tween(periodMs, easing = LinearEasing), RepeatMode.Restart), label = "deg")
}

/** Slow breathing 0..1 for glows that should feel alive. */
@Composable
fun rememberBreath(periodMs: Int = 2600): State<Float> {
    if (LocalReduceMotion.current) return remember { mutableFloatStateOf(0.5f) }
    val t = rememberInfiniteTransition(label = "breath")
    return t.animateFloat(0f, 1f, infiniteRepeatable(tween(periodMs, easing = androidx.compose.animation.core.FastOutSlowInEasing), RepeatMode.Reverse), label = "b")
}

/** Rotating gradient stroke drawn over the element, inset by half the stroke. Circle only. */
fun Modifier.neonRim(degrees: Float, colors: List<Color>, width: Dp = 1.5.dp, alpha: Float = 1f): Modifier =
    drawWithContent {
        drawContent()
        if (alpha <= 0.01f) return@drawWithContent
        val w = width.toPx()
        rotate(degrees) {
            drawCircle(
                Brush.sweepGradient(colors + colors.first()),
                radius = size.minDimension / 2f - w / 2f,
                style = Stroke(w),
                alpha = alpha,
            )
        }
    }

/**
 * Ambient backdrop for the dark theme: three large, very soft colour clouds drifting
 * slowly behind everything, like light from a TV in a dark room.
 */
@Composable
fun NeonBackdrop(modifier: Modifier) {
    val c = Remo.colors
    if (!c.dark) return
    val reduce = LocalReduceMotion.current
    val t = rememberInfiniteTransition(label = "bg")
    val a by t.animateFloat(0f, 6.2832f, infiniteRepeatable(tween(if (reduce) 1 else 24000, easing = LinearEasing)), label = "a")
    val phase = if (reduce) 0.8f else a
    Canvas(modifier) {
        val w = size.width; val h = size.height
        fun cloud(col: Color, cx: Float, cy: Float, r: Float, alpha: Float) =
            drawCircle(Brush.radialGradient(listOf(col.copy(alpha = alpha), col.copy(alpha = alpha * 0.35f), Color.Transparent), Offset(cx, cy), r), r, Offset(cx, cy))
        cloud(c.neonA, w * (0.15f + 0.10f * cos(phase)), h * (0.10f + 0.05f * sin(phase)), w * 0.95f, 0.16f)
        cloud(c.neonB, w * (0.95f + 0.08f * sin(phase * 1.3f)), h * (0.42f + 0.06f * cos(phase)), w * 0.80f, 0.11f)
        cloud(c.neonC, w * (0.30f + 0.12f * sin(phase)), h * (0.98f + 0.04f * cos(phase * 0.7f)), w * 0.85f, 0.08f)
    }
}
