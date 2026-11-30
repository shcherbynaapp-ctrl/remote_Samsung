package app.remo.tv.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.remo.tv.data.Settings
import app.remo.tv.ui.components.Caption
import app.remo.tv.ui.components.LocalActions
import app.remo.tv.ui.components.LocalReduceMotion
import app.remo.tv.ui.components.PrimaryButton
import app.remo.tv.ui.components.PulseRings
import app.remo.tv.ui.components.Tip
import app.remo.tv.ui.components.TopBar
import app.remo.tv.ui.components.keyEdge
import app.remo.tv.ui.components.neonGlow
import app.remo.tv.ui.components.neonRim
import app.remo.tv.ui.components.rememberBreath
import app.remo.tv.ui.components.rememberNeonSpin
import app.remo.tv.ui.components.softShadow
import app.remo.tv.ui.components.staggerIn
import app.remo.tv.ui.theme.Remo
import app.remo.tv.ui.theme.RemoIcons
import app.remo.tv.util.Haptic
import app.remo.tv.util.tr
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

enum class Art { REMOTE, TOUCH, TEXT, APPS, CAST, POWER, IR, LANG }

private data class Feature(val art: Art, val title: String, val text: String, val open: (() -> Unit)?)

/**
 * "What Remo can do": animated feature cards that open the feature, gestures, and every tip
 * grouped by screen. Reached from Settings and from the cast screen.
 */
@Composable
fun DiscoverScreen(
    settings: Settings,
    onBack: () -> Unit,
    onOpen: (Art) -> Unit,
    onResetTips: () -> Unit,
) {
    val c = Remo.colors
    val actions = LocalActions.current
    val features = listOf(
        Feature(Art.REMOTE, tr("Пульт как настоящий"), tr("Крестовина, громкость и каналы под большим пальцем. Удержание повторяет команду, каждое нажатие отзывается вибрацией."), { onOpen(Art.REMOTE) }),
        Feature(Art.TOUCH, tr("Тачпад и курсор"), tr("Свайпы вместо стрелок, а в браузере настоящий курсор с ползунком чувствительности."), { onOpen(Art.TOUCH) }),
        Feature(Art.TEXT, tr("Клавиатура телефона"), tr("Текст появляется на ТВ прямо во время набора. Недавние запросы всегда под рукой."), { onOpen(Art.TEXT) }),
        Feature(Art.APPS, tr("Приложения в одно касание"), tr("YouTube, Netflix и всё, что установлено на ТВ. Закрепляйте любимые наверху."), { onOpen(Art.APPS) }),
        Feature(Art.CAST, tr("Трансляция на ТВ"), tr("Повтор экрана, фото и видео из галереи, Smart View."), { onOpen(Art.CAST) }),
        Feature(Art.POWER, tr("Включение по сети"), tr("Кнопка питания будит выключенный телевизор через Wake-on-LAN."), null),
        Feature(Art.IR, tr("ИК-пульт без Wi‑Fi"), tr("Если в телефоне есть ИК-порт, пульт работает с любым Samsung даже без сети."), null),
        Feature(Art.LANG, tr("10 языков"), tr("Интерфейс на вашем языке. Сменить можно в любой момент."), { onOpen(Art.LANG) }),
    )
    val gestures = listOf(
        RemoIcons.Plus to tr("Удержание кнопки: команда повторяется"),
        RemoIcons.Touch to tr("Свайп по тачпаду: стрелки, касание: OK"),
        RemoIcons.Gesture to tr("Долгое касание тачпада: меню «Ещё»"),
        RemoIcons.Mute to tr("Кнопки громкости телефона: громкость ТВ"),
        RemoIcons.Apps to tr("Долгое нажатие на приложение: закрепить"),
        RemoIcons.Tv to tr("Долгое нажатие на ТВ в настройках: удалить"),
    )
    val groups = listOf(
        tr("Пульт") to Tips.remote,
        tr("Тачпад") to (Tips.touchArrows + Tips.touchCursor),
        tr("Цифры") to Tips.numbers,
        tr("Ввод текста") to Tips.keyboard,
        tr("Приложения") to Tips.apps,
        tr("ИК-пульт") to Tips.ir,
    )

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp).padding(top = 4.dp, bottom = 18.dp)) {
        TopBar(tr("Возможности"), onBack)
        DiscoverHero(Modifier.staggerIn(0))
        Text(
            tr("Что умеет Remo"), style = Remo.type.display, color = c.ink, textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(top = 6.dp).staggerIn(1),
        )
        Text(
            tr("Всё, что делает пульт удобнее обычного. Нажмите на карточку, чтобы попробовать."),
            style = Remo.type.body, color = c.muted, textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 16.dp).staggerIn(2),
        )
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            features.forEachIndexed { i, f ->
                FeatureCard(f, Modifier.staggerIn(3 + i)) { actions.haptic(Haptic.TAP); f.open?.invoke() }
            }
        }

        Caption(tr("Жесты"))
        val shape = RoundedCornerShape(20.dp)
        Column(Modifier.fillMaxWidth().softShadow(shape).clip(shape).background(c.surface).keyEdge(shape).padding(vertical = 4.dp)) {
            gestures.forEachIndexed { i, (icon, text) ->
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(horizontal = 14.dp).staggerIn(i),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(Modifier.size(34.dp).clip(RoundedCornerShape(11.dp)).background(c.accentContainer), contentAlignment = Alignment.Center) {
                        Icon(icon, null, Modifier.size(18.dp), tint = c.accent)
                    }
                    Text(text, style = Remo.type.body.copy(fontSize = 14.5.sp), color = c.ink, modifier = Modifier.weight(1f))
                }
            }
        }

        Caption(tr("Все подсказки"))
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            groups.forEach { (title, tips) -> TipGroup(title, tips) }
        }
        Spacer(Modifier.height(16.dp))
        if (settings.dismissedTips.isNotEmpty() || !settings.tipsEnabled) {
            PrimaryButton(tr("Снова показывать подсказки на экранах"), icon = RemoIcons.Refresh) { onResetTips() }
        }
    }
}

