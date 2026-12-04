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

private val EchoLightColorScheme = lightColorScheme(
    primary = EchoPrimary,
    onPrimary = Color.White,
    primaryContainer = EchoPrimarySoft,
    onPrimaryContainer = EchoPrimaryDeep,
    secondary = Color(0xFF5D567E),
    onSecondary = Color.White,
    secondaryContainer = EchoSurfaceTinted,
    onSecondaryContainer = EchoInk,
    tertiary = ActiveTeal,
    onTertiary = Color.White,
    tertiaryContainer = ActiveTealContainer,
    onTertiaryContainer = Color(0xFF053D34),
    error = AlertRed,
    onError = Color.White,
    errorContainer = AlertRedContainer,
    onErrorContainer = Color(0xFF690915),
    background = EchoCanvasLight,
    onBackground = EchoInk,
    surface = EchoSurfaceWhite,
    onSurface = EchoInk,
    surfaceVariant = EchoSurfaceTinted,
    onSurfaceVariant = EchoTextSecondary,
    outline = EchoBorderSubtle,
    outlineVariant = EchoSurfaceMuted,
    surfaceContainerLowest = EchoSurfaceWhite,
    surfaceContainerLow = Color(0xFFFCFBFF),
    surfaceContainer = EchoSurfaceWhite,
    surfaceContainerHigh = EchoSurfaceTinted,
    surfaceContainerHighest = EchoSurfaceMuted
)

private val EchoDarkColorScheme = darkColorScheme(
    primary = DarkPrimary,
    onPrimary = DarkOnPrimary,
    primaryContainer = DarkPrimaryContainer,
    onPrimaryContainer = DarkOnPrimaryContainer,
    secondary = Color(0xFFC4BBE8),
    onSecondary = Color(0xFF28204B),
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
    outlineVariant = Color(0xFF28263C),
    surfaceContainerLowest = DarkBackground,
    surfaceContainerLow = DarkSurface,
    surfaceContainer = DarkSurface,
    surfaceContainerHigh = DarkSurfaceVariant,
    surfaceContainerHighest = Color(0xFF2B2940)
)

val EchoShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp)
)

@Composable
fun SoundAwareTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    isArabic: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) EchoDarkColorScheme else EchoLightColorScheme
    val typography = if (isArabic) EchoArabicTypography else EchoEnglishTypography

    MaterialTheme(
        colorScheme = colorScheme,
        typography = typography,
        shapes = EchoShapes,
        content = content
    )
}
