package app.remo.tv.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.remo.tv.ui.components.LocalActions
import app.remo.tv.ui.components.PrimaryButton
import app.remo.tv.ui.components.PulseRings
import app.remo.tv.ui.components.TopBar
import app.remo.tv.ui.components.keyEdge
import app.remo.tv.ui.components.neonGlow
import app.remo.tv.ui.components.rememberBreath
import app.remo.tv.ui.components.softShadow
import app.remo.tv.ui.components.staggerIn
import app.remo.tv.ui.theme.Remo
import app.remo.tv.ui.theme.RemoIcons
import app.remo.tv.util.Haptic
import app.remo.tv.util.I18n
import app.remo.tv.util.tr

/** Language picker: shown on first launch, and from Settings. Texts switch live as you tap. */
@Composable
fun LanguageScreen(current: String, onBack: (() -> Unit)?, onPreview: (String) -> Unit, onConfirm: (String) -> Unit) {
    val c = Remo.colors
    val actions = LocalActions.current
    var sel by remember { mutableStateOf(current) }
    key(sel) {
        Column(Modifier.fillMaxSize().padding(horizontal = 18.dp).padding(top = 4.dp, bottom = 14.dp)) {
            if (onBack != null) TopBar(tr("Язык"), onBack) else Spacer(Modifier.height(24.dp))
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                if (onBack == null) {
                    Box(Modifier.fillMaxWidth().padding(vertical = 18.dp).staggerIn(0), contentAlignment = Alignment.Center) {
                        val breath by rememberBreath(2800)
                        PulseRings(c.neonA, Modifier.requiredSize(150.dp), rings = 3, periodMs = 3200)
                        Box(
                            Modifier.size(84.dp)
                                .neonGlow(c.neonA, 22.dp, null, if (c.dark) 0.45f + 0.35f * breath else 0f)
                                .clip(CircleShape)
                                .background(Brush.linearGradient(listOf(c.neonA, c.neonB))),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(RemoIcons.Globe, null, Modifier.size(42.dp), tint = Color.White)
                        }
                    }
                    Text(
                        tr("Выберите язык"), style = Remo.type.display, color = c.ink, textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().staggerIn(1),
                    )
                    Text(
                        tr("Его можно сменить в любой момент в настройках."), style = Remo.type.body, color = c.muted, textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 18.dp).staggerIn(2),
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    I18n.languages.forEachIndexed { i, l ->
                        LanguageRow(l.native, l.english, l.code == sel, Modifier.staggerIn(3 + i)) {
                            if (l.code != sel) {
                                actions.haptic(Haptic.TAP)
                                onPreview(l.code)
                                sel = l.code
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            PrimaryButton(tr("Продолжить")) { actions.haptic(Haptic.OK); onConfirm(sel) }
        }
    }
}

@Composable
private fun LanguageRow(native: String, english: String, on: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val c = Remo.colors
    val shape = RoundedCornerShape(18.dp)
    val bg by animateColorAsState(if (on) lerp(c.surface, c.accent, if (c.dark) 0.16f else 0.08f) else c.surface, tween(220), label = "lb")
    val lit by animateFloatAsState(if (on) 1f else 0f, tween(300), label = "ll")
    val check by animateFloatAsState(if (on) 1f else 0f, spring(dampingRatio = 0.45f, stiffness = 600f), label = "lc")
    Row(
        modifier.fillMaxWidth().heightIn(min = 60.dp)
            .then(if (c.dark) Modifier.neonGlow(c.accent, 14.dp, 18.dp, 0.4f * lit) else Modifier.softShadow(shape))
            .clip(shape).background(bg).keyEdge(shape)
            .then(if (lit > 0.01f) Modifier.border(1.5.dp, c.accent.copy(alpha = 0.8f * lit), shape) else Modifier)
            .clickable(role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(native, style = Remo.type.bodyStrong, color = c.ink)
            if (english != native) Text(english, style = Remo.type.label, color = c.muted)
        }
        Box(
            Modifier.size(26.dp).clip(CircleShape)
                .background(lerp(Color.Transparent, c.accent, check.coerceIn(0f, 1f)))
                .border(2.dp, lerp(c.line, c.accent, lit), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(RemoIcons.Check, null, Modifier.size(16.dp).scale(check), tint = Color.White)
        }
    }
}
