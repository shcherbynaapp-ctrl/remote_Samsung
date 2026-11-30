package app.remo.tv.ui.screens

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.media.projection.MediaProjectionManager
import android.provider.Settings as AndroidSettings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.remo.tv.RemoViewModel
import app.remo.tv.Screen
import app.remo.tv.cast.CastHub
import app.remo.tv.cast.MirrorPhase
import app.remo.tv.cast.MirrorService
import app.remo.tv.data.Protocol
import app.remo.tv.net.Link
import app.remo.tv.ui.components.InfoNote
import app.remo.tv.ui.components.LocalActions
import app.remo.tv.ui.components.LocalReduceMotion
import app.remo.tv.ui.components.PrimaryButton
import app.remo.tv.ui.components.SecondaryButton
import app.remo.tv.ui.components.TextLink
import app.remo.tv.ui.components.TopBar
import app.remo.tv.ui.components.keyEdge
import app.remo.tv.ui.components.neonGlow
import app.remo.tv.ui.components.rememberBreath
import app.remo.tv.ui.components.softShadow
import app.remo.tv.ui.components.staggerIn
import app.remo.tv.ui.theme.Remo
import app.remo.tv.ui.theme.RemoIcons
import app.remo.tv.util.Haptic
import app.remo.tv.util.tr
import kotlinx.coroutines.launch

