package app.remo.tv.ui.components

import app.remo.tv.util.tr

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.remo.tv.net.Keys
import app.remo.tv.ui.theme.Remo
import app.remo.tv.util.Haptic
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Hairline edge used by every key and card (inset highlight in dark, outline in light). */
@Composable
fun Modifier.keyEdge(shape: Shape): Modifier = border(1.dp, Remo.colors.keyEdge, shape)

/**
 * Press behaviour from the design: scale to 0.93 in 80 ms, spring back (stiffness 800, damping 0.6),
 * optional auto-repeat every 120 ms after 420 ms.
 */
@Composable
fun Modifier.pressable(
    label: String,
    repeat: Boolean = false,
    enabled: Boolean = true,
    onPressedChange: (Boolean) -> Unit = {},
    onRepeat: () -> Unit = {},
    onPress: () -> Unit,
): Modifier {
    val press by rememberUpdatedState(onPress)
    val rep by rememberUpdatedState(onRepeat)
    val changed by rememberUpdatedState(onPressedChange)
    val scope = rememberCoroutineScope()
    val scale = remember { Animatable(1f) }
    return this
        .semantics {
            contentDescription = label
            role = Role.Button
            onClick { press(); true }
        }
        .scale(scale.value)
        .pointerInput(enabled, repeat) {
            if (!enabled) return@pointerInput
            detectTapGestures(onPress = {
                changed(true)
                scope.launch { scale.animateTo(0.93f, tween(80, easing = FastOutSlowInEasing)) }
                press()
                coroutineScope {
                    val job = if (repeat) launch {
                        delay(420)
                        while (true) {
                            rep()
                            delay(120)
                        }
                    } else null
                    tryAwaitRelease()
                    job?.cancel()
                }
                changed(false)
                scope.launch {
                    scale.animateTo(1f, spring(dampingRatio = 0.6f, stiffness = 800f))
                }
            })
        }
}

/** Base key: rounded surface with an icon or text inside. */
@Composable
fun RemoKey(
    label: String,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(20.dp),
    minHeight: Dp = 52.dp,
    repeat: Boolean = false,
    container: Color = Remo.colors.key,
    pressedContainer: Color = Remo.colors.pressed,
    edge: Boolean = true,
    glowCorner: Dp = 20.dp,
    onRepeat: () -> Unit = {},
    onPress: () -> Unit,
    content: @Composable BoxScope.(pressed: Boolean) -> Unit,
) {
    var pressed by remember { mutableStateOf(false) }
    val bg by animateColorAsState(if (pressed) pressedContainer else container, tween(if (pressed) 60 else 220), label = "key")
    // Accent glow ring: flashes in on press, fades out slowly after release.
    val glow by animateFloatAsState(if (pressed) 1f else 0f, tween(if (pressed) 70 else 380), label = "glow")
    val accent = Remo.colors.accent
    val dark = Remo.colors.dark
    Box(
        modifier = modifier
            .defaultMinSize(minHeight = Remo.sizes.key(minHeight))
            .pressable(label, repeat, onPressedChange = { pressed = it }, onRepeat = onRepeat, onPress = onPress)
            .then(if (dark && container.alpha > 0f) Modifier.neonGlow(accent, 14.dp, glowCorner, 0.85f * glow) else Modifier)
            .then(if (container.alpha > 0f) Modifier.softShadow(shape, if (pressed) 0.5.dp else 1.5.dp) else Modifier)
            .clip(shape)
            .background(bg)
            .then(if (edge) Modifier.keyEdge(shape) else Modifier)
            .then(if (glow > 0.01f) Modifier.border(1.5.dp, accent.copy(alpha = 0.55f * glow), shape) else Modifier),
        contentAlignment = Alignment.Center,
    ) { content(pressed) }
}

