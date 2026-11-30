package app.remo.tv.ui.screens

import app.remo.tv.util.tr

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.remo.tv.PinState
import app.remo.tv.RemoViewModel
import app.remo.tv.data.Protocol
import app.remo.tv.net.Link
import app.remo.tv.net.LinkState
import app.remo.tv.ui.components.ActionKey
import app.remo.tv.ui.components.Caption
import app.remo.tv.ui.components.DotKind
import app.remo.tv.ui.components.Group
import app.remo.tv.ui.components.GroupDivider
import app.remo.tv.ui.components.GroupRow
import app.remo.tv.ui.components.IconButton44
import app.remo.tv.ui.components.IconTile
import app.remo.tv.ui.components.PrimaryButton
import app.remo.tv.ui.components.RemoKey
import app.remo.tv.ui.components.ScreenSub
import app.remo.tv.ui.components.ScreenTitle
import app.remo.tv.ui.components.SecondaryButton
import app.remo.tv.ui.components.StatusDot
import app.remo.tv.ui.components.TopBar
import app.remo.tv.ui.components.TvCard
import app.remo.tv.ui.components.keyEdge
import app.remo.tv.ui.theme.Remo
import app.remo.tv.ui.theme.RemoIcons
import app.remo.tv.util.Haptic
import app.remo.tv.ui.components.LocalActions
import kotlinx.coroutines.delay

@Composable
fun ScanScreen(vm: RemoViewModel, onBack: (() -> Unit)?) {
    val c = Remo.colors
    var askIp by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp).padding(top = 4.dp, bottom = 14.dp)) {
        TopBar(tr("Подключение"), onBack, action = { IconButton44(RemoIcons.Refresh, tr("Искать снова")) { vm.scan() } })
        ScreenTitle(tr("Выберите телевизор"))
        Row(Modifier.fillMaxWidth().padding(bottom = 14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            StatusDot(if (vm.scanning) DotKind.WARN else DotKind.OK)
            Text(
                if (vm.scanning) tr("Ищем в сети Wi‑Fi · найдено {0}", vm.found.size) else tr("Сеть Wi‑Fi · найдено {0}", vm.found.size),
                style = Remo.type.body, color = c.muted,
            )
        }
        Radar(vm.found.size, vm.scanning)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            vm.found.forEachIndexed { i, d ->
                androidx.compose.runtime.key(d.id) {
                    val anim = remember { Animatable(0f) }
                    LaunchedEffect(Unit) { delay(60L * (i % 6)); anim.animateTo(1f, tween(400)) }
                    TvCard(
                        d.name, d.subtitle, d.protocol, vm.isRecent(d),
                        Modifier.graphicsLayer { alpha = anim.value; translationY = (1f - anim.value) * 10.dp.toPx() },
                    ) { vm.pick(d) }
                }
            }
        }
        Caption(tr("Другие способы"))
        Group {
            GroupRow(tr("Ввести IP-адрес"), tr("Если ТВ в другой подсети"), leading = { IconTile(RemoIcons.Edit, 36.dp, 18.dp, radius = 12.dp) }, trailing = {
                Icon(RemoIcons.ChevronRight, null, Modifier.size(18.dp), tint = c.muted)
            }) { askIp = true }
            GroupDivider()
            GroupRow(
                tr("ИК-пульт этого телефона"),
                if (vm.irAvailable) tr("ИК-передатчик найден") else tr("В этом телефоне нет ИК-передатчика"),
                leading = { IconTile(RemoIcons.Ir, 36.dp, 18.dp, tint = c.irLed, radius = 12.dp) },
                trailing = { Icon(RemoIcons.ChevronRight, null, Modifier.size(18.dp), tint = c.muted) },
            ) { vm.useIr() }
        }
    }
    if (askIp) IpDialog(onDismiss = { askIp = false }) { askIp = false; vm.addManualIp(it) }
}

@Composable
fun IpDialog(onDismiss: () -> Unit, onOk: (String) -> Unit) {
    var ip by remember { mutableStateOf("192.168.") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr("IP-адрес телевизора"), style = Remo.type.title) },
        text = {
            Column {
                Text(tr("Найдите его на ТВ: Настройки → Общие → Сеть → Состояние сети."), style = Remo.type.small, color = Remo.colors.muted)
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(ip, { ip = it }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
            }
        },
        confirmButton = { TextButton({ onOk(ip) }) { Text(tr("Подключить")) } },
        dismissButton = { TextButton(onDismiss) { Text(tr("Отмена")) } },
        containerColor = Remo.colors.surface,
    )
}

