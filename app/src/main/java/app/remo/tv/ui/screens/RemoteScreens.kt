package app.remo.tv.ui.screens

import app.remo.tv.util.tr

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.rememberUpdatedState
import app.remo.tv.ui.components.neonGlow
import app.remo.tv.ui.components.PulseRings
import app.remo.tv.ui.components.TipCard
import app.remo.tv.ui.components.softShadow
import app.remo.tv.ui.components.staggerIn
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.remo.tv.RemoViewModel
import app.remo.tv.TouchMode
import app.remo.tv.ui.components.Segmented
import app.remo.tv.data.Protocol
import app.remo.tv.data.Settings
import app.remo.tv.net.Keys
import app.remo.tv.net.Link
import app.remo.tv.net.LinkState
import app.remo.tv.ui.components.ActionKey
import app.remo.tv.ui.components.Banner
import app.remo.tv.ui.components.CommandKey
import app.remo.tv.ui.components.DPad
import app.remo.tv.ui.components.DeviceHeader
import app.remo.tv.ui.components.DotKind
import app.remo.tv.ui.components.LocalActions
import app.remo.tv.ui.components.LocalWifiOn
import app.remo.tv.ui.components.PrimaryButton
import app.remo.tv.ui.components.Rockers
import app.remo.tv.ui.components.ScreenSub
import app.remo.tv.ui.components.ScreenTitle
import app.remo.tv.ui.components.TextLink
import app.remo.tv.ui.components.keyEdge
import app.remo.tv.ui.theme.Remo
import app.remo.tv.ui.theme.RemoIcons
import app.remo.tv.util.Haptic
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt

/** Header text for the current link. */
fun headerStatus(link: Link, irCodeSet: String, wifiOn: Boolean = true): Triple<String, DotKind, String> {
    val d = link.device
    if (d == null) return Triple(tr("Выберите ТВ"), DotKind.MUTED, tr("Не подключено"))
    if (d.protocol == Protocol.IR) return Triple(tr("ИК-пульт"), DotKind.MUTED, tr("ИК · {0}", irCodeSet))
    if (!wifiOn) return Triple(d.name, DotKind.WARN, tr("Нет Wi‑Fi на телефоне"))
    val badge = " · " + d.protocol.label
    return when (link.state) {
        LinkState.CONNECTED -> Triple(d.name, DotKind.OK, tr("Подключено") + badge)
        LinkState.CONNECTING, LinkState.RECONNECTING -> Triple(d.name, DotKind.WARN, tr("Переподключение…"))
        LinkState.AWAITING_APPROVAL -> Triple(d.name, DotKind.WARN, tr("Ждём разрешения на ТВ"))
        LinkState.TV_OFF -> Triple(d.name, DotKind.MUTED, tr("ТВ выключен"))
        LinkState.DENIED -> Triple(d.name, DotKind.ERROR, tr("Доступ запрещён"))
        LinkState.NEEDS_PIN -> Triple(d.name, DotKind.WARN, tr("Нужен PIN"))
        LinkState.IDLE -> Triple(d.name, DotKind.MUTED, tr("Не подключено"))
    }
}

@Composable
fun Header(link: Link, settings: Settings, onDevice: () -> Unit, onSettings: () -> Unit) {
    val wifi = LocalWifiOn.current
    val (name, dot, status) = headerStatus(link, settings.irCodeSet.title.substringBefore(" ·"), wifi)
    DeviceHeader(name, status, dot, link.isIr, onDevice, onSettings, powerPulse = wifi && link.state == LinkState.TV_OFF)
}

@Composable
private fun Row4(modifier: Modifier = Modifier, content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), content = content)
}

