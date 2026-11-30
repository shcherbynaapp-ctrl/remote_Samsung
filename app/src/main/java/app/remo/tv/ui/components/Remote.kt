package app.remo.tv.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.remo.tv.net.Keys
import app.remo.tv.ui.theme.Remo
import app.remo.tv.ui.theme.RemoIcons
import app.remo.tv.util.Haptic
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.hypot

/** Round D-pad, 248 dp: four 45°-rotated sectors and a 98 dp OK in the middle. */
@Composable
fun DPad(modifier: Modifier = Modifier) {
    val c = Remo.colors
    val actions = LocalActions.current
    val size = Remo.sizes.key(248.dp)
    var active by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val pressedFill = lerp(c.key, c.accent, 0.24f)
    val upBg by animateColorAsState(if (active == Keys.UP) pressedFill else c.key, tween(120), label = "u")
    val downBg by animateColorAsState(if (active == Keys.DOWN) pressedFill else c.key, tween(120), label = "d")
    val leftBg by animateColorAsState(if (active == Keys.LEFT) pressedFill else c.key, tween(120), label = "l")
    val rightBg by animateColorAsState(if (active == Keys.RIGHT) pressedFill else c.key, tween(120), label = "r")

    Box(
        modifier
            .size(size)
            .clip(CircleShape)
            .border(1.dp, c.line, CircleShape)
            .semantics { contentDescription = "Кнопки навигации" }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    val r = this.size.width / 2f
                    val dx = down.position.x - r
                    val dy = down.position.y - r
                    if (hypot(dx, dy) < 49.dp.toPx() * (r / 124.dp.toPx())) return@awaitEachGesture
                    val key = if (abs(dx) > abs(dy)) (if (dx > 0) Keys.RIGHT else Keys.LEFT) else (if (dy > 0) Keys.DOWN else Keys.UP)
                    active = key
                    actions.key(key)
                    var job: Job? = scope.launch {
                        delay(420)
                        while (true) { actions.key(key, Haptic.REPEAT, repeat = true); delay(120) }
                    }
                    waitForUpOrCancellation()
                    job?.cancel(); job = null
                    active = null
                }
            },
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val r = this.size.minDimension / 2f
            val center = Offset(r, r)
            // Sectors as 90° wedges centred on each direction.
            drawArc(rightBg, -45f, 90f, true, Offset.Zero, Size(r * 2, r * 2))
            drawArc(downBg, 45f, 90f, true, Offset.Zero, Size(r * 2, r * 2))
            drawArc(leftBg, 135f, 90f, true, Offset.Zero, Size(r * 2, r * 2))
            drawArc(upBg, 225f, 90f, true, Offset.Zero, Size(r * 2, r * 2))
            // 3 dp gaps between sectors, in the background colour.
            val g = 3.dp.toPx()
            val d = r * 0.7072f
            drawLine(c.bg, center + Offset(-d, -d), center + Offset(d, d), g)
            drawLine(c.bg, center + Offset(-d, d), center + Offset(d, -d), g)
        }
        val arrowOffset = size / 2 - 34.dp
        DirIcon(RemoIcons.Up, active == Keys.UP, Modifier.align(Alignment.Center).offset(y = -arrowOffset))
        DirIcon(RemoIcons.Down, active == Keys.DOWN, Modifier.align(Alignment.Center).offset(y = arrowOffset))
        DirIcon(RemoIcons.Left, active == Keys.LEFT, Modifier.align(Alignment.Center).offset(x = -arrowOffset))
        DirIcon(RemoIcons.Right, active == Keys.RIGHT, Modifier.align(Alignment.Center).offset(x = arrowOffset))
        // Hidden-but-accessible arrow buttons for TalkBack.
        Box(Modifier.align(Alignment.TopCenter).size(1.dp).a11yKey(Keys.UP))
        Box(Modifier.align(Alignment.BottomCenter).size(1.dp).a11yKey(Keys.DOWN))
        Box(Modifier.align(Alignment.CenterStart).size(1.dp).a11yKey(Keys.LEFT))
        Box(Modifier.align(Alignment.CenterEnd).size(1.dp).a11yKey(Keys.RIGHT))
        OkButton(Modifier.align(Alignment.Center))
    }
}