/** Radar waves (2.4 s cycle, three rings 0.8 s apart) with a blip per found TV. */
@Composable
private fun Radar(found: Int, active: Boolean) {
    val c = Remo.colors
    val t = rememberInfiniteTransition(label = "radar")
    val p by t.animateFloat(0f, 1f, infiniteRepeatable(tween(2400, easing = LinearEasing), RepeatMode.Restart), label = "p")
    Box(Modifier.fillMaxWidth().height(150.dp).padding(bottom = 6.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2, size.height / 2)
            if (active) for (i in 0 until 3) {
                val q = (p + i / 3f) % 1f
                val r = 30.dp.toPx() * (0.5f + q * 3.7f)
                drawCircle(c.accent.copy(alpha = 0.8f * (1f - q)), r, center, style = Stroke(1.5.dp.toPx()))
            }
            val blips = listOf(Offset(0.22f, 0.26f), Offset(0.80f, 0.56f), Offset(0.34f, 0.92f), Offset(0.68f, 0.18f))
            blips.take(found.coerceAtMost(4)).forEach { b ->
                val pos = Offset(size.width * b.x, size.height * b.y)
                drawCircle(c.bg, 7.5.dp.toPx(), pos)
                drawCircle(c.ok, 4.5.dp.toPx(), pos)
            }
        }
        Box(Modifier.size(56.dp).clip(CircleShape).background(c.accent), contentAlignment = Alignment.Center) {
            Icon(RemoIcons.Wifi, null, Modifier.size(26.dp), tint = Color.White)
        }
    }
}

@Composable
fun PairScreen(vm: RemoViewModel, link: Link, onBack: () -> Unit, onUseIr: () -> Unit) {
    val name = link.device?.name ?: tr("Телевизор")
    if (link.state == LinkState.NEEDS_PIN || (link.device?.protocol == Protocol.ENCRYPTED && vm.pinState != PinState.ENTER)) {
        PinPair(vm, name, link.device?.model.orEmpty(), onBack, onUseIr)
    } else {
        ConfirmPair(vm, name, link, onBack)
    }
}

@Composable
private fun ConfirmPair(vm: RemoViewModel, name: String, link: Link, onBack: () -> Unit) {
    val c = Remo.colors
    var left by remember { mutableIntStateOf(30) }
    LaunchedEffect(vm.approvalStartedAt) {
        while (true) {
            left = (30 - ((System.currentTimeMillis() - vm.approvalStartedAt) / 1000).toInt()).coerceAtLeast(0)
            if (left == 0) break
            delay(250)
        }
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp).padding(top = 4.dp, bottom = 14.dp)) {
        TopBar(name, onBack)
        Box(Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 6.dp), contentAlignment = Alignment.Center) {
            TvPromptArt(Modifier.widthIn(max = 290.dp).fillMaxWidth())
        }
        ScreenTitle(tr("Подтвердите на телевизоре"))
        ScreenSub(
            when (link.state) {
                LinkState.CONNECTING -> tr("Подключаемся к телевизору…")
                LinkState.RECONNECTING -> tr("Телевизор не ответил, пробуем снова (попытка {0} из 5).", link.attempt)
                else -> tr("Возьмите обычный пульт и выберите «Разрешить». Телефон запомнится, больше спрашивать не будем.")
            },
        )
        Row(Modifier.padding(bottom = 14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Canvas(Modifier.size(34.dp)) {
                val st = Stroke(4.dp.toPx(), cap = StrokeCap.Round)
                val inset = 3.dp.toPx()
                val sz = Size(size.width - inset * 2, size.height - inset * 2)
                drawArc(c.pressed, 0f, 360f, false, Offset(inset, inset), sz, style = Stroke(4.dp.toPx()))
                drawArc(c.accent, -90f, 360f * left / 30f, false, Offset(inset, inset), sz, style = st)
            }
            Text(
                if (left > 0) tr("Ждём ответа ещё {0} с", left) else tr("Время вышло, отправьте запрос снова"),
                style = Remo.type.body.copy(fontSize = 14.sp), color = c.muted,
            )
        }
        Spacer(Modifier.height(16.dp))
        PrimaryButton(tr("Я нажал «Разрешить»"), icon = RemoIcons.Check) {
            if (link.state == LinkState.CONNECTED) vm.reset(app.remo.tv.Screen.REMOTE) else vm.resendPairing()
        }
        Spacer(Modifier.height(10.dp))
        SecondaryButton(tr("Отправить запрос снова")) { vm.resendPairing() }
    }
}