@Composable
private fun DiscoverHero(modifier: Modifier) {
    val c = Remo.colors
    val spin by rememberNeonSpin(7000)
    val breath by rememberBreath(2600)
    Box(modifier.fillMaxWidth().height(170.dp), contentAlignment = Alignment.Center) {
        PulseRings(c.neonB, Modifier.requiredSize(170.dp), rings = 3, periodMs = 3600)
        // orbiting dots
        val reduce = LocalReduceMotion.current
        Canvas(Modifier.requiredSize(150.dp)) {
            val r = size.minDimension / 2f - 6.dp.toPx()
            val cols = listOf(c.neonA, c.neonB, c.neonC)
            for (i in 0 until 3) {
                val a = ((if (reduce) 0f else spin) + i * 120f) * (PI / 180f).toFloat()
                val p = center + Offset(cos(a) * r, sin(a) * r)
                drawCircle(cols[i].copy(alpha = 0.25f), 9.dp.toPx(), p)
                drawCircle(cols[i], 4.dp.toPx(), p)
            }
        }
        Box(
            Modifier.size(96.dp)
                .neonGlow(c.neonB, 26.dp, null, if (c.dark) 0.4f + 0.4f * breath else 0f)
                .clip(CircleShape)
                .background(Brush.linearGradient(listOf(c.neonA, c.neonB, c.neonC)))
                .neonRim(spin, listOf(Color.White.copy(alpha = 0.9f), Color.Transparent, Color.White.copy(alpha = 0.5f), Color.Transparent), 2.dp),
            contentAlignment = Alignment.Center,
        ) {
            Icon(RemoIcons.Sparkle, null, Modifier.size(46.dp).rotate(if (LocalReduceMotion.current) 0f else spin / 12f), tint = Color.White)
        }
    }
}