/** Main remote: everything frequent under the thumb, no scrolling. */
@Composable
fun RemoteScreen(
    vm: RemoViewModel, link: Link, settings: Settings, onDevice: () -> Unit, onSettings: () -> Unit,
    onUseIr: () -> Unit, onKeyboard: () -> Unit,
) {
    Box(Modifier.fillMaxSize()) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp).padding(top = 4.dp, bottom = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Header(link, settings, onDevice, onSettings)
            if (LocalWifiOn.current && (link.state == LinkState.RECONNECTING || link.state == LinkState.CONNECTING)) {
                Banner(
                    if (link.state == LinkState.CONNECTING) tr("Подключаемся к телевизору…") else tr("Связь потеряна, пробуем снова"),
                    tr("Сейчас"),
                ) { vm.retryNow() }
            }
            TipCard(
                Tips.remote.filter { it.id != "remote.volkeys" || settings.volumeKeys },
                settings.tipsEnabled && link.state == LinkState.CONNECTED, settings.dismissedTips, vm::dismissTip,
            )
            Row4(Modifier.staggerIn(0)) {
                CommandKey(Keys.SOURCE, RemoIcons.Source, Modifier.weight(1f), caption = tr("Источник"))
                CommandKey(Keys.MUTE, RemoIcons.Mute, Modifier.weight(1f), caption = tr("Без звука"), tint = if (vm.muted) Remo.colors.error else Remo.colors.ink)
                ActionKey(tr("Ввод текста"), RemoIcons.Keyboard, Modifier.weight(1f), caption = tr("Текст"), onClick = onKeyboard)
                CommandKey(Keys.MENU, RemoIcons.Gear, Modifier.weight(1f), caption = tr("Меню"))
            }
            Spacer(Modifier.height(2.dp))
            DPad(Modifier.align(Alignment.CenterHorizontally).staggerIn(1))
            Spacer(Modifier.height(2.dp))
            Row4(Modifier.staggerIn(2)) {
                CommandKey(Keys.RETURN, RemoIcons.Back, Modifier.weight(1f), caption = tr("Назад"))
                CommandKey(Keys.HOME, RemoIcons.Home, Modifier.weight(1f), caption = tr("Домой"))
                CommandKey(Keys.PLAY, RemoIcons.PlayPause, Modifier.weight(1f), caption = tr("Пауза"))
                CommandKey(Keys.TOOLS, RemoIcons.Dots, Modifier.weight(1f), caption = tr("Ещё"))
            }
            Rockers(settings.leftHanded, Modifier.staggerIn(3))
            Spacer(Modifier.height(4.dp))
            val mirror by app.remo.tv.cast.CastHub.mirror.collectAsState()
            MirrorCta(mirror.phase == app.remo.tv.cast.MirrorPhase.LIVE, Modifier.staggerIn(4)) { vm.go(app.remo.tv.Screen.CAST) }
            DiscoverCta(Modifier.staggerIn(5)) { vm.go(app.remo.tv.Screen.DISCOVER) }
        }
        if (!LocalWifiOn.current) NoWifiOverlay(onUseIr)
        else if (link.state == LinkState.TV_OFF) TvOffOverlay(link, settings, onDevice)
    }
}

/** The phone itself is offline: say so plainly and offer the way out. */
@Composable
private fun NoWifiOverlay(onUseIr: () -> Unit) {
    val c = Remo.colors
    val context = androidx.compose.ui.platform.LocalContext.current
    Column(
        Modifier.fillMaxSize().padding(top = 64.dp).background(c.bg.copy(alpha = 0.94f)).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(Modifier.size(150.dp), contentAlignment = Alignment.Center) {
            PulseRings(c.warn, Modifier.fillMaxSize(), rings = 2, periodMs = 2600)
            Box(Modifier.size(96.dp).clip(CircleShape).background(lerp(c.surface, c.warn, 0.16f)), contentAlignment = Alignment.Center) {
                Icon(RemoIcons.WifiOff, null, Modifier.size(40.dp), tint = c.warn)
            }
        }
        Spacer(Modifier.height(16.dp))
        ScreenTitle(tr("Wi‑Fi на телефоне выключен"), align = TextAlign.Center)
        ScreenSub(tr("Телефон и телевизор должны быть в одной сети Wi‑Fi. Как только Wi‑Fi включится, пульт подключится сам."), align = TextAlign.Center)
        PrimaryButton(tr("Включить Wi‑Fi"), Modifier.widthIn(max = 260.dp), icon = RemoIcons.Wifi) {
            val i = if (android.os.Build.VERSION.SDK_INT >= 29) android.content.Intent(android.provider.Settings.Panel.ACTION_WIFI)
            else android.content.Intent(android.provider.Settings.ACTION_WIFI_SETTINGS)
            runCatching { context.startActivity(i) }
        }
        Spacer(Modifier.height(10.dp))
        TextLink(tr("Использовать ИК-пульт"), onClick = onUseIr)
    }
}

