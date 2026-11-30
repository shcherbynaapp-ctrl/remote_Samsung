package app.remo.tv.ui.screens

import app.remo.tv.util.tr

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.remo.tv.ErrorKind
import app.remo.tv.IR_DEVICE
import app.remo.tv.RemoViewModel
import app.remo.tv.data.HapticLevel
import app.remo.tv.data.IrCodeSet
import app.remo.tv.data.Settings
import app.remo.tv.data.ThemeMode
import app.remo.tv.data.TvDevice
import app.remo.tv.net.Link
import app.remo.tv.net.LinkState
import app.remo.tv.ui.components.Badge
import app.remo.tv.ui.components.Caption
import app.remo.tv.ui.components.Group
import app.remo.tv.ui.components.GroupDivider
import app.remo.tv.ui.components.GroupRow
import app.remo.tv.ui.components.IconTile
import app.remo.tv.ui.components.LocalActions
import app.remo.tv.ui.components.PrimaryButton
import app.remo.tv.ui.components.ScreenSub
import app.remo.tv.ui.components.ScreenTitle
import app.remo.tv.ui.components.SecondaryButton
import app.remo.tv.ui.components.SectionLabel
import app.remo.tv.ui.components.Segmented
import app.remo.tv.ui.components.SwitchRow
import app.remo.tv.ui.components.TopBar
import app.remo.tv.ui.components.keyEdge
import app.remo.tv.ui.theme.Remo
import app.remo.tv.ui.theme.RemoIcons
import app.remo.tv.util.Haptic

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SettingsScreen(
    vm: RemoViewModel,
    settings: Settings,
    devices: List<TvDevice>,
    link: Link,
    onBack: () -> Unit,
    onAddTv: () -> Unit,
    onNotificationToggle: (Boolean) -> Unit,
) {
    val c = Remo.colors
    val actions = LocalActions.current
    val set: ((Settings) -> Settings) -> Unit = { vm.updateSettings(it) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp).padding(top = 4.dp, bottom = 14.dp)) {
        TopBar(tr("Настройки"), onBack)
        DiscoverBanner(Modifier.padding(top = 4.dp, bottom = 4.dp)) { vm.go(app.remo.tv.Screen.DISCOVER) }

        Caption(tr("Внешний вид"))
        Group {
            val langName = app.remo.tv.util.I18n.languages.firstOrNull { it.code == app.remo.tv.util.I18n.code }?.native ?: ""
            GroupRow(tr("Язык"), subtitle = langName, leading = {
                IconTile(RemoIcons.Globe, 36.dp, 18.dp, bg = c.accentContainer, tint = c.accent, radius = 12.dp)
            }, trailing = { Icon(RemoIcons.ChevronRight, null, Modifier.size(18.dp), tint = c.muted) }, onClick = { vm.go(app.remo.tv.Screen.LANGUAGE) })
            GroupDivider()
            SectionLabel(tr("Тема"))
            Segmented(listOf(ThemeMode.DARK to tr("Тёмная"), ThemeMode.LIGHT to tr("Светлая"), ThemeMode.SYSTEM to tr("Системная")), settings.theme) { v -> set { it.copy(theme = v) } }
            GroupDivider()
            SwitchRow(tr("Крупные кнопки"), tr("Все кнопки на 15% больше"), settings.bigButtons) { set { it.copy(bigButtons = !it.bigButtons) } }
            GroupDivider()
            SwitchRow(tr("Режим для левши"), tr("Громкость справа, каналы слева"), settings.leftHanded) { set { it.copy(leftHanded = !it.leftHanded) } }
        }

        Caption(tr("Отклик"))
        Group {
            SectionLabel(tr("Вибрация"))
            Segmented(listOf(HapticLevel.OFF to tr("Выкл"), HapticLevel.LIGHT to tr("Лёгкая"), HapticLevel.STRONG to tr("Сильная")), settings.haptics) { v -> set { it.copy(haptics = v) } }
            GroupDivider()
            SwitchRow(tr("Звук нажатия"), on = settings.clickSound) { set { it.copy(clickSound = !it.clickSound) } }
        }

        Caption(tr("Управление"))
        Group {
            SwitchRow(tr("Кнопки громкости телефона"), tr("Меняют громкость ТВ, пока открыт пульт"), settings.volumeKeys) { set { it.copy(volumeKeys = !it.volumeKeys) } }
            GroupDivider()
            SwitchRow(tr("Не гасить экран"), on = settings.keepAwake) { set { it.copy(keepAwake = !it.keepAwake) } }
            GroupDivider()
            SwitchRow(tr("Пульт в шторке и на экране блокировки"), on = settings.notificationRemote) {
                val v = !settings.notificationRemote
                set { it.copy(notificationRemote = v) }
                onNotificationToggle(v)
            }
            GroupDivider()
            SwitchRow(tr("Включать ТВ по сети"), tr("Wake-on-LAN, нужен для кнопки питания"), settings.wakeOnLan) { set { it.copy(wakeOnLan = !it.wakeOnLan) } }
        }

        Caption(tr("Тачпад"))
        Group {
            SectionLabel(tr("Чувствительность курсора: ×{0}", String.format(java.util.Locale.US, "%.1f", settings.cursorSpeed)))
            androidx.compose.material3.Slider(
                value = settings.cursorSpeed, onValueChange = { vm.setCursorSpeed(it) }, valueRange = 0.4f..3f,
                colors = androidx.compose.material3.SliderDefaults.colors(thumbColor = c.accent, activeTrackColor = c.accent, inactiveTrackColor = c.pressed),
                modifier = Modifier.padding(horizontal = 14.dp).padding(bottom = 6.dp),
            )
        }

        Caption(tr("Подсказки"))
        Group {
            SwitchRow(tr("Показывать подсказки"), tr("Короткие советы на экранах пульта"), settings.tipsEnabled) { set { it.copy(tipsEnabled = !it.tipsEnabled) } }
            if (settings.dismissedTips.isNotEmpty()) {
                GroupDivider()
                GroupRow(tr("Показать скрытые подсказки снова"), titleColor = c.accent, leading = {
                    IconTile(RemoIcons.Info, 36.dp, 18.dp, bg = c.accentContainer, tint = c.accent, radius = 12.dp)
                }, onClick = { set { it.copy(dismissedTips = emptySet(), tipsEnabled = true) }; vm.showToast(tr("Подсказки снова включены")) })
            }
        }

        Caption(tr("Телевизоры"))
        Group {
            devices.filter { it.id != IR_DEVICE.id }.forEach { d ->
                val current = link.device?.id == d.id
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 56.dp)
                        .combinedClickable(
                            onClick = { actions.haptic(Haptic.TAP); vm.pick(d) },
                            onLongClick = { actions.haptic(Haptic.OK); vm.forget(d) },
                        )
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    IconTile(RemoIcons.Tv, 36.dp, 18.dp, radius = 12.dp)
                    Column(Modifier.weight(1f)) {
                        Text(d.name, style = Remo.type.body, color = c.ink)
                        val st = when {
                            current && link.state == LinkState.CONNECTED -> tr("подключено")
                            d.token != null || d.sessionKey != null -> tr("сопряжение сохранено")
                            else -> d.ip
                        }
                        Text("${d.protocol.label} · $st", style = Remo.type.label, color = c.muted)
                    }
                    if (current) Badge(tr("Сейчас"), c.accentContainer, c.accent)
                    else Icon(RemoIcons.ChevronRight, null, Modifier.size(18.dp), tint = c.muted)
                }
                GroupDivider()
            }
            GroupRow(tr("Добавить телевизор"), titleColor = c.accent, leading = {
                IconTile(RemoIcons.Plus, 36.dp, 18.dp, bg = c.accentContainer, tint = c.accent, radius = 12.dp)
            }, onClick = onAddTv)
        }
        if (devices.isNotEmpty()) {
            Text(tr("Долгое нажатие на телевизор удаляет его и сохранённое сопряжение."), style = Remo.type.small, color = c.muted, modifier = Modifier.padding(start = 4.dp, top = 8.dp))
        }

        Caption(tr("ИК-режим"))
        Group {
            GroupRow(tr("Набор кодов"), trailing = {
                Text(settings.irCodeSet.title, style = Remo.type.body.copy(fontSize = 14.sp), color = c.muted)
                Icon(RemoIcons.ChevronRight, null, Modifier.size(18.dp), tint = c.muted)
            }) {
                val next = IrCodeSet.entries[(settings.irCodeSet.ordinal + 1) % IrCodeSet.entries.size]
                set { it.copy(irCodeSet = next) }
                vm.showToast(tr("Набор кодов: {0}", next.title))
            }
        }
        Text("Remo 1.0", style = Remo.type.body, color = c.muted, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 18.dp))
    }
}