@Composable
private fun FeatureCard(f: Feature, modifier: Modifier, onClick: () -> Unit) {
    val c = Remo.colors
    val shape = RoundedCornerShape(22.dp)
    Row(
        modifier.fillMaxWidth().softShadow(shape).clip(shape)
            .background(Brush.horizontalGradient(listOf(c.surface, if (c.dark) androidx.compose.ui.graphics.lerp(c.surface, c.neonA, 0.06f) else c.surface)))
            .keyEdge(shape)
            .then(if (f.open != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(72.dp).clip(RoundedCornerShape(18.dp)).background(c.bg.copy(alpha = if (c.dark) 0.7f else 0.5f)), contentAlignment = Alignment.Center) {
            FeatureArt(f.art, Modifier.size(64.dp))
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(f.title, style = Remo.type.bodyStrong.copy(fontSize = 16.sp), color = c.ink)
            Text(f.text, style = Remo.type.small, color = c.muted, modifier = Modifier.padding(top = 3.dp))
        }
        if (f.open != null) {
            Spacer(Modifier.width(6.dp))
            Icon(RemoIcons.ChevronRight, null, Modifier.size(18.dp), tint = c.muted)
        }
    }
}

@Composable
private fun TipGroup(title: String, tips: List<Tip>) {
    val c = Remo.colors
    val actions = LocalActions.current
    var open by rememberSaveable(title) { mutableStateOf(false) }
    val rot by animateFloatAsState(if (open) 90f else 0f, spring(dampingRatio = 0.7f, stiffness = 500f), label = "rot")
    val shape = RoundedCornerShape(18.dp)
    Column(Modifier.fillMaxWidth().softShadow(shape).clip(shape).background(c.surface).keyEdge(shape)) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 54.dp).clickable { actions.haptic(Haptic.TAP); open = !open }.padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(title, style = Remo.type.bodyStrong, color = c.ink, modifier = Modifier.weight(1f))
            Box(Modifier.clip(RoundedCornerShape(10.dp)).background(c.accentContainer).padding(horizontal = 8.dp, vertical = 2.dp)) {
                Text(tips.size.toString(), style = Remo.type.label.copy(fontWeight = FontWeight.SemiBold), color = c.accent)
            }
            Spacer(Modifier.width(8.dp))
            Icon(RemoIcons.ChevronRight, null, Modifier.size(18.dp).rotate(rot), tint = c.muted)
        }
        AnimatedVisibility(open, enter = expandVertically(spring(dampingRatio = 0.85f, stiffness = 380f)) + fadeIn(tween(220)), exit = shrinkVertically(tween(200)) + fadeOut(tween(120))) {
            Column(Modifier.padding(start = 14.dp, end = 14.dp, bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                tips.forEachIndexed { i, t ->
                    Row(Modifier.staggerIn(i), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(t.icon, null, Modifier.size(18.dp).padding(top = 1.dp), tint = c.accent)
                        Text(t.text, style = Remo.type.small.copy(fontSize = 13.5.sp), color = c.ink)
                    }
                }
            }
        }
    }
}

/** Small looping illustrations, one per feature. */
@Composable
fun FeatureArt(art: Art, modifier: Modifier) {
    val c = Remo.colors
    val reduce = LocalReduceMotion.current
    val inf = rememberInfiniteTransition(label = "art")
    val p by inf.animateFloat(0f, 1f, infiniteRepeatable(tween(2400, easing = LinearEasing), RepeatMode.Restart), label = "p")
    val t = if (reduce) 0.35f else p
    Canvas(modifier) {
        when (art) {
            Art.REMOTE -> drawRemote(t, c.neonA, c.neonC, c.key)
            Art.TOUCH -> drawTouch(t, c.neonC, c.neonB, c.key)
            Art.TEXT -> drawTyping(t, c.neonA, c.ink, c.key)
            Art.APPS -> drawApps(t, listOf(Color(0xFFFF3B3B), c.neonA, c.neonB, c.neonC))
            Art.CAST -> drawCast(t, c.neonC, c.neonA, c.neonB)
            Art.POWER -> drawPower(t, c.error)
            Art.IR -> drawIr(t, c.irLed, c.key)
            Art.LANG -> drawLang(t, c.neonA, c.neonB)
        }
    }
}

private fun DrawScope.drawRemote(t: Float, a: Color, b: Color, key: Color) {
    val r = size.minDimension * 0.42f
    drawCircle(key, r)
    val active = (t * 4).toInt() % 4
    for (i in 0 until 4) {
        val start = -135f + i * 90f + 6f
        drawArc(if (i == active) a else a.copy(alpha = 0.18f), start, 78f, false, center - Offset(r, r), Size(r * 2, r * 2), style = Stroke(5.dp.toPx(), cap = StrokeCap.Round))
    }
    val pulse = ((t * 4) % 1f)
    drawCircle(b.copy(alpha = 0.35f * (1 - pulse)), r * 0.42f + pulse * r * 0.3f)
    drawCircle(b, r * 0.38f, style = Stroke(2.5f.dp.toPx()))
}

