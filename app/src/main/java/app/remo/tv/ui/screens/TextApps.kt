package app.remo.tv.ui.screens

import app.remo.tv.util.tr

import app.remo.tv.ui.components.TipCard

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.remo.tv.RemoViewModel
import app.remo.tv.data.Protocol
import app.remo.tv.data.Settings
import app.remo.tv.net.Keys
import app.remo.tv.net.Link
import app.remo.tv.net.TvApp
import app.remo.tv.ui.components.ActionKey
import app.remo.tv.ui.components.Caption
import app.remo.tv.ui.components.InfoNote
import app.remo.tv.ui.components.LocalActions
import app.remo.tv.ui.components.TopBar
import app.remo.tv.ui.components.keyEdge
import app.remo.tv.ui.theme.Remo
import app.remo.tv.ui.theme.RemoIcons
import app.remo.tv.util.Haptic

/** Type on the phone's keyboard instead of picking letters with arrows. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun KeyboardScreen(vm: RemoViewModel, link: Link, settings: Settings, onBack: () -> Unit) {
    val c = Remo.colors
    val clipboard = LocalClipboardManager.current
    val actions = LocalActions.current
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    val live = vm.liveText
    Column(Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp).padding(top = 4.dp, bottom = 14.dp)) {
        TopBar(tr("Ввод на ТВ"), onBack)
        TipCard(Tips.keyboard, settings.tipsEnabled, settings.dismissedTips, vm::dismissTip, Modifier.padding(bottom = 12.dp))
        val shape = RoundedCornerShape(14.dp)
        Row(
            Modifier.fillMaxWidth().padding(bottom = 12.dp).clip(shape).background(c.surface).keyEdge(shape).padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(RemoIcons.Tv, null, Modifier.size(18.dp), tint = c.muted)
            Text(
                when {
                    live && vm.imeContext != null -> tr("ТВ ждёт текст: набор сразу появляется на экране ТВ")
                    live -> tr("Выберите поле ввода на ТВ, и набор будет сразу появляться там")
                    else -> tr("Этот ТВ получит текст целиком после нажатия «Отправить»")
                },
                style = Remo.type.body.copy(fontSize = 13.5.sp), color = c.muted,
            )
        }
        val fshape = RoundedCornerShape(20.dp)
        BasicTextField(
            value = vm.text,
            onValueChange = { vm.changeText(it) },
            singleLine = true,
            textStyle = Remo.type.title.copy(fontSize = 22.sp, fontWeight = FontWeight.Medium, color = c.ink),
            cursorBrush = SolidColor(c.accent),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
            keyboardActions = KeyboardActions(onSend = { if (vm.sendText()) actions.haptic(Haptic.OK) }),
            modifier = Modifier.fillMaxWidth().focusRequester(focus),
            decorationBox = { inner ->
                Box(
                    Modifier.fillMaxWidth().heightIn(min = 64.dp).clip(fshape).background(c.surface).border(2.dp, c.accent, fshape)
                        .padding(horizontal = 18.dp, vertical = 16.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (vm.text.isEmpty()) Text(tr("Например, название фильма"), style = Remo.type.title.copy(fontSize = 22.sp, fontWeight = FontWeight.Medium), color = c.muted)
                    inner()
                }
            },
        )
        Row(Modifier.fillMaxWidth().padding(top = 10.dp, start = 4.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(RemoIcons.Info, null, Modifier.size(16.dp), tint = if (live) c.ok else c.warn)
            Text(
                if (live) tr("Синхронно с ТВ. «Отправить» подтверждает ввод и закрывает клавиатуру на ТВ.")
                else tr("Пока вы печатаете, на ТВ ничего не меняется. Текст применится после нажатия «Отправить»."),
                style = Remo.type.small, color = c.muted,
            )
        }
        if (settings.recentTexts.isNotEmpty()) {
            FlowRow(Modifier.fillMaxWidth().padding(vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                settings.recentTexts.forEach { t ->
                    Text(
                        t, style = Remo.type.body.copy(fontSize = 14.sp), color = c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.clip(CircleShape).background(c.key).keyEdge(CircleShape)
                            .combinedClickableCompat { actions.haptic(Haptic.TAP); vm.changeText(t) }
                            .heightIn(min = 38.dp).padding(horizontal = 14.dp, vertical = 9.dp),
                    )
                }
            }
        } else Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ActionKey(tr("Вставить"), RemoIcons.Clipboard, Modifier.weight(1f), caption = tr("Вставить")) {
                val t = clipboard.getText()?.text
                if (t.isNullOrEmpty()) vm.showToast(tr("Буфер обмена пуст")) else { vm.changeText(vm.text + t); vm.showToast(tr("Вставлено из буфера")) }
            }
            ActionKey(tr("Очистить"), RemoIcons.Close, Modifier.weight(1f), caption = tr("Очистить")) { vm.changeText("") }
            ActionKey(tr("Отправить"), RemoIcons.Send, Modifier.weight(1f), caption = tr("Отправить"), tint = c.accent) {
                if (vm.sendText()) actions.haptic(Haptic.OK)
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            app.remo.tv.ui.components.CommandKey(Keys.RETURN, RemoIcons.Back, Modifier.weight(1f), caption = tr("Назад"))
            app.remo.tv.ui.components.CommandKey(Keys.ENTER, RemoIcons.Enter, Modifier.weight(1f), caption = tr("Ввод на ТВ"), label = "OK", haptic = Haptic.OK)
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
private fun Modifier.combinedClickableCompat(onLongClick: (() -> Unit)? = null, onClick: () -> Unit): Modifier =
    this.then(Modifier.combinedClickable(onLongClick = onLongClick, onClick = onClick))

private val tileColors = listOf(
    0xFFFF3B30, 0xFFFF6A00, 0xFF6A3CFF, 0xFFC90914, 0xFFFF5A1F, 0xFF1DB954, 0xFF1399D6,
    0xFFE8004A, 0xFF3B6CFF, 0xFF8A56F0, 0xFFE64980, 0xFF0FA968,
).map { Color(it) }

private fun appColor(app: TvApp): Color {
    val n = app.name.lowercase()
    return when {
        "youtube" in n -> Color(0xFFFF3B30)
        "netflix" in n -> Color(0xFFC90914)
        "spotify" in n -> Color(0xFF1DB954)
        "prime" in n -> Color(0xFF1399D6)
        "кинопоиск" in n || "kinopoisk" in n -> Color(0xFFFF6A00)
        "okko" in n -> Color(0xFF6A3CFF)
        else -> tileColors[(app.name.hashCode() and 0x7fffffff) % tileColors.size]
    }
}

/** Apps from the TV (Tizen API) and input sources. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AppsScreen(vm: RemoViewModel, link: Link, settings: Settings, apps: List<TvApp>, onDevice: () -> Unit, onSettings: () -> Unit) {
    val c = Remo.colors
    var query by remember { mutableStateOf("") }
    val tizen = link.device?.protocol == Protocol.TIZEN
    val filtered = apps.filter { query.isBlank() || it.name.contains(query, ignoreCase = true) }
    val pinned = filtered.filter { it.id in settings.pinnedApps }
    val rest = filtered.filterNot { it.id in settings.pinnedApps }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp).padding(top = 4.dp, bottom = 14.dp)) {
        Header(link, settings, onDevice, onSettings)
        TipCard(Tips.apps, settings.tipsEnabled && tizen, settings.dismissedTips, vm::dismissTip, Modifier.padding(top = 6.dp))
        if (tizen) {
            val shape = RoundedCornerShape(16.dp)
            Row(
                Modifier.fillMaxWidth().padding(top = 6.dp).heightIn(min = 48.dp).clip(shape).background(c.surface).keyEdge(shape).padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(RemoIcons.Search, null, Modifier.size(20.dp), tint = c.muted)
                BasicTextField(
                    query, { query = it }, singleLine = true,
                    textStyle = Remo.type.body.copy(color = c.ink), cursorBrush = SolidColor(c.accent),
                    modifier = Modifier.weight(1f),
                    decorationBox = { inner -> Box { if (query.isEmpty()) Text(tr("Найти приложение"), style = Remo.type.body, color = c.muted); inner() } },
                )
            }
            if (pinned.isNotEmpty()) {
                Caption(tr("Закреплено"))
                AppGrid(pinned, vm)
            }
            Caption(if (pinned.isEmpty()) tr("Приложения") else tr("Все приложения"))
            if (apps.isEmpty()) {
                Text(
                    if (link.state == app.remo.tv.net.LinkState.CONNECTED) tr("Загружаем список с телевизора…") else tr("Подключитесь к телевизору, чтобы увидеть приложения"),
                    style = Remo.type.small, color = c.muted, modifier = Modifier.padding(horizontal = 4.dp),
                )
            } else AppGrid(rest, vm)
        }
        Caption(tr("Источник"))
        val sources = listOf(Triple(Keys.TV, tr("ТВ"), tr("антенна")), Triple(Keys.HDMI1, "HDMI 1", tr("вход 1")), Triple(Keys.HDMI2, "HDMI 2", tr("вход 2")))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            sources.forEach { (k, title, sub) ->
                val sel = vm.source == k
                val shape = RoundedCornerShape(20.dp)
                app.remo.tv.ui.components.RemoKey(
                    tr("Источник {0}", title), Modifier.weight(1f).then(if (sel) Modifier.border(2.dp, c.accent, shape) else Modifier),
                    shape = shape, minHeight = 56.dp, onPress = { vm.selectSource(k) },
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(title, style = Remo.type.body.copy(fontSize = 13.sp), color = c.ink)
                        Text(sub, style = Remo.type.label.copy(fontSize = 12.sp, fontWeight = FontWeight.Normal), color = c.muted)
                    }
                }
            }
        }
        if (!tizen) InfoNote(tr("На телевизорах до 2016 года здесь только источники: запуск приложений они не поддерживают."))
        else InfoNote(tr("Долгое нажатие на приложение закрепляет его в верхнем ряду."))
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
private fun AppGrid(apps: List<TvApp>, vm: RemoViewModel) {
    val c = Remo.colors
    val actions = LocalActions.current
    // 4 columns, as in the design
    apps.chunked(4).forEach { row ->
        Row(Modifier.fillMaxWidth().padding(bottom = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            row.forEach { a ->
                Column(
                    Modifier.weight(1f).clip(RoundedCornerShape(12.dp))
                        .combinedClickable(
                            onLongClick = { actions.haptic(Haptic.OK); vm.togglePin(a) },
                            onClick = { actions.haptic(Haptic.OK); vm.launchApp(a) },
                        ),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box(Modifier.size(62.dp).clip(RoundedCornerShape(20.dp)).background(appColor(a)), contentAlignment = Alignment.Center) {
                        Text(a.name.take(1).uppercase(), style = Remo.type.title.copy(fontSize = 20.sp, fontWeight = FontWeight.Bold), color = Color.White)
                    }
                    Text(a.name, style = Remo.type.label.copy(fontWeight = FontWeight.Normal), color = c.ink, maxLines = 2, textAlign = TextAlign.Center, overflow = TextOverflow.Ellipsis)
                }
            }
            repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
        }
    }
}