@Composable
private fun TvOffOverlay(link: Link, settings: Settings, onDevice: () -> Unit) {
    val c = Remo.colors
    val actions = LocalActions.current
    val canWake = link.device?.mac != null && settings.wakeOnLan
    Column(
        Modifier.fillMaxSize().padding(top = 64.dp).background(c.bg.copy(alpha = 0.94f)).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(Modifier.size(150.dp), contentAlignment = Alignment.Center) {
            PulseRings(c.error, Modifier.fillMaxSize(), rings = 3, periodMs = 2400)
            Box(
                Modifier.size(96.dp).clip(CircleShape).background(lerp(c.surface, c.error, 0.15f))
                    .semantics { contentDescription = tr("Включить") },
                contentAlignment = Alignment.Center,
            ) { Icon(RemoIcons.Power, null, Modifier.size(40.dp), tint = c.error) }
        }
        Spacer(Modifier.height(16.dp))
        ScreenTitle(tr("Телевизор выключен"), align = TextAlign.Center)
        ScreenSub(
            if (canWake) tr("Включим его по сети через Wake-on-LAN. Обычно это занимает 3–5 секунд.")
            else tr("Включите телевизор обычным пультом, пульт подключится сам. Для включения по сети нужен Tizen и «Включение с мобильного» на ТВ."),
            align = TextAlign.Center,
        )
        PrimaryButton(if (canWake) tr("Включить ТВ") else tr("Подключиться снова"), Modifier.widthIn(max = 260.dp), icon = RemoIcons.Bolt) {
            actions.key(Keys.POWER, Haptic.POWER)
        }
        Spacer(Modifier.height(10.dp))
        TextLink(tr("Выбрать другой ТВ"), onClick = onDevice)
    }
}

private data class Trail(val pos: Offset, val born: Long)

/**
 * Touchpad. Arrows mode: dragging sends an arrow for every 56 dp, tap = OK, long press = Tools.
 * Cursor mode (Tizen): the finger moves the TV's pointer, tap = click.
 */