@Composable
private fun PinPair(vm: RemoViewModel, name: String, model: String, onBack: () -> Unit, onUseIr: () -> Unit) {
    val c = Remo.colors
    val clipboard = LocalClipboardManager.current
    val actions = LocalActions.current
    LaunchedEffect(vm.pinState) {
        if (vm.pinState == PinState.OK) actions.haptic(Haptic.PAIRED)
        if (vm.pinState == PinState.FAILED) actions.haptic(Haptic.ERROR)
    }
    Column(Modifier.fillMaxSize().padding(horizontal = 18.dp).padding(top = 4.dp, bottom = 14.dp)) {
        TopBar(name, onBack)
        ScreenTitle(tr("Введите PIN с экрана ТВ"))
        ScreenSub(tr("Телевизор {0} показывает 4 цифры. Связь с моделями 2014–2015 годов шифруется.", model).replace("  ", " "))
        val ok = vm.pinState == PinState.OK
        Row(Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 18.dp), horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally)) {
            for (i in 0 until 4) {
                val cur = i == vm.pin.length && vm.pinState == PinState.ENTER
                val shape = RoundedCornerShape(18.dp)
                val ring = when {
                    ok -> c.ok
                    vm.pinState == PinState.FAILED -> c.error
                    cur -> c.accent
                    else -> null
                }
                Box(
                    Modifier.width(60.dp).height(70.dp).clip(shape).background(c.surface)
                        .then(if (ring != null) Modifier.border(2.dp, ring, shape) else Modifier.keyEdge(shape)),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(vm.pin.getOrNull(i)?.toString() ?: "", style = Remo.type.display.copy(fontSize = 30.sp), color = if (ok) c.ok else c.ink)
                }
            }
        }
        Text(
            when (vm.pinState) {
                PinState.ENTER -> tr("Введите 4 цифры, которые видите на ТВ")
                PinState.CHECKING -> tr("Проверяем PIN…")
                PinState.OK -> tr("Готово, подключаемся…")
                PinState.FAILED -> vm.pinMessage ?: tr("Не удалось")
            },
            style = Remo.type.body.copy(fontWeight = if (vm.pinState == PinState.OK) FontWeight.SemiBold else FontWeight.Normal),
            color = when (vm.pinState) { PinState.OK -> c.ok; PinState.FAILED -> c.error; else -> c.muted },
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
        )
        if (vm.pinState == PinState.FAILED) {
            SecondaryButton(tr("Использовать ИК-пульт"), icon = RemoIcons.Ir, onClick = onUseIr)
        }
        Spacer(Modifier.weight(1f))
        val rows = listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9"), listOf("clip", "0", "del"))
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            rows.forEach { r ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    r.forEach { k ->
                        when (k) {
                            "clip" -> ActionKey(tr("Вставить"), RemoIcons.Clipboard, Modifier.weight(1f), minHeight = 58.dp) {
                                vm.pastePin(clipboard.getText()?.text)
                            }
                            "del" -> ActionKey(tr("Стереть"), RemoIcons.Backspace, Modifier.weight(1f), minHeight = 58.dp) { vm.pinDigit("del") }
                            else -> RemoKey(k, Modifier.weight(1f), minHeight = 58.dp, onPress = { actions.haptic(Haptic.TAP); vm.pinDigit(k) }) {
                                Text(k, style = Remo.type.glyph, color = c.ink)
                            }
                        }
                    }
                }
            }
        }
    }
}

/** TV with its "Allow access" dialog, the Allow button pulsing. */
@Composable
private fun TvPromptArt(modifier: Modifier) {
    val c = Remo.colors
    val t = rememberInfiniteTransition(label = "prompt")
    val p by t.animateFloat(0f, 1f, infiniteRepeatable(tween(2400, easing = LinearEasing), RepeatMode.Restart), label = "p")
    Box(modifier.aspectRatio(300f / 186f)) {
        Canvas(Modifier.fillMaxSize()) {
            val k = size.width / 300f
            fun o(x: Float, y: Float) = Offset(x * k, y * k)
            fun sz(w: Float, h: Float) = Size(w * k, h * k)
            fun cr(r: Float) = CornerRadius(r * k, r * k)
            drawRoundRect(c.pressed, o(6f, 6f), sz(288f, 164f), cr(12f))
            drawRoundRect(Color(0xFF0A0C14), o(14f, 14f), sz(272f, 148f), cr(6f))
            drawRoundRect(Color(0xFFF4F5F8), o(58f, 40f), sz(184f, 96f), cr(12f))
            drawRoundRect(Color(0xFF2F5BFF), o(72f, 98f), sz(74f, 26f), cr(13f))
            drawRoundRect(Color(0xFFE3E6EE), o(154f, 98f), sz(74f, 26f), cr(13f))
            val a = if (p < 0.3f) p / 0.3f else 1f - (p - 0.3f) / 0.7f
            drawRoundRect(c.accent.copy(alpha = a), o(68f, 94f), sz(82f, 34f), cr(17f), style = Stroke(2.5f * k))
            drawLine(c.pressed, o(128f, 178f), o(172f, 178f), 6f * k, cap = StrokeCap.Round)
        }
        // Text drawn with Compose so it uses Onest and scales with the art.
        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
            Spacer(Modifier.fillMaxHeight(0.27f))
            Text(tr("Разрешить доступ"), style = Remo.type.caption.copy(fontSize = 12.sp, lineHeight = 14.sp), color = Color(0xFF0D1018))
            Text(tr("устройству «Remo»?"), style = Remo.type.small.copy(fontSize = 11.sp, lineHeight = 13.sp), color = Color(0xFF5C6375))
        }
        Row(Modifier.fillMaxSize().padding(top = 0.dp), verticalAlignment = Alignment.Top) {
            Spacer(Modifier.fillMaxWidth(0.24f))
            Column(Modifier.fillMaxWidth(0.33f)) {
                Spacer(Modifier.fillMaxHeight(0.555f))
                Text(tr("Разрешить"), style = Remo.type.caption.copy(fontSize = 11.sp, lineHeight = 13.sp), color = Color.White, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
            }
        }
    }
}

