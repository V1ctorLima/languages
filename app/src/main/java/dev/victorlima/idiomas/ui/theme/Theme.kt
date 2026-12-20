package dev.victorlima.idiomas.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import dev.victorlima.idiomas.R
import dev.victorlima.idiomas.data.Lang

object Palette {
    val Cream = Color(0xFFFAF9F5)
    val Sand = Color(0xFFF0EEE6)
    val Line = Color(0xFFE8E6DC)
    val Ink = Color(0xFF141413)
    val Muted = Color(0xFF6B6A65)
    val Faint = Color(0xFFA4A39C)
    val Clay = Color(0xFFD97757)
    val ClayDeep = Color(0xFFC6613F)
    val German = Color(0xFFB0141F)
    val GermanSoft = Color(0xFFFDF0F1)
    val English = Color(0xFF1D3FBF)
    val EnglishSoft = Color(0xFFEEF1FC)
    val Ok = Color(0xFF127A3B)
    val OkSoft = Color(0xFFE7F4EC)
    val Bad = Color(0xFFB3261E)
    val BadSoft = Color(0xFFFCEEEE)
    val Warn = Color(0xFF9A6700)
    val WarnSoft = Color(0xFFFFF5DB)
}

fun Lang.color(): Color = if (this == Lang.DE) Palette.German else Palette.English
fun Lang.soft(): Color = if (this == Lang.DE) Palette.GermanSoft else Palette.EnglishSoft

private fun inter(weight: Int) = Font(
    R.font.inter,
    weight = FontWeight(weight),
    variationSettings = FontVariation.Settings(FontVariation.weight(weight)),
)

private fun serif(weight: Int) = Font(
    R.font.source_serif,
    weight = FontWeight(weight),
    variationSettings = FontVariation.Settings(FontVariation.weight(weight)),
)

val Inter = FontFamily(inter(400), inter(500), inter(600), inter(700))
val Serif = FontFamily(serif(400), serif(600))

/** Estilo de leitura: serifado, confortável, como os textos longos do app do Claude. */
val ReadingStyle = TextStyle(fontFamily = Serif, fontSize = 18.sp, lineHeight = 28.sp, color = Palette.Ink)

private val AppTypography = Typography().let { t ->
    Typography(
        displaySmall = t.displaySmall.copy(fontFamily = Inter, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.5).sp),
        headlineLarge = t.headlineLarge.copy(fontFamily = Inter, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.4).sp),
        headlineMedium = t.headlineMedium.copy(fontFamily = Inter, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.3).sp),
        headlineSmall = t.headlineSmall.copy(fontFamily = Inter, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.2).sp),
        titleLarge = t.titleLarge.copy(fontFamily = Inter, fontWeight = FontWeight.SemiBold),
        titleMedium = t.titleMedium.copy(fontFamily = Inter, fontWeight = FontWeight.SemiBold),
        titleSmall = t.titleSmall.copy(fontFamily = Inter, fontWeight = FontWeight.SemiBold),
        bodyLarge = t.bodyLarge.copy(fontFamily = Inter),
        bodyMedium = t.bodyMedium.copy(fontFamily = Inter),
        bodySmall = t.bodySmall.copy(fontFamily = Inter),
        labelLarge = t.labelLarge.copy(fontFamily = Inter, fontWeight = FontWeight.SemiBold),
        labelMedium = t.labelMedium.copy(fontFamily = Inter, fontWeight = FontWeight.SemiBold),
        labelSmall = t.labelSmall.copy(fontFamily = Inter, fontWeight = FontWeight.SemiBold),
    )
}

private val Colors = lightColorScheme(
    primary = Palette.Ink,
    onPrimary = Color.White,
    primaryContainer = Palette.Sand,
    onPrimaryContainer = Palette.Ink,
    secondary = Palette.Clay,
    onSecondary = Color.White,
    secondaryContainer = Palette.Sand,
    onSecondaryContainer = Palette.Ink,
    tertiary = Palette.ClayDeep,
    background = Palette.Cream,
    onBackground = Palette.Ink,
    surface = Palette.Cream,
    onSurface = Palette.Ink,
    surfaceVariant = Palette.Sand,
    onSurfaceVariant = Palette.Muted,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color.White,
    surfaceContainer = Color.White,
    surfaceContainerHigh = Palette.Sand,
    surfaceContainerHighest = Palette.Line,
    outline = Palette.Line,
    outlineVariant = Palette.Line,
    error = Palette.Bad,
)

@Composable
fun IdiomasTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = Colors, typography = AppTypography, content = content)
}