@Composable
fun TouchScreen(vm: RemoViewModel, link: Link, settings: Settings, onDevice: () -> Unit, onSettings: () -> Unit) {
    val c = Remo.colors
    val actions = LocalActions.current
    val trail = remember { mutableStateListOf<Trail>() }
    var now by remember { mutableLongStateOf(0L) }
    var flashIcon by remember { mutableStateOf<ImageVector?>(null) }
    val flash = remember { Animatable(1f) }
    val scope = rememberCoroutineScope()
    val cursorAvailable = vm.cursorAvailable
    val cursor = cursorAvailable && vm.touchMode == TouchMode.CURSOR
    val speed by rememberUpdatedState(settings.cursorSpeed)
    /** Pointer gain: sensitivity × acceleration that grows with finger speed (px per event). */
    fun gain(d: Float): Float = speed * (1f + ((d - 3f) / 18f).coerceIn(0f, 1.6f))

    LaunchedEffect(Unit) {
        while (true) {
            if (trail.isEmpty()) { kotlinx.coroutines.delay(100); continue }
            withFrameMillis { now = System.currentTimeMillis() }
            trail.removeAll { now - it.born > 500 }
        }
    }

    fun showFlash(icon: ImageVector) {
        flashIcon = icon
        scope.launch { flash.snapTo(0f); flash.animateTo(1f, tween(500)) }
    }

    fun arrowIcon(k: String) = when (k) {
        Keys.RIGHT -> RemoIcons.Right; Keys.LEFT -> RemoIcons.Left; Keys.DOWN -> RemoIcons.Down; else -> RemoIcons.Up
    }

    Column(Modifier.fillMaxSize().padding(horizontal = 18.dp).padding(top = 4.dp, bottom = 14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Header(link, settings, onDevice, onSettings)
        if (cursorAvailable) {
            Segmented(listOf(TouchMode.ARROWS to tr("Стрелки"), TouchMode.CURSOR to tr("Курсор")), vm.touchMode, inset = false) { vm.touchMode = it }
        }
        AnimatedVisibility(
            visible = cursor,
            enter = expandVertically(spring(dampingRatio = 0.85f, stiffness = 420f)) + fadeIn(),
            exit = shrinkVertically(tween(200)) + fadeOut(tween(150)),
        ) {
            SensitivitySlider(settings.cursorSpeed, vm::setCursorSpeed)
        }
        TipCard(
            if (cursor) Tips.touchCursor else Tips.touchArrows.filter { it.id != "touch.cursor" || cursorAvailable },
            settings.tipsEnabled, settings.dismissedTips, vm::dismissTip,
        )
        val shape = RoundedCornerShape(28.dp)
        val padGlow by androidx.compose.animation.core.animateFloatAsState(if (trail.isNotEmpty()) 1f else 0f, tween(if (trail.isNotEmpty()) 120 else 600), label = "pad")
        Box(
            Modifier.weight(1f).fillMaxWidth().heightIn(min = 260.dp)
                .then(if (c.dark) Modifier.neonGlow(c.neonA, 20.dp, 28.dp, 0.12f + 0.4f * padGlow) else Modifier)
                .clip(shape).background(c.surface).keyEdge(shape)
                .then(
                    if (c.dark) Modifier.border(
                        1.5.dp,
                        androidx.compose.ui.graphics.Brush.linearGradient(listOf(c.neonA.copy(alpha = 0.25f + 0.6f * padGlow), c.neonB.copy(alpha = 0.15f + 0.5f * padGlow), c.neonC.copy(alpha = 0.25f + 0.6f * padGlow))),
                        shape,
                    ) else Modifier,
                )
                .semantics {
                    contentDescription = if (cursor) tr("Тачпад, режим курсора. Ведите пальцем, касание — щелчок")
                    else tr("Тачпад. Свайп — стрелки, касание — OK, удержание — меню «Ещё»")
                }
                .pointerInput(cursor) {
                    val step = 56.dp.toPx()
                    val tapSlop = 12.dp.toPx()
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        down.consume()
                        val start = down.position
                        val t0 = System.currentTimeMillis()
                        trail.add(Trail(start, t0))
                        var last = start
                        var anchor = start
                        var arrows = 0
                        var lastDot = 0L
                        var longFired = false
                        var maxMove = 0f
                        var pendX = 0f
                        var pendY = 0f
                        var lastMove = 0L
                        while (true) {
                            val ev = awaitPointerEvent()
                            val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                            val nowMs = System.currentTimeMillis()
                            val delta = ch.positionChange()
                            last = ch.position
                            if (delta != Offset.Zero) ch.consume()
                            if (nowMs - lastDot > 24) { trail.add(Trail(last, nowMs)); lastDot = nowMs }
                            maxMove = maxOf(maxMove, hypot(last.x - start.x, last.y - start.y))
                            if (!longFired && arrows == 0 && maxMove < 10.dp.toPx() && nowMs - t0 > 600) {
                                longFired = true
                                actions.key(Keys.TOOLS)
                                showFlash(RemoIcons.Dots)
                            }
                            if (cursor) {
                                val g = gain(hypot(delta.x, delta.y))
                                pendX += delta.x * g; pendY += delta.y * g
                                if (nowMs - lastMove >= 25 && (abs(pendX) >= 1f || abs(pendY) >= 1f)) {
                                    vm.moveCursor(pendX.roundToInt(), pendY.roundToInt())
                                    pendX = 0f; pendY = 0f; lastMove = nowMs
                                }
                            } else if (!longFired) {
                                val ax = last.x - anchor.x
                                val ay = last.y - anchor.y
                                if (maxOf(abs(ax), abs(ay)) >= step) {
                                    val k = if (abs(ax) > abs(ay)) (if (ax > 0) Keys.RIGHT else Keys.LEFT) else (if (ay > 0) Keys.DOWN else Keys.UP)
                                    actions.key(k, Haptic.SWIPE)
                                    showFlash(arrowIcon(k))
                                    arrows++
                                    anchor = last
                                }
                            }
                            if (!ch.pressed) break
                        }
                        if (longFired) return@awaitEachGesture
                        if (cursor) {
                            if (abs(pendX) >= 1f || abs(pendY) >= 1f) vm.moveCursor(pendX.roundToInt(), pendY.roundToInt())
                            if (maxMove < tapSlop) {
                                if (vm.leftClick()) actions.haptic(Haptic.OK) else actions.haptic(Haptic.ERROR)
                                showFlash(RemoIcons.Check)
                            }
                            return@awaitEachGesture
                        }
                        if (arrows > 0) return@awaitEachGesture
                        val dx = last.x - start.x
                        val dy = last.y - start.y
                        if (maxMove < tapSlop) {
                            actions.key(Keys.ENTER, Haptic.OK)
                            showFlash(RemoIcons.Check)
                        } else if (hypot(dx, dy) >= 20.dp.toPx()) {
                            // short flick, shorter than one step
                            val k = if (abs(dx) > abs(dy)) (if (dx > 0) Keys.RIGHT else Keys.LEFT) else (if (dy > 0) Keys.DOWN else Keys.UP)
                            actions.key(k, Haptic.SWIPE)
                            showFlash(arrowIcon(k))
                        }
                    }
                },
        ) {
            Canvas(Modifier.fillMaxSize()) {
                val stepDots = 22.dp.toPx()
                var y = stepDots / 2
                while (y < size.height) {
                    var x = stepDots / 2
                    while (x < size.width) { drawCircle(c.line, 1.3.dp.toPx(), Offset(x, y)); x += stepDots }
                    y += stepDots
                }
                trail.forEach { t ->
                    val age = ((now - t.born) / 500f).coerceIn(0f, 1f)
                    if (c.dark) {
                        drawCircle(c.neonC.copy(alpha = 0.16f * (1f - age)), 26.dp.toPx() * (1f - 0.4f * age), t.pos)
                        drawCircle(c.neonB.copy(alpha = 0.22f * (1f - age)), 15.dp.toPx() * (1f - 0.5f * age), t.pos)
                    }
                    drawCircle(lerp(c.accent, c.neonC, age).copy(alpha = 1f - age), 9.dp.toPx() * (1f - 0.7f * age), t.pos)
                }
            }
            val icon = flashIcon
            if (icon != null && flash.value < 1f) {
                Box(
                    Modifier.align(Alignment.Center).size(88.dp)
                        .graphicsLayer {
                            alpha = 1f - flash.value
                            val s = 0.8f + 0.45f * flash.value
                            scaleX = s; scaleY = s
                        }
                        .clip(CircleShape).background(c.accentContainer),
                    contentAlignment = Alignment.Center,
                ) { Icon(icon, null, Modifier.size(40.dp), tint = c.accent) }
            }
            Text(
                if (cursor) tr("Ведите пальцем — курсор на ТВ\nкасание — щелчок")
                else tr("Ведите пальцем — стрелки · тап — OK\nудержание — меню «Ещё»"),
                style = Remo.type.body.copy(fontSize = 14.sp), color = c.muted, textAlign = TextAlign.Center,
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 18.dp),
            )
        }
        Row4 {
            CommandKey(Keys.RETURN, RemoIcons.Back, Modifier.weight(1f), caption = tr("Назад"))
            CommandKey(Keys.HOME, RemoIcons.Home, Modifier.weight(1f), caption = tr("Домой"))
            CommandKey(Keys.VOLDOWN, RemoIcons.Minus, Modifier.weight(1f), caption = tr("Громк."), label = tr("Громкость минус"))
            CommandKey(Keys.VOLUP, RemoIcons.Plus, Modifier.weight(1f), caption = tr("Громк."), label = tr("Громкость плюс"))
        }
    }
}

