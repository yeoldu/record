// DIA — тема для Jetpack Compose. Сгенерировано из tokens.json, руками не правь.
// 1. Положи шрифты в app/src/main/res/font/: manrope_regular.ttf, manrope_medium.ttf,
//    manrope_semibold.ttf, manrope_bold.ttf, jetbrains_mono_medium.ttf (скачай с fonts.google.com).
// 2. Поменяй package и импорт R на свои.
// 3. Оберни приложение: DiaTheme { ... }; цвета DIA: DiaTheme.colors.accent, текст: DiaTheme.type.body.
package com.dia.record.ui.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.dia.record.R

@Immutable
data class DiaColors(
    val bg: Color,
    val surface: Color,
    val surfaceRaised: Color,
    val border: Color,
    val borderStrong: Color,
    val text: Color,
    val textMuted: Color,
    val textSubtle: Color,
    val accent: Color,
    val accentHover: Color,
    val onAccent: Color,
    val accentSoft: Color,
    val focus: Color,
    val success: Color,
    val successSoft: Color,
    val warning: Color,
    val warningSoft: Color,
    val danger: Color,
    val dangerSoft: Color,
    val onDanger: Color,
    val info: Color,
    val infoSoft: Color,
    val overlay: Color,
)

val DiaDark = DiaColors(
    bg = Color(0xFF0B1117),
    surface = Color(0xFF121B24),
    surfaceRaised = Color(0xFF19242F),
    border = Color(0xFF24323F),
    borderStrong = Color(0xFF5A6F85),
    text = Color(0xFFE6EDF3),
    textMuted = Color(0xFF9AABBC),
    textSubtle = Color(0xFF7D8FA1),
    accent = Color(0xFF2DD4BF),
    accentHover = Color(0xFF5EEAD4),
    onAccent = Color(0xFF042F2E),
    accentSoft = Color(0x242DD4BF),
    focus = Color(0xFF5EEAD4),
    success = Color(0xFF4ADE80),
    successSoft = Color(0x244ADE80),
    warning = Color(0xFFFBBF24),
    warningSoft = Color(0x24FBBF24),
    danger = Color(0xFFF87171),
    dangerSoft = Color(0x24F87171),
    onDanger = Color(0xFF2B0B0B),
    info = Color(0xFF60A5FA),
    infoSoft = Color(0x2460A5FA),
    overlay = Color(0xB802060A),
)

val DiaLight = DiaColors(
    bg = Color(0xFFEEF2F6),
    surface = Color(0xFFFFFFFF),
    surfaceRaised = Color(0xFFF6F8FB),
    border = Color(0xFFD8E0E8),
    borderStrong = Color(0xFF7F90A2),
    text = Color(0xFF0F1923),
    textMuted = Color(0xFF475569),
    textSubtle = Color(0xFF5B6B7F),
    accent = Color(0xFF0F766E),
    accentHover = Color(0xFF115E59),
    onAccent = Color(0xFFFFFFFF),
    accentSoft = Color(0x1A0F766E),
    focus = Color(0xFF0D9488),
    success = Color(0xFF15803D),
    successSoft = Color(0x1A15803D),
    warning = Color(0xFFB45309),
    warningSoft = Color(0x1AB45309),
    danger = Color(0xFFB91C1C),
    dangerSoft = Color(0x1AB91C1C),
    onDanger = Color(0xFFFFFFFF),
    info = Color(0xFF1D4ED8),
    infoSoft = Color(0x1A1D4ED8),
    overlay = Color(0x730F1923),
)

val Manrope = FontFamily(
    Font(R.font.manrope_regular, FontWeight.W400),
    Font(R.font.manrope_medium, FontWeight.W500),
    Font(R.font.manrope_semibold, FontWeight.W600),
    Font(R.font.manrope_bold, FontWeight.W700),
)
val JetBrainsMono = FontFamily(Font(R.font.jetbrains_mono_medium, FontWeight.W500))