/** Everything that puts the phone's content on the TV: mirroring, photos & videos, Smart View. */
@Composable
fun CastScreen(vm: RemoViewModel, link: Link, onBack: () -> Unit, onDiscover: () -> Unit) {
    val c = Remo.colors
    val context = LocalContext.current
    val actions = LocalActions.current
    val scope = rememberCoroutineScope()
    val mirror by CastHub.mirror.collectAsState()
    val playing by CastHub.playing.collectAsState()
    val tvIp = link.device?.takeIf { it.protocol != Protocol.IR }?.ip?.takeIf { it.isNotBlank() }

    fun report(r: CastHub.Result) {
        when (r) {
            CastHub.Result.Ok -> actions.haptic(Haptic.OK)
            CastHub.Result.NoRenderer -> { actions.haptic(Haptic.ERROR); vm.showToast(tr("Телевизор не принимает видео по DLNA")) }
            CastHub.Result.Failed -> { actions.haptic(Haptic.ERROR); vm.showToast(tr("Телевизор не открыл файл")) }
        }
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(30)) { uris ->
        if (uris.isNotEmpty() && tvIp != null) {
            vm.showToast(tr("Отправляем на ТВ…"))
            scope.launch { report(CastHub.castMedia(context, tvIp, uris, 0)) }
        }
    }
    val consent = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        val data = res.data
        if (res.resultCode == Activity.RESULT_OK && data != null && tvIp != null) {
            MirrorService.start(context, res.resultCode, data, tvIp)
        }
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp).padding(top = 4.dp, bottom = 14.dp)) {
        TopBar(tr("Трансляция"), onBack)
        CastHero(Modifier.fillMaxWidth().height(150.dp).staggerIn(0), live = mirror.phase == MirrorPhase.LIVE || playing != null)
        Text(
            tr("Телефон на большом экране"), style = Remo.type.display.copy(fontSize = 24.sp), color = c.ink, textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp).staggerIn(1),
        )
        Text(
            tr("Три способа показать фото, видео или весь экран на телевизоре."), style = Remo.type.body, color = c.muted, textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 14.dp).staggerIn(2),
        )
        if (tvIp == null) {
            InfoNote(tr("Повтор экрана и отправка файлов работают по Wi‑Fi: подключитесь к телевизору. Smart View доступен всегда."), Modifier.padding(bottom = 12.dp).staggerIn(3))
        }

        CastCard(
            RemoIcons.Phone, tr("Повтор экрана"),
            tr("Весь экран телефона на ТВ через DLNA. Задержка 1–3 секунды: отлично для фото, презентаций и сайтов, не для игр."),
            listOf(c.neonA, c.neonB), Modifier.staggerIn(4),
            badge = when (mirror.phase) {
                MirrorPhase.LIVE -> tr("В эфире")
                MirrorPhase.STARTING -> tr("Запуск…")
                else -> null
            },
        ) {
            AnimatedVisibility(mirror.phase == MirrorPhase.ERROR && mirror.message != null) {
                Text(mirror.message ?: "", style = Remo.type.small, color = c.error, modifier = Modifier.padding(bottom = 10.dp))
            }
            AnimatedContent(mirror.phase == MirrorPhase.LIVE || mirror.phase == MirrorPhase.STARTING, transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(150)) }, label = "mb") { on ->
                if (on) SecondaryButton(tr("Остановить трансляцию"), icon = RemoIcons.Close) { MirrorService.stop(context) }
                else PrimaryButton(tr("Начать повтор экрана"), icon = RemoIcons.Cast, enabled = tvIp != null) {
                    val mpm = context.getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
                    consent.launch(mpm.createScreenCaptureIntent())
                }
            }
        }
        Spacer(Modifier.height(12.dp))

        CastCard(
            RemoIcons.Photo, tr("Фото и видео"),
            tr("Выберите снимки или ролики из галереи: ТВ покажет их в полном качестве. Листайте фото прямо с телефона."),
            listOf(c.neonC, c.neonA), Modifier.staggerIn(5),
            badge = if (playing != null) tr("На экране") else null,
        ) {
            val now = playing
            AnimatedVisibility(now != null, enter = expandVertically(spring(dampingRatio = 0.8f, stiffness = 400f)) + fadeIn(), exit = shrinkVertically() + fadeOut()) {
                if (now != null) {
                    Column(Modifier.padding(bottom = 10.dp)) {
                        Text(now.title, style = Remo.type.bodyStrong, color = c.ink, maxLines = 1)
                        if (now.total > 1) Text(tr("{0} из {1}", now.index + 1, now.total), style = Remo.type.label, color = c.muted)
                        if (now.total > 1 && tvIp != null) {
                            Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                SecondaryButton(tr("Назад"), Modifier.weight(1f), icon = RemoIcons.Left) { scope.launch { report(CastHub.step(context, tvIp, -1)) } }
                                SecondaryButton(tr("Дальше"), Modifier.weight(1f), icon = RemoIcons.Right) { scope.launch { report(CastHub.step(context, tvIp, 1)) } }
                            }
                        }
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PrimaryButton(tr("Выбрать"), Modifier.weight(1f), icon = RemoIcons.Photo, enabled = tvIp != null) {
                    picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo))
                }
                if (playing != null && tvIp != null) {
                    SecondaryButton(tr("Стоп"), Modifier.weight(1f), icon = RemoIcons.Close) { scope.launch { CastHub.stopMedia(tvIp) } }
                }
            }
        }
        Spacer(Modifier.height(12.dp))

        CastCard(
            RemoIcons.Cast, "Smart View",
            tr("Системный повтор экрана Samsung и Android с минимальной задержкой. Откроется панель трансляции: выберите в ней свой телевизор."),
            listOf(c.neonB, c.neonC), Modifier.staggerIn(6),
        ) {
            SecondaryButton(tr("Открыть Smart View"), icon = RemoIcons.Cast) {
                if (!openSmartView(context)) vm.showToast(tr("Откройте Smart View в шторке быстрых настроек"))
            }
        }
        Spacer(Modifier.height(8.dp))
        TextLink(tr("Все возможности Remo"), Modifier.align(Alignment.CenterHorizontally).staggerIn(7)) { onDiscover() }
    }
}

