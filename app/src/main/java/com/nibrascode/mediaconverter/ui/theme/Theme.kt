package com.nibrascode.mediaconverter.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nibrascode.mediaconverter.domain.ThemeMode

private val Teal = Color(0xFF0E9F9A)
private val TealLight = Color(0xFF3FD0C9)
private val Navy = Color(0xFF0E1B2C)

private val LightColors = lightColorScheme(
    primary = Teal,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFCDF3F0),
    onPrimaryContainer = Color(0xFF00302E),
    secondary = Color(0xFF4F5BD5),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE1E3FF),
    onSecondaryContainer = Color(0xFF151C5E),
    tertiary = Color(0xFFD9822B),
    tertiaryContainer = Color(0xFFFFE6CC),
    onTertiaryContainer = Color(0xFF4A2600),
    background = Color(0xFFF6F8FB),
    onBackground = Navy,
    surface = Color(0xFFF6F8FB),
    onSurface = Navy,
    surfaceVariant = Color(0xFFE6EBF1),
    onSurfaceVariant = Color(0xFF4A5566),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFFFFFFF),
    surfaceContainer = Color(0xFFEEF2F6),
    surfaceContainerHigh = Color(0xFFE8EDF2),
    outline = Color(0xFF8592A3),
    outlineVariant = Color(0xFFD5DCE5),
    error = Color(0xFFC62828),
    errorContainer = Color(0xFFFDE2E2),
    onErrorContainer = Color(0xFF5F0B0B),
)

private val DarkColors = darkColorScheme(
    primary = TealLight,
    onPrimary = Color(0xFF00302E),
    primaryContainer = Color(0xFF0F4A48),
    onPrimaryContainer = Color(0xFFBFF3EF),
    secondary = Color(0xFFAAB2FF),
    onSecondary = Color(0xFF1B2270),
    secondaryContainer = Color(0xFF2E3680),
    onSecondaryContainer = Color(0xFFE1E3FF),
    tertiary = Color(0xFFFFB873),
    tertiaryContainer = Color(0xFF5A3305),
    onTertiaryContainer = Color(0xFFFFE6CC),
    background = Color(0xFF0B1220),
    onBackground = Color(0xFFE5EAF1),
    surface = Color(0xFF0B1220),
    onSurface = Color(0xFFE5EAF1),
    surfaceVariant = Color(0xFF1C2636),
    onSurfaceVariant = Color(0xFFA9B4C4),
    surfaceContainerLowest = Color(0xFF070C16),
    surfaceContainerLow = Color(0xFF111A2A),
    surfaceContainer = Color(0xFF152033),
    surfaceContainerHigh = Color(0xFF1B273B),
    outline = Color(0xFF6B788B),
    outlineVariant = Color(0xFF263246),
    error = Color(0xFFFF8A80),
    errorContainer = Color(0xFF5F1A1A),
    onErrorContainer = Color(0xFFFFDAD6),
)

private val AppTypography = Typography().let { t ->
    t.copy(
        headlineMedium = t.headlineMedium.copy(fontWeight = FontWeight.SemiBold, letterSpacing = (-0.3).sp),
        headlineSmall = t.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
        titleLarge = t.titleLarge.copy(fontWeight = FontWeight.SemiBold),
        titleMedium = t.titleMedium.copy(fontWeight = FontWeight.SemiBold),
        labelLarge = t.labelLarge.copy(fontWeight = FontWeight.SemiBold),
    )
}

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

/** Accent colors for each tool card. */
@Immutable
data class ToolAccents(val video: Color, val image: Color, val convert: Color, val resize: Color, val pdf: Color, val recent: Color)

val LocalToolAccents = staticCompositionLocalOf {
    ToolAccents(Teal, Color(0xFF4F5BD5), Color(0xFF8E5BD8), Color(0xFFD9822B), Color(0xFFD64560), Color(0xFF4A7BD0))
}

@Composable
fun NibrasTheme(mode: ThemeMode, content: @Composable () -> Unit) {
    val dark = when (mode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val accents = if (dark) {
        ToolAccents(TealLight, Color(0xFF8C96FF), Color(0xFFC39BFF), Color(0xFFFFB873), Color(0xFFFF8FA3), Color(0xFF8FB5FF))
    } else {
        ToolAccents(Teal, Color(0xFF4F5BD5), Color(0xFF8E5BD8), Color(0xFFD9822B), Color(0xFFD64560), Color(0xFF3F6FC6))
    }
    androidx.compose.runtime.CompositionLocalProvider(LocalToolAccents provides accents) {
        MaterialTheme(
            colorScheme = if (dark) DarkColors else LightColors,
            typography = AppTypography,
            shapes = AppShapes,
            content = content,
        )
    }
}