/** Cursor sensitivity: 0.4×–3×, a tick of haptics on every 0.2 step, value shown live. */
@Composable
private fun SensitivitySlider(value: Float, onChange: (Float) -> Unit) {
    val c = Remo.colors
    val actions = LocalActions.current
    var local by remember { mutableFloatStateOf(value) }
    val shape = RoundedCornerShape(18.dp)
    Column(
        Modifier.fillMaxWidth().softShadow(shape).clip(shape).background(c.surface).keyEdge(shape)
            .padding(start = 14.dp, end = 14.dp, top = 10.dp, bottom = 4.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(tr("Чувствительность курсора"), style = Remo.type.bodyStrong.copy(fontSize = 14.sp), color = c.ink, modifier = Modifier.weight(1f))
            val label = "×" + String.format(java.util.Locale.US, "%.1f", local)
            AnimatedContent(label, transitionSpec = {
                (slideInVertically { it / 2 } + fadeIn(tween(150))) togetherWith (slideOutVertically { -it / 2 } + fadeOut(tween(120)))
            }, label = "speed") { t ->
                Text(t, style = Remo.type.bodyStrong.copy(fontSize = 14.sp), color = c.accent)
            }
        }
        Slider(
            value = local,
            onValueChange = { v ->
                if ((v * 5).roundToInt() != (local * 5).roundToInt()) actions.haptic(Haptic.REPEAT)
                local = v
                onChange(v)
            },
            valueRange = 0.4f..3f,
            colors = SliderDefaults.colors(
                thumbColor = c.accent,
                activeTrackColor = c.accent,
                inactiveTrackColor = c.pressed,
            ),
            modifier = Modifier.semantics { contentDescription = tr("Чувствительность курсора") },
        )
        Row(Modifier.fillMaxWidth().padding(bottom = 6.dp)) {
            Text(tr("Точнее"), style = Remo.type.label, color = c.muted, modifier = Modifier.weight(1f))
            Text(tr("Быстрее"), style = Remo.type.label, color = c.muted)
        }
    }
}