/** Tries Samsung's Smart View, then Android's cast settings. Returns false if nothing could open. */
fun openSmartView(context: Context): Boolean {
    val candidates = buildList {
        context.packageManager.getLaunchIntentForPackage("com.samsung.android.smartmirroring")?.let { add(it) }
        add(Intent("com.samsung.android.smartmirroring.CASTING_DIALOG").setPackage("com.samsung.android.smartmirroring"))
        add(Intent(AndroidSettings.ACTION_CAST_SETTINGS))
        add(Intent("android.settings.WIFI_DISPLAY_SETTINGS"))
    }
    for (i in candidates) {
        val ok = runCatching { context.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess
        if (ok) return true
    }
    return false
}

@Composable
private fun CastCard(
    icon: ImageVector, title: String, text: String, gradient: List<Color>, modifier: Modifier,
    badge: String? = null, content: @Composable ColumnScope.() -> Unit,
) {
    val c = Remo.colors
    val shape = RoundedCornerShape(24.dp)
    val breath by rememberBreath(2200)
    Column(
        modifier.fillMaxWidth()
            .then(if (c.dark && badge != null) Modifier.neonGlow(gradient.first(), 18.dp, 24.dp, 0.25f + 0.25f * breath) else Modifier.softShadow(shape))
            .clip(shape).background(c.surface).keyEdge(shape)
            .padding(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(46.dp)
                    .then(if (c.dark) Modifier.neonGlow(gradient.first(), 10.dp, 15.dp, 0.5f) else Modifier)
                    .clip(RoundedCornerShape(15.dp)).background(Brush.linearGradient(gradient)),
                contentAlignment = Alignment.Center,
            ) { Icon(icon, null, Modifier.size(24.dp), tint = Color.White) }
            Spacer(Modifier.width(12.dp))
            Text(title, style = Remo.type.title, color = c.ink, modifier = Modifier.weight(1f))
            AnimatedVisibility(badge != null, enter = fadeIn() + expandVertically(), exit = fadeOut() + shrinkVertically()) {
                LiveBadge(badge ?: "")
            }
        }
        Text(text, style = Remo.type.body.copy(fontSize = 14.sp), color = c.muted, modifier = Modifier.padding(top = 10.dp, bottom = 14.dp))
        content()
    }
}

