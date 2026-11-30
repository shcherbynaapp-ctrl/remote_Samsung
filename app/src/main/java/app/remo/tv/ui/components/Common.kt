package app.remo.tv.ui.components

import app.remo.tv.util.tr

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.remember
import androidx.compose.ui.draw.scale
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.remo.tv.data.Protocol
import app.remo.tv.ui.theme.Remo
import app.remo.tv.ui.theme.RemoIcons
import app.remo.tv.util.Haptic

val Emphasized = CubicBezierEasing(0.2f, 0f, 0f, 1f)

enum class DotKind { OK, WARN, MUTED, ERROR }

@Composable
fun StatusDot(kind: DotKind) {
    val c = Remo.colors
    val color = when (kind) {
        DotKind.OK -> c.ok; DotKind.WARN -> c.warn; DotKind.MUTED -> c.muted; DotKind.ERROR -> c.irLed
    }
    val reduce = LocalReduceMotion.current
    val t = androidx.compose.animation.core.rememberInfiniteTransition(label = "dot")
    val breathe by t.animateFloat(
        0f, 1f,
        androidx.compose.animation.core.infiniteRepeatable(
            tween(if (kind == DotKind.WARN) 900 else 2200, easing = androidx.compose.animation.core.FastOutSlowInEasing),
            androidx.compose.animation.core.RepeatMode.Reverse,
        ),
        label = "b",
    )
    val b = if (reduce) 0.5f else breathe
    Box(
        Modifier
            .size(14.dp)
            .drawBehind {
                when (kind) {
                    DotKind.OK -> drawCircle(color.copy(alpha = 0.12f + 0.16f * b), radius = (5.5f + 1.5f * b).dp.toPx())
                    DotKind.WARN -> drawCircle(color.copy(alpha = 0.10f + 0.25f * b), radius = (4f + 3f * b).dp.toPx())
                    else -> Unit
                }
                drawCircle(color, radius = 4.dp.toPx())
            },
    )
}