/** Numbers, colour keys and media transport. */
@Composable
fun NumScreen(vm: RemoViewModel, link: Link, settings: Settings, onDevice: () -> Unit, onSettings: () -> Unit) {
    val c = Remo.colors
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp).padding(top = 4.dp, bottom = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Header(link, settings, onDevice, onSettings)
        TipCard(Tips.numbers, settings.tipsEnabled, settings.dismissedTips, vm::dismissTip)
        NumberPad()
        Spacer(Modifier.height(4.dp))
        Row(Modifier.fillMaxWidth().staggerIn(4), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            listOf(
                Triple(Keys.RED, "A", Color(0xFFFF4D4D)), Triple(Keys.GREEN, "B", Color(0xFF2FC46B)),
                Triple(Keys.YELLOW, "C", Color(0xFFF5C400)), Triple(Keys.CYAN, "D", Color(0xFF3A8BFF)),
            ).forEach { (k, l, col) -> ColorKey(k, l, col, Modifier.weight(1f)) }
        }
        Spacer(Modifier.height(4.dp))
        Row(Modifier.fillMaxWidth().staggerIn(5), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val sh = RoundedCornerShape(16.dp)
            CommandKey(Keys.REWIND, RemoIcons.Rewind, Modifier.weight(1f), shape = sh, minHeight = 50.dp)
            CommandKey(Keys.PLAY, RemoIcons.PlayPause, Modifier.weight(1f), shape = sh, minHeight = 50.dp)
            CommandKey(Keys.FF, RemoIcons.FastForward, Modifier.weight(1f), shape = sh, minHeight = 50.dp)
            CommandKey(Keys.STOP, RemoIcons.Stop, Modifier.weight(1f), shape = sh, minHeight = 50.dp)
            CommandKey(Keys.REC, RemoIcons.Record, Modifier.weight(1f), shape = sh, minHeight = 50.dp, tint = c.error)
        }
    }
}

@Composable
fun ColumnScope.NumberPad() {
    val c = Remo.colors
    val rows = listOf(listOf(1, 2, 3), listOf(4, 5, 6), listOf(7, 8, 9))
    rows.forEachIndexed { i, r ->
        Row(Modifier.fillMaxWidth().staggerIn(i), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            r.forEach { n -> CommandKey(Keys.digit(n), text = n.toString(), modifier = Modifier.weight(1f), minHeight = 56.dp) }
        }
    }
    Row(Modifier.fillMaxWidth().staggerIn(3), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        CommandKey(Keys.PLUS100, modifier = Modifier.weight(1f), text = "−", minHeight = 56.dp, tint = c.muted, label = tr("Подканал"))
        CommandKey(Keys.digit(0), text = "0", modifier = Modifier.weight(1f), minHeight = 56.dp)
        CommandKey(Keys.PRECH, modifier = Modifier.weight(1f), caption = tr("Пред."), minHeight = 56.dp, label = tr("Предыдущий канал"))
    }
}