@Composable
private fun LiveBadge(text: String) {
    val c = Remo.colors
    val b by rememberBreath(900)
    Row(
        Modifier.clip(RoundedCornerShape(12.dp)).background(c.error.copy(alpha = 0.14f)).padding(horizontal = 9.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(Modifier.size(8.dp).neonGlow(c.error, 6.dp, null, 0.4f + 0.6f * b).clip(CircleShape).background(c.error.copy(alpha = 0.6f + 0.4f * b)))
        Text(text, style = Remo.type.label, color = c.error)
    }
}

/** Phone on the left, TV on the right, neon waves flowing between them. */
@Composable
private fun CastHero(modifier: Modifier, live: Boolean) {
    val c = Remo.colors
    val reduce = LocalReduceMotion.current
    val t = rememberInfiniteTransition(label = "hero")
    val p by t.animateFloat(0f, 1f, infiniteRepeatable(tween(if (live) 1400 else 2600, easing = LinearEasing), RepeatMode.Restart), label = "p")
    val phase = if (reduce) 0.5f else p
    Canvas(modifier) {
        val w = size.width; val h = size.height
        val cy = h / 2
        // TV
        val tvW = w * 0.42f; val tvH = tvW * 0.6f
        val tvX = w - tvW - w * 0.06f; val tvY = cy - tvH / 2 - 6.dp.toPx()
        drawRoundRect(Brush.linearGradient(listOf(c.neonA.copy(alpha = 0.25f), c.neonB.copy(alpha = 0.18f)), Offset(tvX, tvY), Offset(tvX + tvW, tvY + tvH)), Offset(tvX, tvY), Size(tvW, tvH), CornerRadius(10.dp.toPx()))
        drawRoundRect(c.neonA.copy(alpha = 0.9f), Offset(tvX, tvY), Size(tvW, tvH), CornerRadius(10.dp.toPx()), style = Stroke(2.dp.toPx()))
        drawLine(c.neonA.copy(alpha = 0.7f), Offset(tvX + tvW * 0.35f, tvY + tvH + 9.dp.toPx()), Offset(tvX + tvW * 0.65f, tvY + tvH + 9.dp.toPx()), 2.5f.dp.toPx())
        // picture on the TV: bars that brighten when live
        val glow = if (live) 0.55f + 0.35f * kotlin.math.sin(phase * 6.283f) else 0.25f
        drawRoundRect(c.neonC.copy(alpha = glow * 0.5f), Offset(tvX + tvW * 0.14f, tvY + tvH * 0.22f), Size(tvW * 0.5f, tvH * 0.14f), CornerRadius(4.dp.toPx()))
        drawRoundRect(c.neonB.copy(alpha = glow * 0.45f), Offset(tvX + tvW * 0.14f, tvY + tvH * 0.46f), Size(tvW * 0.72f, tvH * 0.12f), CornerRadius(4.dp.toPx()))
        drawRoundRect(c.neonA.copy(alpha = glow * 0.45f), Offset(tvX + tvW * 0.14f, tvY + tvH * 0.66f), Size(tvW * 0.36f, tvH * 0.12f), CornerRadius(4.dp.toPx()))
        // Phone
        val phW = w * 0.13f; val phH = phW * 1.9f
        val phX = w * 0.08f; val phY = cy - phH / 2
        drawRoundRect(c.key, Offset(phX, phY), Size(phW, phH), CornerRadius(9.dp.toPx()))
        drawRoundRect(c.neonC.copy(alpha = 0.9f), Offset(phX, phY), Size(phW, phH), CornerRadius(9.dp.toPx()), style = Stroke(2.dp.toPx()))
        // Waves from phone to TV
        val from = Offset(phX + phW, cy)
        val span = tvX - from.x
        for (i in 0 until 3) {
            val q = (phase + i / 3f) % 1f
            val r = span * (0.15f + 0.85f * q)
            drawArc(
                Brush.sweepGradient(listOf(c.neonC, c.neonA, c.neonB, c.neonC), from),
                -38f, 76f, false, Offset(from.x - r, cy - r), Size(r * 2, r * 2),
                style = Stroke(3.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round),
                alpha = (1f - q) * (if (live) 1f else 0.6f),
            )
        }
    }
}

/** Big call-to-action at the bottom of the remote: opens casting / screen mirroring. */
@Composable
fun MirrorCta(live: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val c = Remo.colors
    val actions = LocalActions.current
    val shape = RoundedCornerShape(26.dp)
    val interaction = androidx.compose.runtime.remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by androidx.compose.animation.core.animateFloatAsState(if (pressed) 0.97f else 1f, spring(dampingRatio = 0.5f, stiffness = 600f), label = "mc")
    val breath by rememberBreath(2400)
    val reduce = LocalReduceMotion.current
    val inf = rememberInfiniteTransition(label = "mcta")
    val p by inf.animateFloat(0f, 1f, infiniteRepeatable(tween(if (live) 1200 else 2200, easing = LinearEasing), RepeatMode.Restart), label = "w")
    val shift by inf.animateFloat(0f, 1f, infiniteRepeatable(tween(4200, easing = LinearEasing), RepeatMode.Reverse), label = "g")
    val w = if (reduce) 0.4f else p
    val g = if (reduce) 0.5f else shift
    Row(
        modifier.fillMaxWidth().heightIn(min = 92.dp)
            .graphicsScale(scale)
            .neonGlow(c.neonB, 22.dp, 26.dp, if (c.dark) 0.35f + 0.3f * breath + (if (pressed) 0.3f else 0f) else 0f)
            .then(if (!c.dark) Modifier.softShadow(shape, 4.dp) else Modifier)
            .clip(shape)
            .background(Brush.linearGradient(listOf(c.neonA, c.neonB, c.neonC), start = Offset(-400f + 500f * g, 0f), end = Offset(600f + 700f * g, 300f)))
            .clickable(interactionSource = interaction, indication = null, role = androidx.compose.ui.semantics.Role.Button) { actions.haptic(Haptic.TAP); onClick() }
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Canvas(Modifier.size(width = 64.dp, height = 56.dp)) {
            val white = Color.White
            val phW = 16.dp.toPx(); val phH = 28.dp.toPx()
            val phY = size.height / 2 - phH / 2
            drawRoundRect(white, Offset(0f, phY), Size(phW, phH), CornerRadius(4.dp.toPx()), style = Stroke(2.dp.toPx()))
            val o = Offset(phW, size.height / 2)
            for (i in 0 until 3) {
                val q = (w + i / 3f) % 1f
                val r = 8.dp.toPx() + q * 30.dp.toPx()
                drawArc(white.copy(alpha = (1f - q) * 0.95f), -40f, 80f, false, Offset(o.x - r, o.y - r), Size(r * 2, r * 2), style = Stroke(2.5f.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round))
            }
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(tr("Повтор экрана на ТВ"), style = Remo.type.title.copy(fontSize = 18.sp), color = Color.White, maxLines = 2)
            if (live) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
                    Box(Modifier.size(8.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.5f + 0.5f * breath)))
                    Spacer(Modifier.width(6.dp))
                    Text(tr("В эфире"), style = Remo.type.label, color = Color.White)
                }
            } else {
                Text(tr("Фото, видео и весь экран телефона"), style = Remo.type.small, color = Color.White.copy(alpha = 0.88f), modifier = Modifier.padding(top = 2.dp))
            }
        }
        Box(Modifier.size(36.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.22f)), contentAlignment = Alignment.Center) {
            Icon(RemoIcons.ChevronRight, null, Modifier.size(20.dp), tint = Color.White)
        }
    }
}