private fun DrawScope.drawTouch(t: Float, a: Color, b: Color, key: Color) {
    val pad = 6.dp.toPx()
    drawRoundRect(key, Offset(pad, pad), Size(size.width - pad * 2, size.height - pad * 2), CornerRadius(12.dp.toPx()))
    val cx = center.x; val cy = center.y
    val rx = size.width * 0.28f; val ry = size.height * 0.22f
    for (k in 0 until 10) {
        val q = t - k * 0.018f
        val ang = q * 2 * PI.toFloat()
        val pt = Offset(cx + rx * sin(ang), cy + ry * sin(2 * ang))
        val al = (1f - k / 10f)
        drawCircle((if (k == 0) a else b).copy(alpha = al * 0.9f), (6f - k * 0.45f).dp.toPx(), pt)
    }
}

private fun DrawScope.drawTyping(t: Float, a: Color, ink: Color, key: Color) {
    val h = size.height * 0.36f
    val top = center.y - h / 2
    val left = 6.dp.toPx(); val w = size.width - left * 2
    drawRoundRect(key, Offset(left, top), Size(w, h), CornerRadius(8.dp.toPx()))
    drawRoundRect(a, Offset(left, top), Size(w, h), CornerRadius(8.dp.toPx()), style = Stroke(1.5f.dp.toPx()))
    val n = (t * 7).toInt().coerceAtMost(5)
    val cw = 6.dp.toPx(); val gap = 2.5f.dp.toPx()
    var x = left + 7.dp.toPx()
    repeat(n) { drawRoundRect(ink.copy(alpha = 0.8f), Offset(x, center.y - 4.dp.toPx()), Size(cw, 8.dp.toPx()), CornerRadius(2.dp.toPx())); x += cw + gap }
    if ((t * 6).toInt() % 2 == 0) drawLine(a, Offset(x + 1.dp.toPx(), center.y - 6.dp.toPx()), Offset(x + 1.dp.toPx(), center.y + 6.dp.toPx()), 2.dp.toPx())
}

private fun DrawScope.drawApps(t: Float, cols: List<Color>) {
    val s = size.minDimension * 0.34f
    val gap = size.minDimension * 0.08f
    val ox = center.x - s - gap / 2; val oy = center.y - s - gap / 2
    for (i in 0 until 4) {
        val local = ((t * 4) - i).let { if (it < 0) it + 4 else it }.coerceIn(0f, 4f)
        val pop = if (local < 1f) 1f + 0.18f * sin(local * PI.toFloat()) else 1f
        val x = ox + (i % 2) * (s + gap); val y = oy + (i / 2) * (s + gap)
        val ss = s * pop; val d = (ss - s) / 2
        drawRoundRect(cols[i], Offset(x - d, y - d), Size(ss, ss), CornerRadius(7.dp.toPx()))
    }
}

private fun DrawScope.drawCast(t: Float, a: Color, b: Color, c2: Color) {
    val tvW = size.width * 0.62f; val tvH = tvW * 0.62f
    val tvX = size.width - tvW - 4.dp.toPx(); val tvY = 8.dp.toPx()
    drawRoundRect(b, Offset(tvX, tvY), Size(tvW, tvH), CornerRadius(6.dp.toPx()), style = Stroke(2.dp.toPx()))
    val origin = Offset(8.dp.toPx(), size.height - 8.dp.toPx())
    for (i in 0 until 3) {
        val q = (t + i / 3f) % 1f
        val r = size.width * (0.15f + 0.55f * q)
        drawArc(listOf(a, b, c2)[i].copy(alpha = 1f - q), -90f, 90f, false, origin - Offset(r, r), Size(r * 2, r * 2), style = Stroke(3.dp.toPx(), cap = StrokeCap.Round))
    }
    drawCircle(a, 3.dp.toPx(), origin)
}

