package app.remo.tv.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import app.remo.tv.R
import app.remo.tv.data.ThemeMode

/** Design tokens from the Remo design system (light / dark). */
@Immutable
data class RemoColors(
    val dark: Boolean,
    val bg: Color,
    val surface: Color,   // s1
    val key: Color,       // s2
    val pressed: Color,   // s3
    val line: Color,
    val ink: Color,
    val muted: Color,
    val accent: Color,
    val accentContainer: Color,
    val ok: Color,
    val error: Color,
    val warn: Color,
    val keyboard: Color,
    /** Hairline that gives keys their edge (inset highlight in dark, outline in light). */
    val keyEdge: Color,
    val irLed: Color = Color(0xFFFF4D6D),
)

val DarkColors = RemoColors(
    dark = true,
    bg = Color(0xFF0D0E12), surface = Color(0xFF16181E), key = Color(0xFF1E2129), pressed = Color(0xFF2B2F3A),
    line = Color(0x14FFFFFF), ink = Color(0xFFF3F4F8), muted = Color(0xFF8D93A4),
    accent = Color(0xFF6585FF), accentContainer = Color(0x2E6585FF),
    ok = Color(0xFF34D69C), error = Color(0xFFFF5D6C), warn = Color(0xFFFFB547),
    keyboard = Color(0xFF1A1C22), keyEdge = Color(0x0DFFFFFF),
)

val LightColors = RemoColors(
    dark = false,
    bg = Color(0xFFF2F3F7), surface = Color(0xFFFFFFFF), key = Color(0xFFFFFFFF), pressed = Color(0xFFE3E6EE),
    line = Color(0x170C101E), ink = Color(0xFF0D1018), muted = Color(0xFF5C6375),
    accent = Color(0xFF2F5BFF), accentContainer = Color(0x1C2F5BFF),
    ok = Color(0xFF0C9F6C), error = Color(0xFFE3364A), warn = Color(0xFFB86E00),
    keyboard = Color(0xFFD9DCE4), keyEdge = Color(0x170A0E1E),
)

val Onest = FontFamily(
    Font(R.font.onest_regular, FontWeight.Normal),
    Font(R.font.onest_medium, FontWeight.Medium),
    Font(R.font.onest_semibold, FontWeight.SemiBold),
    Font(R.font.onest_bold, FontWeight.Bold),
)

@Immutable
data class RemoType(
    val display: TextStyle = TextStyle(fontFamily = Onest, fontWeight = FontWeight.SemiBold, fontSize = 28.sp, lineHeight = 32.sp, letterSpacing = (-0.02).em),
    val title: TextStyle = TextStyle(fontFamily = Onest, fontWeight = FontWeight.SemiBold, fontSize = 18.sp, lineHeight = 24.sp),
    val glyph: TextStyle = TextStyle(fontFamily = Onest, fontWeight = FontWeight.SemiBold, fontSize = 24.sp, lineHeight = 28.sp),
    val body: TextStyle = TextStyle(fontFamily = Onest, fontWeight = FontWeight.Normal, fontSize = 15.sp, lineHeight = 21.sp),
    val bodyStrong: TextStyle = TextStyle(fontFamily = Onest, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, lineHeight = 21.sp),
    val button: TextStyle = TextStyle(fontFamily = Onest, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 20.sp),
    val label: TextStyle = TextStyle(fontFamily = Onest, fontWeight = FontWeight.Medium, fontSize = 12.5.sp, lineHeight = 16.sp),
    val caption: TextStyle = TextStyle(fontFamily = Onest, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, lineHeight = 17.sp),
    val small: TextStyle = TextStyle(fontFamily = Onest, fontWeight = FontWeight.Normal, fontSize = 13.sp, lineHeight = 18.sp),
)

/** "Крупные кнопки" multiplies key sizes by 1.15. */
@Immutable
data class RemoSizes(val scale: Float = 1f) {
    fun key(base: Dp): Dp = base * scale
}

val LocalRemoColors = staticCompositionLocalOf { DarkColors }
val LocalRemoType = staticCompositionLocalOf { RemoType() }
val LocalRemoSizes = staticCompositionLocalOf { RemoSizes() }

object Remo {
    val colors: RemoColors @Composable get() = LocalRemoColors.current
    val type: RemoType @Composable get() = LocalRemoType.current
    val sizes: RemoSizes @Composable get() = LocalRemoSizes.current
}

@Composable
fun isDark(mode: ThemeMode): Boolean = when (mode) {
    ThemeMode.SYSTEM -> isSystemInDarkTheme()
    ThemeMode.LIGHT -> false
    ThemeMode.DARK -> true
}

@Composable
fun RemoTheme(dark: Boolean, bigButtons: Boolean, content: @Composable () -> Unit) {
    val c = if (dark) DarkColors else LightColors
    val m3 = if (dark) {
        darkColorScheme(primary = c.accent, background = c.bg, surface = c.surface, onSurface = c.ink, onBackground = c.ink, error = c.error)
    } else {
        lightColorScheme(primary = c.accent, background = c.bg, surface = c.surface, onSurface = c.ink, onBackground = c.ink, error = c.error)
    }
    CompositionLocalProvider(
        LocalRemoColors provides c,
        LocalRemoType provides RemoType(),
        LocalRemoSizes provides RemoSizes(if (bigButtons) 1.15f else 1f),
    ) {
        MaterialTheme(colorScheme = m3, content = content)
    }
}
