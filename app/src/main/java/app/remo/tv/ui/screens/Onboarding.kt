package app.remo.tv.ui.screens

import app.remo.tv.util.tr

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.remo.tv.ui.components.Group
import app.remo.tv.ui.components.PrimaryButton
import app.remo.tv.ui.components.RemoSwitch
import app.remo.tv.ui.components.ScreenSub
import app.remo.tv.ui.components.ScreenTitle
import app.remo.tv.ui.components.TextLink
import app.remo.tv.ui.components.keyEdge
import app.remo.tv.ui.theme.Remo
import app.remo.tv.ui.theme.RemoIcons
import kotlinx.coroutines.launch
import androidx.compose.foundation.clickable

private data class Slide(val title: String, val text: String)

private val slides get() = listOf(
    Slide(tr("Телефон стал пультом"), tr("Управляйте любым телевизором Samsung с 2010 года по Wi‑Fi или через ИК-порт телефона.")),
    Slide(tr("Три способа связи"), tr("Приложение само выберет подходящий для вашей модели.")),
    Slide(tr("Одно разрешение"), tr("Только чтобы найти телевизор. Мы ничего не отправляем в интернет.")),
)

@Composable
fun OnboardingScreen(onDone: (notifications: Boolean) -> Unit) {
    val pager = rememberPagerState { slides.size }
    val scope = rememberCoroutineScope()
    var notif by remember { mutableStateOf(true) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { onDone(notif) }

    fun finish() {
        val perms = buildList {
            if (Build.VERSION.SDK_INT >= 33) {
                add(Manifest.permission.NEARBY_WIFI_DEVICES)
                if (notif) add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        if (perms.isEmpty()) onDone(notif) else launcher.launch(perms.toTypedArray())
    }

    Column(Modifier.fillMaxSize().padding(horizontal = 18.dp).padding(top = 4.dp, bottom = 14.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextLink(tr("Пропустить")) { onDone(false) }
        }
        HorizontalPager(pager, Modifier.weight(1f).fillMaxWidth()) { page ->
            Column(Modifier.fillMaxSize()) {
                Box(Modifier.weight(1f).fillMaxWidth().heightIn(min = 250.dp), contentAlignment = Alignment.Center) {
                    when (page) {
                        0 -> TvPhoneArt(Modifier.widthIn(max = 300.dp).fillMaxWidth())
                        1 -> ModesArt()
                        else -> PermissionArt(notif) { notif = !notif }
                    }
                }
                Dots(slides.size, pager.currentPage)
                ScreenTitle(slides[page].title, align = TextAlign.Center)
                ScreenSub(slides[page].text, align = TextAlign.Center)
            }
        }
        PrimaryButton(if (pager.currentPage < slides.lastIndex) tr("Далее") else tr("Найти телевизор")) {
            if (pager.currentPage < slides.lastIndex) scope.launch { pager.animateScrollToPage(pager.currentPage + 1) } else finish()
        }
    }
}

@Composable
private fun Dots(n: Int, current: Int) {
    val c = Remo.colors
    Row(Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 14.dp), horizontalArrangement = Arrangement.Center) {
        repeat(n) { i ->
            val w by animateDpAsState(if (i == current) 24.dp else 8.dp, tween(250), label = "dot")
            Box(
                Modifier.padding(horizontal = 3.dp).width(w).height(8.dp).clip(RoundedCornerShape(4.dp))
                    .background(if (i == current) c.accent else c.pressed),
            )
        }
    }
}

@Composable
fun ModeRow(icon: ImageVector, bg: Color, fg: Color, title: String, text: String, trailing: (@Composable () -> Unit)? = null, onClick: (() -> Unit)? = null) {
    val c = Remo.colors
    val shape = RoundedCornerShape(20.dp)
    Row(
        Modifier.fillMaxWidth().clip(shape).background(c.surface).keyEdge(shape)
            .then(if (onClick != null) Modifier.clickable { onClick() } else Modifier)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(Modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).background(bg), contentAlignment = Alignment.Center) {
            Icon(icon, null, Modifier.size(22.dp), tint = fg)
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = Remo.type.bodyStrong, color = c.ink)
            Text(text, style = Remo.type.small, color = c.muted)
        }
        trailing?.invoke()
    }
}

@Composable
private fun ModesArt() {
    val c = Remo.colors
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        ModeRow(RemoIcons.Wifi, c.accentContainer, c.accent, tr("Wi‑Fi · Tizen, 2016 и новее"), tr("Мгновенно. Один раз подтвердите на ТВ."))
        ModeRow(RemoIcons.Wifi, c.warn.copy(alpha = 0.18f), c.warn, "Wi‑Fi · Smart TV 2010–2015", tr("Серии C–F сразу, H и J по PIN-коду с экрана."))
        ModeRow(RemoIcons.Ir, c.irLed.copy(alpha = 0.16f), c.irLed, tr("ИК-порт телефона"), tr("Без сети, если в телефоне есть ИК-передатчик."))
    }
}