/** A key bound to a TV command. */
@Composable
fun CommandKey(
    key: String,
    icon: ImageVector? = null,
    modifier: Modifier = Modifier,
    caption: String? = null,
    text: String? = null,
    label: String = Keys.label(key),
    haptic: Haptic = Haptic.TAP,
    tint: Color = Remo.colors.ink,
    shape: Shape = RoundedCornerShape(20.dp),
    minHeight: Dp = if (caption != null) 62.dp else 52.dp,
    container: Color = Remo.colors.key,
    edge: Boolean = true,
) {
    val actions = LocalActions.current
    val repeat = key in Keys.repeating
    RemoKey(
        label = label,
        modifier = modifier,
        shape = shape,
        minHeight = minHeight,
        repeat = repeat,
        container = container,
        edge = edge,
        onRepeat = { actions.key(key, Haptic.REPEAT, repeat = true) },
        onPress = { actions.key(key, haptic) },
    ) {
        KeyFace(icon, caption, text, tint)
    }
}

@Composable
fun KeyFace(icon: ImageVector?, caption: String?, text: String?, tint: Color = Remo.colors.ink) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        if (icon != null) Icon(icon, null, Modifier.size(22.dp), tint = tint)
        if (text != null) Text(text, style = Remo.type.glyph, color = tint)
        if (caption != null) {
            Spacer(Modifier.height(3.dp))
            Text(caption, style = Remo.type.label, color = Remo.colors.muted)
        }
    }
}

/** A key that does something in the app rather than sending a command. */
@Composable
fun ActionKey(
    label: String,
    icon: ImageVector?,
    modifier: Modifier = Modifier,
    caption: String? = null,
    tint: Color = Remo.colors.ink,
    minHeight: Dp = if (caption != null) 62.dp else 52.dp,
    shape: Shape = RoundedCornerShape(20.dp),
    onClick: () -> Unit,
) {
    val actions = LocalActions.current
    RemoKey(label = label, modifier = modifier, minHeight = minHeight, shape = shape, onPress = {
        actions.haptic(Haptic.TAP); onClick()
    }) { KeyFace(icon, caption, null, tint) }
}

/** Red, separated power button. */
@Composable
fun PowerKey(modifier: Modifier = Modifier, size: Dp = 52.dp, pulse: Boolean = false) {
    val c = Remo.colors
    val actions = LocalActions.current
    var pressed by remember { mutableStateOf(false) }
    val bg by animateColorAsState(if (pressed) c.error else lerp(c.key, c.error, 0.16f), tween(120), label = "pw")
    val pwGlow by animateFloatAsState(if (pressed) 1f else 0.28f, tween(if (pressed) 70 else 420), label = "pwg")
    if (pulse) {
        Box(modifier.size(size), contentAlignment = Alignment.Center) {
            PulseRings(c.error, Modifier.requiredSize(size + 22.dp))
            PowerKey(Modifier, size, pulse = false)
        }
        return
    }
    Box(
        modifier
            .size(size)
            .pressable(tr("Питание"), onPressedChange = { pressed = it }) { actions.key(Keys.POWER, Haptic.POWER) }
            .then(if (c.dark) Modifier.neonGlow(c.error, 14.dp, null, pwGlow) else Modifier)
            .clip(CircleShape)
            .background(bg),
        contentAlignment = Alignment.Center,
    ) {
        Icon(app.remo.tv.ui.theme.RemoIcons.Power, null, Modifier.size(22.dp), tint = if (pressed) Color.White else c.error)
    }
}

/** Plain round icon button (44 dp), e.g. settings gear and top-bar actions. */
@Composable
fun IconButton44(icon: ImageVector, label: String, modifier: Modifier = Modifier, tint: Color = Remo.colors.ink, onClick: () -> Unit) {
    val actions = LocalActions.current
    var pressed by remember { mutableStateOf(false) }
    Box(
        modifier
            .size(44.dp)
            .clip(CircleShape)
            .background(if (pressed) Remo.colors.pressed else Color.Transparent)
            .pressable(label, onPressedChange = { pressed = it }) { actions.haptic(Haptic.TAP); onClick() },
        contentAlignment = Alignment.Center,
    ) { Icon(icon, null, Modifier.size(22.dp), tint = tint) }
}

