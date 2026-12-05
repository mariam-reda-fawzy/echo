package com.example.ui.theme

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.annotation.StringRes
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.example.R

enum class ThemeMode(@StringRes val labelRes: Int) {
    LIGHT(R.string.theme_mode_light),
    DARK(R.string.theme_mode_dark),
    SYSTEM(R.string.theme_mode_system);

    companion object {
        fun fromName(name: String?): ThemeMode {
            return entries.firstOrNull { it.name == name } ?: SYSTEM
        }
    }
}

@Immutable
data class EchoStatusColors(
    val success: Color,
    val successContainer: Color,
    val onSuccessContainer: Color,
    val warning: Color,
    val warningContainer: Color,
    val onWarningContainer: Color,
    val urgent: Color,
    val urgentContainer: Color,
    val onUrgentContainer: Color
)

private val EchoLightStatusColors = EchoStatusColors(
    success = ActiveTeal,
    successContainer = ActiveTealContainer,
    onSuccessContainer = Color(0xFF063D34),
    warning = WarningAmber,
    warningContainer = WarningAmberContainer,
    onWarningContainer = Color(0xFF452002),
    urgent = AlertRed,
    urgentContainer = AlertRedContainer,
    onUrgentContainer = Color(0xFF690915)
)

private val EchoDarkStatusColors = EchoStatusColors(
    success = Color(0xFF5ADBC5),
    successContainer = Color(0xFF103A33),
    onSuccessContainer = Color(0xFFC8F7EE),
    warning = Color(0xFFFFB76B),
    warningContainer = Color(0xFF3A250C),
    onWarningContainer = Color(0xFFFFE5C7),
    urgent = Color(0xFFFF8A96),
    urgentContainer = Color(0xFF4A151D),
    onUrgentContainer = Color(0xFFFFDADE)
)

val LocalEchoStatusColors = staticCompositionLocalOf { EchoLightStatusColors }

@Composable
fun echoStatusColors(): EchoStatusColors = LocalEchoStatusColors.current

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
    val statusColors = if (darkTheme) EchoDarkStatusColors else EchoLightStatusColors
    val typography = if (isArabic) EchoArabicTypography else EchoEnglishTypography

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            runCatching {
                val activity = view.context.findActivity()
                if (activity != null) {
                    val controller = WindowCompat.getInsetsController(activity.window, view)
                    controller.isAppearanceLightStatusBars = !darkTheme
                    controller.isAppearanceLightNavigationBars = !darkTheme
                }
            }
        }
    }

    CompositionLocalProvider(LocalEchoStatusColors provides statusColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = typography,
            shapes = EchoShapes,
            content = content
        )
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