@Composable
private fun PermissionArt(notif: Boolean, onToggle: () -> Unit) {
    val c = Remo.colors
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(Modifier.size(128.dp).clip(RoundedCornerShape(40.dp)).background(c.accentContainer), contentAlignment = Alignment.Center) {
            Icon(RemoIcons.Shield, null, Modifier.size(64.dp), tint = c.accent)
        }
        Spacer(Modifier.height(10.dp))
        ModeRow(RemoIcons.Wifi, c.accentContainer, c.accent, tr("Устройства поблизости"), tr("Найти телевизор в вашей сети. Обязательно."), trailing = {
            Icon(RemoIcons.Check, null, Modifier.size(22.dp), tint = c.ink)
        })
        ModeRow(RemoIcons.Bell, c.pressed, c.ink, tr("Уведомления"), tr("Мини-пульт в шторке. По желанию."), trailing = { RemoSwitch(notif) }, onClick = onToggle)
    }
}

/** The onboarding illustration: TV, phone and signal waves (viewBox 320×240 from the design). */
@Composable
fun TvPhoneArt(modifier: Modifier = Modifier) {
    val c = Remo.colors
    val t = rememberInfiniteTransition(label = "waves")
    val w1 by t.animateFloat(0f, 1f, infiniteRepeatable(tween(2400, easing = LinearEasing), RepeatMode.Restart), label = "w1")
    Canvas(modifier.aspectRatio(320f / 240f)) {
        val k = size.width / 320f
        fun o(x: Float, y: Float) = Offset(x * k, y * k)
        fun sz(w: Float, h: Float) = Size(w * k, h * k)
        fun cr(r: Float) = CornerRadius(r * k, r * k)
        drawOval(c.line, o(30f, 214f), sz(260f, 16f))
        drawRoundRect(c.pressed, o(18f, 22f), sz(244f, 150f), cr(12f))
        drawRoundRect(Brush.linearGradient(listOf(c.accent, Color(0xFF0B1A5C)), o(26f, 30f), o(254f, 164f)), o(26f, 30f), sz(228f, 134f), cr(6f))
        drawRoundRect(Color.White.copy(alpha = 0.85f), o(44f, 120f), sz(120f, 8f), cr(4f))
        drawRoundRect(Color.White.copy(alpha = 0.45f), o(44f, 136f), sz(76f, 6f), cr(3f))
        drawCircle(Color.White.copy(alpha = 0.12f), 22f * k, o(214f, 64f))
        val stand = Path().apply { moveTo(120f * k, 172f * k); lineTo(160f * k, 172f * k); lineTo(166f * k, 194f * k); lineTo(114f * k, 194f * k); close() }
        drawPath(stand, c.pressed)
        drawRoundRect(c.pressed, o(96f, 192f), sz(88f, 7f), cr(3.5f))
        wave(c.accent, k, 226f, 110f, 30f, alpha(w1))
        wave(c.accent, k, 216f, 96f, 46f, alpha((w1 + 0.833f) % 1f))
        rotate(-12f, o(262f, 170f)) {
            drawRoundRect(c.ink, o(232f, 108f), sz(62f, 118f), cr(16f))
            drawRoundRect(c.surface, o(237f, 113f), sz(52f, 108f), cr(12f))
            drawCircle(c.pressed, 17f * k, o(263f, 152f))
            drawCircle(c.accent, 7f * k, o(263f, 152f))
            drawRoundRect(c.pressed, o(246f, 182f), sz(12f, 12f), cr(4f))
            drawRoundRect(c.pressed, o(268f, 182f), sz(12f, 12f), cr(4f))
            drawRoundRect(c.pressed, o(246f, 200f), sz(34f, 8f), cr(4f))
        }
    }
}

/** Keyframes of the design's wave: fade in by 30 %, out by 100 %. */
private fun alpha(p: Float): Float = if (p < 0.3f) p / 0.3f else 1f - (p - 0.3f) / 0.7f

private fun DrawScope.wave(color: Color, k: Float, x: Float, y: Float, r: Float, a: Float) {
    drawArc(
        color.copy(alpha = a.coerceIn(0f, 1f)),
        startAngle = 200f, sweepAngle = 50f, useCenter = false,
        topLeft = Offset((x + r * 0.2f) * k, (y - r * 0.1f) * k), size = Size(r * 2 * k, r * 2 * k),
        style = Stroke(4f * k, cap = StrokeCap.Round),
    )
}