object DiaType {
    val display = TextStyle(fontFamily = Manrope, fontSize = 40.sp, lineHeight = 48.sp, fontWeight = FontWeight.W700, letterSpacing = (-0.02).em)
    val h1 = TextStyle(fontFamily = Manrope, fontSize = 32.sp, lineHeight = 40.sp, fontWeight = FontWeight.W700, letterSpacing = (-0.015).em)
    val h2 = TextStyle(fontFamily = Manrope, fontSize = 24.sp, lineHeight = 32.sp, fontWeight = FontWeight.W600, letterSpacing = (-0.01).em)
    val h3 = TextStyle(fontFamily = Manrope, fontSize = 18.sp, lineHeight = 26.sp, fontWeight = FontWeight.W600, letterSpacing = 0.sp)
    val body = TextStyle(fontFamily = Manrope, fontSize = 15.sp, lineHeight = 24.sp, fontWeight = FontWeight.W400, letterSpacing = 0.sp)
    val bodySm = TextStyle(fontFamily = Manrope, fontSize = 13.sp, lineHeight = 20.sp, fontWeight = FontWeight.W400, letterSpacing = 0.sp)
    val label = TextStyle(fontFamily = Manrope, fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight.W600, letterSpacing = 0.sp)
    val caption = TextStyle(fontFamily = Manrope, fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.W500, letterSpacing = (0.01).em)
    val mono = TextStyle(fontFamily = JetBrainsMono, fontSize = 13.sp, lineHeight = 20.sp, fontWeight = FontWeight.W500, letterSpacing = 0.sp)
}

object DiaSpace {
    val s1 = 4.dp
    val s2 = 8.dp
    val s3 = 12.dp
    val s4 = 16.dp
    val s5 = 20.dp
    val s6 = 24.dp
    val s8 = 32.dp
    val s12 = 48.dp
    val s16 = 64.dp
}

object DiaSize {
    val sm = 32.dp
    val md = 40.dp
    val lg = 48.dp
}

object DiaRadius {
    val sm = 6.dp
    val md = 8.dp
    val lg = 12.dp
    val xl = 16.dp
}

/** Движение: длительности в миллисекундах и кривые. Пример: tween(DiaMotion.ENTER, easing = DiaMotion.EaseOut) */
object DiaMotion {
    const val FAST = 120     // нажатие
    const val BASE = 150     // цвет, фон, ползунок
    const val ENTER = 200    // появление
    const val EXIT = 150     // исчезание
    const val STAGGER = 40   // шаг при появлении по очереди
    val EaseStandard = CubicBezierEasing(0.2f, 0f, 0f, 1f)
    val EaseOut = CubicBezierEasing(0f, 0f, 0.2f, 1f)
    val EaseIn = CubicBezierEasing(0.4f, 0f, 1f, 1f)
}

private val LocalDiaColors = staticCompositionLocalOf { DiaDark }

object DiaTheme {
    val colors: DiaColors
        @Composable @ReadOnlyComposable get() = LocalDiaColors.current
    val type = DiaType
}

@Composable
fun DiaTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    val c = if (darkTheme) DiaDark else DiaLight
    val scheme = if (darkTheme) darkColorScheme(
        primary = c.accent, onPrimary = c.onAccent, primaryContainer = c.accentSoft, onPrimaryContainer = c.accent,
        background = c.bg, onBackground = c.text, surface = c.surface, onSurface = c.text,
        surfaceVariant = c.surfaceRaised, onSurfaceVariant = c.textMuted,
        surfaceContainer = c.surface, surfaceContainerHigh = c.surfaceRaised,
        outline = c.borderStrong, outlineVariant = c.border, error = c.danger, onError = c.onDanger, scrim = c.overlay,
    ) else lightColorScheme(
        primary = c.accent, onPrimary = c.onAccent, primaryContainer = c.accentSoft, onPrimaryContainer = c.accent,
        background = c.bg, onBackground = c.text, surface = c.surface, onSurface = c.text,
        surfaceVariant = c.surfaceRaised, onSurfaceVariant = c.textMuted,
        surfaceContainer = c.surface, surfaceContainerHigh = c.surfaceRaised,
        outline = c.borderStrong, outlineVariant = c.border, error = c.danger, onError = c.onDanger, scrim = c.overlay,
    )
    val typography = Typography(
        displaySmall = DiaType.display, headlineLarge = DiaType.h1, headlineSmall = DiaType.h2,
        titleMedium = DiaType.h3, bodyLarge = DiaType.body, bodyMedium = DiaType.bodySm,
        labelLarge = DiaType.label, labelSmall = DiaType.caption,
    )
    val shapes = Shapes(
        small = RoundedCornerShape(DiaRadius.md), medium = RoundedCornerShape(DiaRadius.lg),
        large = RoundedCornerShape(DiaRadius.xl),
    )
    CompositionLocalProvider(LocalDiaColors provides c) {
        MaterialTheme(colorScheme = scheme, typography = typography, shapes = shapes, content = content)
    }
}