@Composable
private fun Modifier.a11yKey(key: String): Modifier {
    val actions = LocalActions.current
    val label = when (key) {
        Keys.UP -> "Стрелка вверх"; Keys.DOWN -> "Стрелка вниз"; Keys.LEFT -> "Стрелка влево"; else -> "Стрелка вправо"
    }
    return semantics {
        contentDescription = label
        role = Role.Button
        onClick { actions.key(key); true }
    }
}

@Composable
private fun DirIcon(icon: ImageVector, active: Boolean, modifier: Modifier) {
    val c = Remo.colors
    val tint by animateColorAsState(if (active) c.accent else c.muted, tween(120), label = "dir")
    Icon(icon, null, modifier.size(28.dp), tint = tint)
}

@Composable
private fun OkButton(modifier: Modifier) {
    val c = Remo.colors
    val actions = LocalActions.current
    var pressed by remember { mutableStateOf(false) }
    val bg by animateColorAsState(if (pressed) c.accent else c.surface, tween(120), label = "ok")
    val size = Remo.sizes.key(98.dp)
    Box(
        modifier
            .size(size)
            .pressable("OK", onPressedChange = { pressed = it }) { actions.key(Keys.ENTER, Haptic.OK) }
            .clip(CircleShape)
            .background(c.bg)
            .padding(5.dp)
            .clip(CircleShape)
            .background(bg)
            .border(1.5.dp, c.accent.copy(alpha = 0.45f), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Text("OK", style = Remo.type.glyph.copy(fontSize = 20.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold), color = if (pressed) Color.White else c.accent)
    }
}

/** Volume and channel rockers, with list / guide keys between them. Mirrored for left-handed mode. */
@Composable
fun Rockers(leftHanded: Boolean, modifier: Modifier = Modifier) {
    val vol = @Composable { Rocker(Keys.VOLUP, RemoIcons.Plus, "Громк.", Keys.VOLDOWN, RemoIcons.Minus, "Громкость плюс", "Громкость минус") }
    val ch = @Composable { Rocker(Keys.CHUP, RemoIcons.Up, "Канал", Keys.CHDOWN, RemoIcons.Down, "Канал плюс", "Канал минус") }
    Row(modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.width(84.dp).fillMaxHeight()) { if (leftHanded) ch() else vol() }
        Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            CommandKey(Keys.CH_LIST, RemoIcons.Channels, Modifier.fillMaxWidth().weight(1f), caption = "Каналы")
            CommandKey(Keys.GUIDE, RemoIcons.Guide, Modifier.fillMaxWidth().weight(1f), caption = "Телегид")
        }
        Box(Modifier.width(84.dp).fillMaxHeight()) { if (leftHanded) vol() else ch() }
    }
}

@Composable
private fun Rocker(
    upKey: String, upIcon: ImageVector, title: String, downKey: String, downIcon: ImageVector,
    upLabel: String, downLabel: String,
) {
    val c = Remo.colors
    val shape = RoundedCornerShape(30.dp)
    Column(
        Modifier.fillMaxSize().clip(shape).background(c.key).keyEdge(shape),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        CommandKey(upKey, upIcon, Modifier.fillMaxWidth(), label = upLabel, minHeight = 60.dp, shape = RoundedCornerShape(0.dp), container = Color.Transparent, edge = false)
        Text(title, style = Remo.type.label, color = c.muted, modifier = Modifier.padding(vertical = 6.dp))
        CommandKey(downKey, downIcon, Modifier.fillMaxWidth(), label = downLabel, minHeight = 60.dp, shape = RoundedCornerShape(0.dp), container = Color.Transparent, edge = false)
    }
}