private fun DrawScope.drawPower(t: Float, col: Color) {
    val r = size.minDimension * 0.24f
    for (i in 0 until 2) {
        val q = (t + i * 0.5f) % 1f
        drawCircle(col.copy(alpha = 0.5f * (1 - q)), r + q * r * 1.0f, style = Stroke(2.dp.toPx()))
    }
    drawArc(col, -60f, 300f, false, center - Offset(r * 0.7f, r * 0.7f), Size(r * 1.4f, r * 1.4f), style = Stroke(3.dp.toPx(), cap = StrokeCap.Round))
    drawLine(col, center - Offset(0f, r * 0.95f), center - Offset(0f, r * 0.2f), 3.dp.toPx(), cap = StrokeCap.Round)
}

private fun DrawScope.drawIr(t: Float, led: Color, key: Color) {
    val phW = size.width * 0.3f; val phH = size.height * 0.46f
    val x = center.x - phW / 2; val y = size.height - phH - 4.dp.toPx()
    drawRoundRect(key, Offset(x, y), Size(phW, phH), CornerRadius(5.dp.toPx()))
    drawCircle(led, 2.5f.dp.toPx(), Offset(center.x, y + 3.dp.toPx()))
    for (i in 0 until 4) {
        val q = (t * 1.5f + i / 4f) % 1f
        val yy = y - 4.dp.toPx() - q * (y - 6.dp.toPx())
        val w = 4.dp.toPx() + q * 14.dp.toPx()
        drawLine(led.copy(alpha = 1f - q), Offset(center.x - w / 2, yy), Offset(center.x + w / 2, yy), 2.5f.dp.toPx(), cap = StrokeCap.Round)
    }
}

private fun DrawScope.drawLang(t: Float, a: Color, b: Color) {
    val r = size.minDimension * 0.36f
    drawCircle(a, r, style = Stroke(2.5f.dp.toPx()))
    val k = cos(t * 2 * PI.toFloat())
    val w = (r * kotlin.math.abs(k)).coerceAtLeast(1f)
    drawOval(b, center - Offset(w, r), Size(w * 2, r * 2), style = Stroke(2.dp.toPx()))
    drawLine(a.copy(alpha = 0.7f), center - Offset(r, 0f), center + Offset(r, 0f), 2.dp.toPx())
    drawLine(a.copy(alpha = 0.4f), center - Offset(r * 0.87f, r * 0.5f), center + Offset(r * 0.87f, -r * 0.5f), 1.5f.dp.toPx())
    drawLine(a.copy(alpha = 0.4f), center - Offset(r * 0.87f, -r * 0.5f), center + Offset(r * 0.87f, r * 0.5f), 1.5f.dp.toPx())
}

/** Entry card to the features page, used at the top of Settings. */
@Composable
fun DiscoverBanner(modifier: Modifier = Modifier, onClick: () -> Unit) {
    val c = Remo.colors
    val actions = LocalActions.current
    val shape = RoundedCornerShape(22.dp)
    val inf = rememberInfiniteTransition(label = "banner")
    val shift by inf.animateFloat(0f, 1f, infiniteRepeatable(tween(5000, easing = LinearEasing), RepeatMode.Reverse), label = "s")
    val s = if (LocalReduceMotion.current) 0.5f else shift
    Row(
        modifier.fillMaxWidth()
            .then(if (c.dark) Modifier.neonGlow(c.neonB, 16.dp, 22.dp, 0.35f) else Modifier.softShadow(shape))
            .clip(shape)
            .background(
                Brush.linearGradient(
                    listOf(c.neonA, c.neonB, c.neonC),
                    start = Offset(-300f + 600f * s, 0f), end = Offset(700f + 600f * s, 400f),
                ),
            )
            .clickable(role = Role.Button) { actions.haptic(Haptic.TAP); onClick() }
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(42.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.22f)), contentAlignment = Alignment.Center) {
            Icon(RemoIcons.Sparkle, null, Modifier.size(24.dp), tint = Color.White)
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(tr("Что умеет Remo"), style = Remo.type.bodyStrong.copy(fontSize = 16.sp), color = Color.White)
            Text(tr("Возможности, жесты и все подсказки"), style = Remo.type.small, color = Color.White.copy(alpha = 0.85f))
        }
        Icon(RemoIcons.ChevronRight, null, Modifier.size(20.dp), tint = Color.White)
    }
}