@Composable
private fun ColorKey(key: String, letter: String, color: Color, modifier: Modifier) {
    val c = Remo.colors
    val actions = LocalActions.current
    app.remo.tv.ui.components.RemoKey(
        label = tr("Цветная кнопка {0}", letter), modifier = modifier, minHeight = 46.dp, onPress = { actions.key(key) },
    ) {
        Box(Modifier.fillMaxWidth().heightIn(min = 46.dp)) {
            Box(Modifier.align(Alignment.TopCenter).padding(start = 14.dp, end = 14.dp, top = 9.dp).fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)).background(color))
            Text(letter, style = Remo.type.caption, color = c.ink, modifier = Modifier.align(Alignment.Center).padding(top = 8.dp))
        }
    }
}

/** IR mode: same layout language, no network-only features. */
@Composable
fun IrScreen(vm: RemoViewModel, link: Link, settings: Settings, flashSeq: Long, onDevice: () -> Unit, onSettings: () -> Unit, onNumbers: () -> Unit, onWifi: () -> Unit) {
    val c = Remo.colors
    val led = remember { Animatable(0f) }
    LaunchedEffect(flashSeq) {
        if (flashSeq > 0) { led.snapTo(1f); led.animateTo(0f, tween(140)) }
    }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp).padding(top = 4.dp, bottom = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Header(link, settings, onDevice, onSettings)
        val shape = RoundedCornerShape(14.dp)
        Row(
            Modifier.fillMaxWidth().height(40.dp).clip(shape).background(c.surface).keyEdge(shape),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center,
        ) {
            Canvas(Modifier.size(24.dp)) {
                if (led.value > 0f) drawCircle(c.irLed.copy(alpha = 0.25f * led.value), 12.dp.toPx())
                drawCircle(lerp(c.pressed, c.irLed, led.value), 5.dp.toPx())
            }
            Text(
                if (vm.irAvailable) tr("Направьте телефон на телевизор") else tr("В этом телефоне нет ИК-передатчика"),
                style = Remo.type.body.copy(fontSize = 13.5.sp), color = if (led.value > 0.1f) c.ink else c.muted,
            )
        }
        TipCard(Tips.ir, settings.tipsEnabled && vm.irAvailable, settings.dismissedTips, vm::dismissTip)
        Row4(Modifier.staggerIn(0)) {
            CommandKey(Keys.SOURCE, RemoIcons.Source, Modifier.weight(1f), caption = tr("Источник"))
            CommandKey(Keys.MUTE, RemoIcons.Mute, Modifier.weight(1f), caption = tr("Без звука"))
            CommandKey(Keys.MENU, RemoIcons.Gear, Modifier.weight(1f), caption = tr("Меню"))
            CommandKey(Keys.INFO, RemoIcons.Info, Modifier.weight(1f), caption = tr("Инфо"))
        }
        DPad(Modifier.align(Alignment.CenterHorizontally).staggerIn(1))
        Row4(Modifier.staggerIn(2)) {
            CommandKey(Keys.RETURN, RemoIcons.Back, Modifier.weight(1f), caption = tr("Назад"))
            CommandKey(Keys.HOME, RemoIcons.Home, Modifier.weight(1f), caption = tr("Домой"))
            CommandKey(Keys.PLAY, RemoIcons.PlayPause, Modifier.weight(1f), caption = tr("Пауза"))
            ActionKey(tr("Цифры"), RemoIcons.Numbers, Modifier.weight(1f), caption = tr("Цифры"), onClick = onNumbers)
        }
        Rockers(settings.leftHanded, Modifier.staggerIn(3))
        Spacer(Modifier.height(4.dp))
        val mirror by app.remo.tv.cast.CastHub.mirror.collectAsState()
        MirrorCta(mirror.phase == app.remo.tv.cast.MirrorPhase.LIVE, Modifier.staggerIn(4)) { vm.go(app.remo.tv.Screen.CAST) }
        DiscoverCta(Modifier.staggerIn(5)) { vm.go(app.remo.tv.Screen.DISCOVER) }
        TextLink(tr("Перейти на Wi‑Fi"), Modifier.align(Alignment.CenterHorizontally), onClick = onWifi)
    }
}