private data class ErrorSpec(
    val color: Color, val icon: ImageVector, val title: String, val text: String,
    val checks: List<String> = emptyList(),
    val primary: Pair<String, () -> Unit>, val secondary: Pair<String, () -> Unit>,
)

/** Every error says what happened, why, and offers one main way out. */
@Composable
fun ErrorScreen(
    vm: RemoViewModel,
    kind: ErrorKind,
    detail: String,
    link: Link,
    onBack: () -> Unit,
    onOpenWifi: () -> Unit,
    onScan: () -> Unit,
    onPairAgain: () -> Unit,
    onIr: () -> Unit,
    onManualIp: (String) -> Unit,
) {
    val c = Remo.colors
    var askIp by remember { mutableStateOf(false) }
    val spec = when (kind) {
        ErrorKind.WIFI -> ErrorSpec(
            c.warn, RemoIcons.WifiOff, tr("Wi‑Fi выключен"),
            tr("Телефон и телевизор должны быть в одной сети. Или управляйте через ИК-порт телефона."),
            primary = tr("Включить Wi‑Fi") to onOpenWifi, secondary = tr("Использовать ИК-пульт") to onIr,
        )
        ErrorKind.NONE -> ErrorSpec(
            c.accent, RemoIcons.Search, tr("Телевизор не найден"),
            tr("Никто не ответил в вашей сети Wi‑Fi. Проверьте три вещи:"),
            checks = listOf(
                tr("Телевизор включён, а не в режиме ожидания"),
                tr("Он подключён к той же сети Wi‑Fi"),
                tr("На ТВ разрешены внешние устройства"),
            ),
            primary = tr("Искать снова") to onScan, secondary = tr("Ввести IP вручную") to { askIp = true },
        )
        ErrorKind.DENIED -> ErrorSpec(
            c.error, RemoIcons.Ban, tr("Телевизор отказал"),
            tr("На ТВ выбрали «Запретить», или телефон в списке заблокированных. На ТВ откройте: Настройки → Общие → Диспетчер внешних устройств → Диспетчер подключения устройств."),
            primary = tr("Отправить запрос снова") to onPairAgain, secondary = tr("Выбрать другой ТВ") to onScan,
        )
        ErrorKind.LOST -> ErrorSpec(
            c.warn, RemoIcons.Refresh, tr("Связь потеряна"),
            tr("Телевизор уснул или сменил IP-адрес. ") + if (link.device?.mac != null) tr("Попробуйте включить его по сети.") else tr("Включите его обычным пультом и попробуйте снова."),
            primary = (if (link.device?.mac != null) tr("Включить ТВ по сети") else tr("Попробовать снова")) to onPairAgain,
            secondary = tr("Выбрать другой ТВ") to onScan,
        )
    }
    var showDetail by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp).padding(top = 4.dp, bottom = 14.dp)) {
        TopBar("", onBack)
        Spacer(Modifier.height(24.dp))
        Box(
            Modifier.align(Alignment.CenterHorizontally).padding(bottom = 20.dp).size(112.dp)
                .clip(RoundedCornerShape(36.dp)).background(spec.color.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center,
        ) { Icon(spec.icon, null, Modifier.size(54.dp), tint = spec.color) }
        ScreenTitle(spec.title, align = TextAlign.Center)
        ScreenSub(spec.text, align = TextAlign.Center)
        if (spec.checks.isNotEmpty()) {
            Column(Modifier.padding(bottom = 18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                spec.checks.forEach {
                    val shape = RoundedCornerShape(14.dp)
                    Row(
                        Modifier.fillMaxWidth().clip(shape).background(c.surface).keyEdge(shape).padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(RemoIcons.Check, null, Modifier.size(18.dp), tint = c.ok)
                        Text(it, style = Remo.type.body.copy(fontSize = 14.sp), color = c.ink)
                    }
                }
            }
        }
        PrimaryButton(spec.primary.first, onClick = spec.primary.second)
        Spacer(Modifier.height(10.dp))
        SecondaryButton(spec.secondary.first, onClick = spec.secondary.second)
        if (detail.isNotBlank()) {
            Text(
                tr("Подробнее"), style = Remo.type.small, color = c.muted, textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(top = 14.dp).clip(RoundedCornerShape(8.dp)).clickable { showDetail = !showDetail }.padding(8.dp),
            )
            AnimatedVisibility(showDetail) {
                Text(detail, style = Remo.type.small.copy(fontFamily = FontFamily.Monospace, fontSize = 12.sp), color = c.muted, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            }
        }
    }
    if (askIp) IpDialog(onDismiss = { askIp = false }) { askIp = false; onManualIp(it) }
}