/** Device pill at the top of every remote screen: TV name, status, link type. Tapping opens the TV list. */
@Composable
fun DeviceHeader(
    name: String,
    status: String,
    dot: DotKind,
    ir: Boolean,
    onDevice: () -> Unit,
    onSettings: () -> Unit,
    powerPulse: Boolean = false,
) {
    val c = Remo.colors
    val actions = LocalActions.current
    Row(Modifier.fillMaxWidth().heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        val shape = RoundedCornerShape(18.dp)
        Row(
            Modifier
                .weight(1f)
                .softShadow(shape)
                .clip(shape)
                .background(c.surface)
                .keyEdge(shape)
                .clickable(onClickLabel = tr("Выбрать телевизор")) { actions.haptic(Haptic.TAP); onDevice() }
                .padding(start = 8.dp, end = 10.dp, top = 7.dp, bottom = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                Modifier.size(38.dp).clip(RoundedCornerShape(12.dp))
                    .background(androidx.compose.ui.graphics.Brush.linearGradient(listOf(c.accentContainer, lerp(c.accentContainer, c.accent, 0.18f)))),
                contentAlignment = Alignment.Center,
            ) {
                Icon(if (ir) RemoIcons.Ir else RemoIcons.Tv, null, Modifier.size(20.dp), tint = c.accent)
            }
            Column(Modifier.weight(1f)) {
                Text(name, style = Remo.type.bodyStrong, color = c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    StatusDot(dot)
                    Spacer(Modifier.width(2.dp))
                    Text(status, style = Remo.type.label, color = c.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            Icon(RemoIcons.ChevronDown, null, Modifier.size(18.dp), tint = c.muted)
        }
        SettingsPill(onSettings)
        PowerKey(pulse = powerPulse)
    }
}

enum class Tab(private val ru: String) {
    REMOTE("Пульт"), TOUCH("Тачпад"), NUM("Цифры"), APPS("Приложения");

    val title: String get() = tr(ru)
}

/** Text button for Settings in the header: clearer than a gear icon. */
@Composable
fun SettingsPill(onClick: () -> Unit) {
    val c = Remo.colors
    val actions = LocalActions.current
    val shape = RoundedCornerShape(16.dp)
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.94f else 1f, spring(dampingRatio = 0.5f, stiffness = 700f), label = "sp")
    Box(
        Modifier
            .heightIn(min = 44.dp)
            .scale(scale)
            .softShadow(shape)
            .clip(shape)
            .background(if (pressed) c.pressed else c.surface)
            .keyEdge(shape)
            .clickable(interactionSource = interaction, indication = null, role = Role.Button) { actions.haptic(Haptic.TAP); onClick() }
            .padding(horizontal = 12.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(tr("Настройки"), style = Remo.type.caption, color = c.ink, maxLines = 1)
    }
}

@Composable
fun BottomNav(current: Tab, onSelect: (Tab) -> Unit) {
    val c = Remo.colors
    val actions = LocalActions.current
    Column(Modifier.fillMaxWidth().background(if (c.dark) c.bg.copy(alpha = 0.86f) else c.bg)) {
        HorizontalDivider(color = c.line, thickness = 1.dp)
        Row(Modifier.fillMaxWidth().padding(start = 10.dp, end = 10.dp, top = 6.dp, bottom = 4.dp)) {
            Tab.entries.forEach { t ->
                val on = t == current
                val pill by animateColorAsState(if (on) c.accentContainer else Color.Transparent, tween(250), label = "pill")
                val pillW by animateDpAsState(if (on) 58.dp else 32.dp, tween(250, easing = Emphasized), label = "pw")
                Column(
                    Modifier
                        .weight(1f)
                        .heightIn(min = 56.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .clickable(role = Role.Tab) { if (!on) { actions.haptic(Haptic.TAP); onSelect(t) } }
                        .padding(vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    val bounce = rememberSelectBounce(on)
                    val lit by animateFloatAsState(if (on && c.dark) 1f else 0f, tween(350), label = "lit")
                    Box(
                        Modifier.width(pillW).height(32.dp)
                            .neonGlow(c.accent, 12.dp, 16.dp, 0.55f * lit)
                            .clip(RoundedCornerShape(16.dp)).background(pill),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            modifier = Modifier.size(22.dp).scale(bounce),
                            imageVector = 
when (t) { Tab.REMOTE -> RemoIcons.Remote; Tab.TOUCH -> RemoIcons.Touch; Tab.NUM -> RemoIcons.Numbers; Tab.APPS -> RemoIcons.Apps },
                            contentDescription = null, tint = if (on) c.accent else c.muted,
                        )
                    }
                    Text(
                        t.title,
                        style = Remo.type.label.copy(fontWeight = if (on) FontWeight.SemiBold else FontWeight.Medium),
                        color = if (on) c.ink else c.muted,
                    )
                }
            }
        }
    }
}

data class ToastMsg(val text: String, val code: String?, val id: Long)

/** Command toast: slides down from the top in 220 ms, holds 1.1 s. */
@Composable
fun ToastHost(msg: ToastMsg?, visible: Boolean, modifier: Modifier = Modifier) {
    val c = Remo.colors
    AnimatedVisibility(
        visible = visible && msg != null,
        modifier = modifier,
        enter = slideInVertically(spring(dampingRatio = 0.72f, stiffness = 520f)) { -it * 2 } + fadeIn(tween(120)),
        exit = slideOutVertically(tween(220, easing = Emphasized)) { -it * 2 } + fadeOut(tween(200)),
    ) {
        if (msg != null) {
            Row(
                Modifier
                    .padding(top = 8.dp)
                    .clip(CircleShape)
                    .background(c.ink)
                    .padding(start = 16.dp, end = 14.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(msg.text, style = Remo.type.bodyStrong.copy(fontSize = 14.sp), color = c.bg, maxLines = 1)
                if (msg.code != null) {
                    Text(
                        msg.code,
                        style = Remo.type.small.copy(fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace, fontSize = 12.sp),
                        color = c.bg.copy(alpha = 0.65f), maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
fun Banner(text: String, actionLabel: String?, onAction: () -> Unit) {
    val c = Remo.colors
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(lerp(c.surface, c.warn, 0.16f))
            .padding(horizontal = 12.dp, vertical = 6.dp).heightIn(min = 36.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        CircularProgressIndicator(Modifier.size(16.dp), color = c.warn, strokeWidth = 2.dp)
        Text(text, style = Remo.type.body.copy(fontSize = 14.sp), color = c.ink, modifier = Modifier.weight(1f))
        if (actionLabel != null) TextLink(actionLabel, onClick = onAction)
    }
}

@Composable
fun PrimaryButton(text: String, modifier: Modifier = Modifier, icon: ImageVector? = null, enabled: Boolean = true, onClick: () -> Unit) {
    val c = Remo.colors
    BigButton(text, icon, if (enabled) c.accent else c.pressed, Color.White, modifier, enabled, false, onClick, neon = enabled && c.dark)
}

@Composable
fun SecondaryButton(text: String, modifier: Modifier = Modifier, icon: ImageVector? = null, onClick: () -> Unit) {
    val c = Remo.colors
    BigButton(text, icon, c.key, c.ink, modifier, true, true, onClick)
}

@Composable
private fun BigButton(
    text: String, icon: ImageVector?, bg: Color, fg: Color, modifier: Modifier, enabled: Boolean, edge: Boolean, onClick: () -> Unit,
    neon: Boolean = false,
) {
    val c = Remo.colors
    val actions = LocalActions.current
    val shape = RoundedCornerShape(18.dp)
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.98f else 1f, tween(80), label = "btn")
    Row(
        modifier.fillMaxWidth().scale(scale).defaultMinSize(minHeight = 54.dp)
            .then(if (neon) Modifier.neonGlow(c.neonA, 16.dp, 18.dp, if (pressed) 0.9f else 0.45f) else Modifier)
            .clip(shape)
            .then(
                if (neon) Modifier.background(Brush.horizontalGradient(listOf(lerp(c.neonA, Color.Black, if (pressed) 0.1f else 0f), lerp(c.neonB, Color.Black, if (pressed) 0.1f else 0f))))
                else Modifier.background(if (pressed) lerp(bg, Color.Black, 0.08f) else bg),
            )
            .then(if (edge) Modifier.keyEdge(shape) else Modifier)
            .clickable(interactionSource = interaction, indication = null, enabled = enabled, role = Role.Button) {
                actions.haptic(Haptic.TAP); onClick()
            }
            .padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (icon != null) { Icon(icon, null, Modifier.size(20.dp), tint = fg); Spacer(Modifier.width(8.dp)) }
        Text(text, style = Remo.type.button, color = fg, textAlign = TextAlign.Center)
    }
}

@Composable
fun TextLink(text: String, modifier: Modifier = Modifier, color: Color = Remo.colors.accent, onClick: () -> Unit) {
    val actions = LocalActions.current
    Box(
        modifier.heightIn(min = 44.dp).clip(RoundedCornerShape(12.dp))
            .clickable { actions.haptic(Haptic.TAP); onClick() }
            .padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center,
    ) { Text(text, style = Remo.type.bodyStrong, color = color) }
}

/** Top bar: back arrow, centred title, optional action. */
@Composable
fun TopBar(title: String, onBack: (() -> Unit)?, action: (@Composable () -> Unit)? = null) {
    Row(Modifier.fillMaxWidth().heightIn(min = 52.dp), verticalAlignment = Alignment.CenterVertically) {
        if (onBack != null) IconButton44(RemoIcons.Left, tr("Назад"), onClick = onBack) else Spacer(Modifier.width(44.dp))
        Text(title, style = Remo.type.bodyStrong, color = Remo.colors.ink, modifier = Modifier.weight(1f), textAlign = TextAlign.Center, maxLines = 1)
        if (action != null) action() else Spacer(Modifier.width(44.dp))
    }
}

@Composable
fun ScreenTitle(text: String, modifier: Modifier = Modifier, align: TextAlign = TextAlign.Start) {
    Text(text, style = Remo.type.display, color = Remo.colors.ink, textAlign = align, modifier = modifier.fillMaxWidth().padding(top = 6.dp, bottom = 8.dp))
}

@Composable
fun ScreenSub(text: String, modifier: Modifier = Modifier, align: TextAlign = TextAlign.Start) {
    Text(text, style = Remo.type.body, color = Remo.colors.muted, textAlign = align, modifier = modifier.fillMaxWidth().padding(bottom = 14.dp))
}

@Composable
fun Caption(text: String) {
    Text(text, style = Remo.type.caption, color = Remo.colors.muted, modifier = Modifier.padding(start = 4.dp, end = 4.dp, top = 18.dp, bottom = 8.dp))
}

@Composable
fun ProtocolBadge(protocol: Protocol) {
    val c = Remo.colors
    val (bg, fg) = when (protocol) {
        Protocol.TIZEN -> c.accentContainer to c.accent
        Protocol.ENCRYPTED -> c.warn.copy(alpha = 0.18f) to c.warn
        Protocol.LEGACY -> c.pressed to c.muted
        Protocol.IR -> c.irLed.copy(alpha = 0.16f) to c.irLed
    }
    Badge(protocol.label, bg, fg)
}

@Composable
fun Badge(text: String, bg: Color, fg: Color) {
    Text(
        text,
        style = Remo.type.caption.copy(fontSize = 12.sp),
        color = fg,
        maxLines = 1,
        modifier = Modifier.clip(CircleShape).background(bg).padding(horizontal = 9.dp, vertical = 4.dp),
    )
}

@Composable
fun IconTile(icon: ImageVector, size: Dp = 44.dp, iconSize: Dp = 22.dp, bg: Color = Remo.colors.pressed, tint: Color = Remo.colors.ink, radius: Dp = 14.dp) {
    Box(Modifier.size(size).clip(RoundedCornerShape(radius)).background(bg), contentAlignment = Alignment.Center) {
        Icon(icon, null, Modifier.size(iconSize), tint = tint)
    }
}

/** Card with a TV: icon, name (+ "Недавний"), model · year · IP, connection badge. */
@Composable
fun TvCard(name: String, subtitle: String, protocol: Protocol, recent: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val c = Remo.colors
    val actions = LocalActions.current
    val shape = RoundedCornerShape(20.dp)
    Row(
        modifier.fillMaxWidth().softShadow(shape).clip(shape).background(c.surface).keyEdge(shape)
            .clickable { actions.haptic(Haptic.TAP); onClick() }
            .padding(12.dp)
            .semantics { contentDescription = "$name, $subtitle, ${protocol.label}"; role = Role.Button },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        IconTile(RemoIcons.Tv)
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(name, style = Remo.type.bodyStrong, color = c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                if (recent) Text(tr("Недавний"), style = Remo.type.caption.copy(fontSize = 11.5.sp), color = c.ok)
            }
            Text(subtitle, style = Remo.type.label.copy(fontWeight = FontWeight.Normal), color = c.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        ProtocolBadge(protocol)
    }
}

/** Grouped card (settings, "other ways"). Rows inside are separated by hairlines. */
@Composable
fun Group(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(20.dp)
    Column(modifier.fillMaxWidth().softShadow(shape).clip(shape).background(Remo.colors.surface).keyEdge(shape), content = content)
}

@Composable
fun GroupDivider() = HorizontalDivider(color = Remo.colors.line, thickness = 1.dp)

@Composable
fun GroupRow(
    title: String,
    subtitle: String? = null,
    modifier: Modifier = Modifier,
    titleColor: Color = Remo.colors.ink,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable RowScope.() -> Unit)? = null,
    onClick: (() -> Unit)? = null,
) {
    val actions = LocalActions.current
    Row(
        modifier.fillMaxWidth().heightIn(min = 56.dp)
            .then(if (onClick != null) Modifier.clickable { actions.haptic(Haptic.TAP); onClick() } else Modifier)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        leading?.invoke()
        Column(Modifier.weight(1f)) {
            Text(title, style = Remo.type.body, color = titleColor)
            if (subtitle != null) Text(subtitle, style = Remo.type.label.copy(fontWeight = FontWeight.Normal), color = Remo.colors.muted)
        }
        trailing?.invoke(this)
    }
}

@Composable
fun RemoSwitch(on: Boolean) {
    val c = Remo.colors
    val bg by animateColorAsState(if (on) c.accent else c.pressed, tween(200), label = "sw")
    val x by animateDpAsState(if (on) 20.dp else 0.dp, tween(200, easing = Emphasized), label = "swx")
    Box(Modifier.width(50.dp).height(30.dp).clip(CircleShape).background(bg)) {
        Box(Modifier.offset(x = 3.dp + x, y = 3.dp).size(24.dp).clip(CircleShape).background(Color.White))
    }
}

@Composable
fun SwitchRow(title: String, subtitle: String? = null, on: Boolean, onToggle: () -> Unit) {
    GroupRow(
        title = title, subtitle = subtitle,
        modifier = Modifier.semantics { contentDescription = title + if (on) tr(", включено") else tr(", выключено") },
        trailing = { RemoSwitch(on) },
        onClick = onToggle,
    )
}

@Composable
fun <T> Segmented(options: List<Pair<T, String>>, selected: T, inset: Boolean = true, onSelect: (T) -> Unit) {
    val c = Remo.colors
    val actions = LocalActions.current
    Row(
        Modifier.fillMaxWidth().then(if (inset) Modifier.padding(start = 14.dp, end = 14.dp, bottom = 14.dp) else Modifier).clip(RoundedCornerShape(14.dp)).background(c.pressed).padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        options.forEach { (v, label) ->
            val on = v == selected
            Box(
                Modifier.weight(1f).heightIn(min = 38.dp).clip(RoundedCornerShape(11.dp))
                    .background(if (on) (if (c.dark) lerp(c.surface, c.accent, 0.22f) else c.surface) else Color.Transparent)
                    .clickable(role = Role.RadioButton) { actions.haptic(Haptic.TAP); onSelect(v) },
                contentAlignment = Alignment.Center,
            ) {
                Text(label, style = Remo.type.body.copy(fontSize = 13.5.sp, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal), color = if (on) c.ink else c.muted)
            }
        }
    }
}

@Composable
fun SectionLabel(text: String) {
    Text(text, style = Remo.type.bodyStrong.copy(fontSize = 14.sp), color = Remo.colors.ink, modifier = Modifier.padding(start = 14.dp, end = 14.dp, top = 14.dp, bottom = 8.dp))
}

@Composable
fun InfoNote(text: String, modifier: Modifier = Modifier) {
    val c = Remo.colors
    val shape = RoundedCornerShape(14.dp)
    Row(
        modifier.fillMaxWidth().padding(top = 14.dp).clip(shape).background(c.surface).keyEdge(shape).padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(RemoIcons.Info, null, Modifier.size(18.dp), tint = c.muted)
        Text(text, style = Remo.type.body.copy(fontSize = 13.5.sp), color = c.muted)
    }
}
