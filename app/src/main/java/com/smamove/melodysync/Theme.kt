package com.smamove.melodysync

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

val ChangaOneFontFamily = FontFamily(
    Font(R.font.changa_one_regular, FontWeight.Normal),
    Font(R.font.changa_one_regular, FontWeight.Bold)
)

@OptIn(ExperimentalTextApi::class)
val PlusJakartaFontFamily = FontFamily(
    Font(
        resId = R.font.plus_jakarta_sans,
        weight = FontWeight.Normal,
        variationSettings = FontVariation.Settings(FontVariation.weight(400))
    ),
    Font(
        resId = R.font.plus_jakarta_sans,
        weight = FontWeight.Medium,
        variationSettings = FontVariation.Settings(FontVariation.weight(500))
    ),
    Font(
        resId = R.font.plus_jakarta_sans,
        weight = FontWeight.SemiBold,
        variationSettings = FontVariation.Settings(FontVariation.weight(600))
    ),
    Font(
        resId = R.font.plus_jakarta_sans,
        weight = FontWeight.Bold,
        variationSettings = FontVariation.Settings(FontVariation.weight(700))
    ),
    Font(
        resId = R.font.plus_jakarta_sans,
        weight = FontWeight.ExtraBold,
        variationSettings = FontVariation.Settings(FontVariation.weight(800))
    )
)

@Immutable
data class MelodySyncColors(
    val isDark: Boolean,
    val canvas: Color,
    val surfaceGlass: Color,
    val surfaceElevated: Color,
    val innerWell: Color,
    val innerWellPressed: Color,
    val borderSpecular: Color,
    val borderTopHighlight: Color,
    val borderHairline: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val amber: Color,
    val copperAmber: Color,
    val amberSoft: Color,
    val emerald: Color,
    val terracotta: Color,
    val ctaBg: Color,
    val ctaText: Color
)

val DarkMelodySyncColors = MelodySyncColors(
    isDark = true,
    canvas = Color(0xFF09090B),
    surfaceGlass = Color(0x6B18181C),
    surfaceElevated = Color(0x7A18181C),
    innerWell = Color.White.copy(alpha = 0.04f),
    innerWellPressed = Color.White.copy(alpha = 0.10f),
    borderSpecular = Color.White.copy(alpha = 0.11f),
    borderTopHighlight = Color.White.copy(alpha = 0.18f),
    borderHairline = Color.White.copy(alpha = 0.09f),
    textPrimary = Color(0xFFFAFAFA),
    textSecondary = Color(0xFFA1A1AA),
    textMuted = Color(0xFF71717A),
    amber = Color(0xFFF59E0B),
    copperAmber = Color(0xFFE89B3C),
    amberSoft = Color(0x24F59E0B),
    emerald = Color(0xFF38C78E),
    terracotta = Color(0xFFE06D53),
    ctaBg = Color(0xFFFAFAFA),
    ctaText = Color(0xFF09090B)
)

val LightMelodySyncColors = MelodySyncColors(
    isDark = false,
    canvas = Color(0xFFF8F6F1),
    surfaceGlass = Color.White.copy(alpha = 0.72f),
    surfaceElevated = Color.White.copy(alpha = 0.78f),
    innerWell = Color.White.copy(alpha = 0.65f),
    innerWellPressed = Color.White.copy(alpha = 0.92f),
    borderSpecular = Color.White.copy(alpha = 0.95f),
    borderTopHighlight = Color.White.copy(alpha = 0.98f),
    borderHairline = Color(0xFF0F172A).copy(alpha = 0.09f),
    textPrimary = Color(0xFF111827),
    textSecondary = Color(0xFF4B5563),
    textMuted = Color(0xFF6B7280),
    amber = Color(0xFFF59E0B),
    copperAmber = Color(0xFFE89B3C),
    amberSoft = Color(0xFFFFF3D6),
    emerald = Color(0xFF10B981),
    terracotta = Color(0xFFE06D53),
    ctaBg = Color(0xFF14171F),
    ctaText = Color(0xFFFFFFFF)
)

val LocalMelodySyncColors = staticCompositionLocalOf { DarkMelodySyncColors }
val LocalIsDarkTheme = staticCompositionLocalOf { true }

private val MelodySyncTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = ChangaOneFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 44.sp,
        lineHeight = 48.sp
    ),
    headlineMedium = TextStyle(
        fontFamily = PlusJakartaFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
        lineHeight = 30.sp
    ),
    titleLarge = TextStyle(
        fontFamily = PlusJakartaFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 20.sp,
        lineHeight = 26.sp
    ),
    titleMedium = TextStyle(
        fontFamily = PlusJakartaFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = PlusJakartaFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = PlusJakartaFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    labelMedium = TextStyle(
        fontFamily = PlusJakartaFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 12.sp,
        lineHeight = 16.sp
    ),
    labelSmall = TextStyle(
        fontFamily = PlusJakartaFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 10.sp,
        lineHeight = 14.sp
    )
)

@Composable
fun MelodySyncTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val msColors = if (darkTheme) DarkMelodySyncColors else LightMelodySyncColors
    val materialColors = if (darkTheme) {
        darkColorScheme(
            primary = msColors.amber,
            onPrimary = Color(0xFF09090B),
            secondary = msColors.emerald,
            background = msColors.canvas,
            onBackground = msColors.textPrimary,
            surface = Color(0xFF18181C),
            onSurface = msColors.textPrimary,
            error = msColors.terracotta
        )
    } else {
        lightColorScheme(
            primary = msColors.amber,
            onPrimary = Color(0xFF09090B),
            secondary = msColors.emerald,
            background = msColors.canvas,
            onBackground = msColors.textPrimary,
            surface = Color(0xFFFFFFFF),
            onSurface = msColors.textPrimary,
            error = msColors.terracotta
        )
    }

    CompositionLocalProvider(
        LocalMelodySyncColors provides msColors,
        LocalIsDarkTheme provides darkTheme
    ) {
        MaterialTheme(
            colorScheme = materialColors,
            typography = MelodySyncTypography,
            content = content
        )
    }
}
