package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val LightColorScheme = lightColorScheme(
    primary = BrandPurple,
    onPrimary = Color.White,
    primaryContainer = BrandPurpleSoft,
    onPrimaryContainer = BrandPurpleDeep,
    secondary = Color(0xFF645599),
    onSecondary = Color.White,
    secondaryContainer = SurfaceLavenderSubtle,
    onSecondaryContainer = TextPrimaryInk,
    tertiary = ActiveTeal,
    onTertiary = Color.White,
    tertiaryContainer = ActiveTealContainer,
    onTertiaryContainer = Color(0xFF064239),
    error = AlertRed,
    onError = Color.White,
    errorContainer = AlertRedContainer,
    onErrorContainer = Color(0xFF6B0A16),
    background = LavenderBackground,
    onBackground = TextPrimaryInk,
    surface = SurfaceWhite,
    onSurface = TextPrimaryInk,
    surfaceVariant = SurfaceLavenderSubtle,
    onSurfaceVariant = TextSecondaryMuted,
    outline = CardBorderLavender,
    outlineVariant = SurfaceLavenderMuted,
    surfaceContainerLowest = SurfaceWhite,
    surfaceContainerLow = Color(0xFFFCFBFF),
    surfaceContainer = SurfaceWhite,
    surfaceContainerHigh = SurfaceLavenderSubtle,
    surfaceContainerHighest = SurfaceLavenderMuted
)

private val DarkColorScheme = darkColorScheme(
    primary = DarkPrimary,
    onPrimary = DarkOnPrimary,
    primaryContainer = DarkPrimaryContainer,
    onPrimaryContainer = DarkOnPrimaryContainer,
    secondary = Color(0xFFC8BCEB),
    onSecondary = Color(0xFF2D2152),
    secondaryContainer = DarkSurfaceVariant,
    onSecondaryContainer = DarkTextPrimary,
    tertiary = Color(0xFF5ADBC5),
    onTertiary = Color(0xFF00382F),
    tertiaryContainer = Color(0xFF005145),
    onTertiaryContainer = Color(0xFFBAFAED),
    error = Color(0xFFFF8A96),
    onError = Color(0xFF670013),
    errorContainer = Color(0xFF8F1226),
    onErrorContainer = Color(0xFFFFDADE),
    background = DarkBackground,
    onBackground = DarkTextPrimary,
    surface = DarkSurface,
    onSurface = DarkTextPrimary,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkTextSecondary,
    outline = DarkOutline,
    outlineVariant = Color(0xFF2B2542),
    surfaceContainerLowest = DarkBackground,
    surfaceContainerLow = DarkSurface,
    surfaceContainer = DarkSurface,
    surfaceContainerHigh = DarkSurfaceVariant,
    surfaceContainerHighest = Color(0xFF2F2A47)
)

val SoundAwareShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun SoundAwareTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = SoundAwareShapes,
        content = content
    )
}