/** Secondary call-to-action under the mirror button: the features page, with a travelling neon edge. */
@Composable
fun DiscoverCta(modifier: Modifier = Modifier, onClick: () -> Unit) {
    val c = Remo.colors
    val actions = LocalActions.current
    val shape = RoundedCornerShape(22.dp)
    val reduce = LocalReduceMotion.current
    val inf = rememberInfiniteTransition(label = "dcta")
    val a by inf.animateFloat(0f, 6.2832f, infiniteRepeatable(tween(5000, easing = LinearEasing), RepeatMode.Restart), label = "a")
    val ang = if (reduce) 0.8f else a
    Row(
        modifier.fillMaxWidth().heightIn(min = 70.dp)
            .softShadow(shape)
            .clip(shape)
            .background(c.surface)
            .drawWithContent {
                drawContent()
                val cx = size.width / 2; val cy = size.height / 2
                val dx = kotlin.math.cos(ang) * size.width / 2; val dy = kotlin.math.sin(ang) * size.height / 2
                val r = 22.dp.toPx(); val sw = 1.8f.dp.toPx()
                drawRoundRect(
                    Brush.linearGradient(listOf(c.neonA, c.neonB.copy(alpha = 0.15f), c.neonC), start = Offset(cx - dx, cy - dy), end = Offset(cx + dx, cy + dy)),
                    Offset(sw / 2, sw / 2), Size(size.width - sw, size.height - sw), CornerRadius(r), style = Stroke(sw),
                )
            }
            .clickable(role = androidx.compose.ui.semantics.Role.Button) { actions.haptic(Haptic.TAP); onClick() }
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(44.dp).neonGlow(c.neonB, 10.dp, 14.dp, if (c.dark) 0.45f else 0f)
                .clip(RoundedCornerShape(14.dp)).background(Brush.linearGradient(listOf(c.neonB, c.neonA))),
            contentAlignment = Alignment.Center,
        ) {
            Icon(RemoIcons.Sparkle, null, Modifier.size(24.dp).rotateDeg(if (reduce) 0f else ang * 57.3f / 8f), tint = Color.White)
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(tr("Что умеет Remo"), style = Remo.type.bodyStrong.copy(fontSize = 16.sp), color = c.ink)
            Text(tr("Возможности, жесты и все подсказки"), style = Remo.type.small, color = c.muted)
        }
        Icon(RemoIcons.ChevronRight, null, Modifier.size(18.dp), tint = c.muted)
    }
}

private fun Modifier.graphicsScale(s: Float): Modifier = this.then(Modifier.graphicsLayer { scaleX = s; scaleY = s })
private fun Modifier.rotateDeg(d: Float): Modifier = this.then(Modifier.graphicsLayer { rotationZ = d })
