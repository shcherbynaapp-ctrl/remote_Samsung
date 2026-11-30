package app.remo.tv.ui.components

import app.remo.tv.util.tr

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.remo.tv.ui.theme.Remo
import app.remo.tv.ui.theme.RemoIcons
import kotlinx.coroutines.delay

/** System "remove animations": keep only opacity changes. */
val LocalReduceMotion = staticCompositionLocalOf { false }

/**
 * Entrance for screen content: rows rise 16 dp and fade in, 45 ms apart, emphasized easing.
 * Runs once per composition of the screen.
 */
@Composable
fun Modifier.staggerIn(index: Int): Modifier {
    val reduce = LocalReduceMotion.current
    val p = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        delay(45L * index.coerceAtMost(10))
        p.animateTo(1f, tween(if (reduce) 160 else 420, easing = Emphasized))
    }
    return graphicsLayer {
        alpha = p.value
        if (!reduce) {
            translationY = (1f - p.value) * 16.dp.toPx()
            val s = 0.97f + 0.03f * p.value
            scaleX = s; scaleY = s
        }
    }
}

/** Soft elevation for keys and cards in the light theme, as in the design (0 1px 2px). */
@Composable
fun Modifier.softShadow(shape: Shape, elevation: Dp = 1.5.dp): Modifier =
    if (Remo.colors.dark) this
    else shadow(elevation, shape, clip = false, ambientColor = Color(0x220A0E1E), spotColor = Color(0x330A0E1E))

/** Expanding rings, e.g. behind the power button when the TV is off. */
@Composable
fun PulseRings(color: Color, modifier: Modifier, rings: Int = 2, periodMs: Int = 2000) {
    if (LocalReduceMotion.current) return
    val t = rememberInfiniteTransition(label = "pulse")
    val p by t.animateFloat(0f, 1f, infiniteRepeatable(tween(periodMs, easing = LinearEasing), RepeatMode.Restart), label = "p")
    Canvas(modifier) {
        val base = size.minDimension / 2f
        for (i in 0 until rings) {
            val q = (p + i.toFloat() / rings) % 1f
            drawCircle(color.copy(alpha = 0.45f * (1f - q)), base * (0.55f + 0.45f * q), style = Stroke(2.dp.toPx()))
        }
    }
}

data class Tip(val id: String, val text: String, val icon: ImageVector = RemoIcons.Info)

/**
 * A small dismissible hint card. Shows the first tip from [tips] that is not dismissed.
 * Tips can be turned off or brought back in Settings.
 */
@Composable
fun TipCard(tips: List<Tip>, enabled: Boolean, dismissed: Set<String>, onDismiss: (String) -> Unit, modifier: Modifier = Modifier) {
    val c = Remo.colors
    val tip = tips.firstOrNull { it.id !in dismissed }
    var shown by remember(tip?.id) { mutableStateOf(false) }
    LaunchedEffect(tip?.id) { delay(350); shown = true }
    AnimatedVisibility(
        visible = enabled && tip != null && shown,
        modifier = modifier,
        enter = expandVertically(spring(dampingRatio = 0.85f, stiffness = 380f)) + fadeIn(tween(260)),
        exit = shrinkVertically(tween(220, easing = Emphasized)) + fadeOut(tween(160)),
    ) {
        if (tip != null) {
            val shape = RoundedCornerShape(16.dp)
            Row(
                Modifier.fillMaxWidth().softShadow(shape).clip(shape)
                    .background(Brush.horizontalGradient(listOf(lerp(c.surface, c.accent, 0.10f), c.surface)))
                    .keyEdge(shape)
                    .padding(start = 12.dp, top = 10.dp, bottom = 10.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(Modifier.size(30.dp).clip(RoundedCornerShape(10.dp)).background(c.accentContainer), contentAlignment = Alignment.Center) {
                    Icon(tip.icon, null, Modifier.size(17.dp), tint = c.accent)
                }
                Text(tip.text, style = Remo.type.small.copy(fontSize = 13.5.sp), color = c.ink, modifier = Modifier.weight(1f))
                IconButton44(RemoIcons.Close, tr("Скрыть подсказку"), tint = c.muted) { onDismiss(tip.id) }
            }
        }
    }
}

/** Bounce used when something gets selected: 0.82 → 1 with a lively spring. */
@Composable
fun rememberSelectBounce(selected: Boolean): Float {
    val reduce = LocalReduceMotion.current
    val s = remember { Animatable(1f) }
    LaunchedEffect(selected) {
        if (selected && !reduce) {
            s.snapTo(0.82f)
            s.animateTo(1f, spring(dampingRatio = 0.42f, stiffness = 600f))
        }
    }
    return s.value
}
