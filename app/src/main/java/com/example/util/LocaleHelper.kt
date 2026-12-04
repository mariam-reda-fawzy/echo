package com.example.util

import android.content.Context
import android.content.res.Configuration
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class AppLanguage(val tag: String, val isRtl: Boolean) {
    ENGLISH("en", isRtl = false),
    ARABIC("ar", isRtl = true);

    val locale: Locale
        get() = Locale.forLanguageTag(tag)

    companion object {
        fun fromTag(tag: String?): AppLanguage {
            return when (tag?.lowercase(Locale.ROOT)) {
                "ar" -> ARABIC
                else -> ENGLISH
            }
        }
    }
}

object LocaleHelper {
    fun createLocalizedContext(base: Context, language: AppLanguage): Context {
        val locale = language.locale
        val config = Configuration(base.resources.configuration).apply {
            setLocale(locale)
            setLayoutDirection(locale)
        }
        return base.createConfigurationContext(config)
    }

    fun formatDateTime(timestampMillis: Long, language: AppLanguage): String {
        val pattern = if (language == AppLanguage.ARABIC) {
            "d MMM yyyy • h:mm a"
        } else {
            "MMM d, yyyy • h:mm a"
        }
        return SimpleDateFormat(pattern, language.locale).format(Date(timestampMillis))
    }

    fun formatTimeOnly(timestampMillis: Long, language: AppLanguage): String {
        return SimpleDateFormat("h:mm a", language.locale).format(Date(timestampMillis))
    }

    fun formatDurationSeconds(durationMs: Long, language: AppLanguage): String {
        return String.format(language.locale, "%.1f", (durationMs.coerceAtLeast(100L)) / 1000f)
    }
}

data class EchoLocaleContext(
    val language: AppLanguage,
    val localizedContext: Context
) {
    fun getString(@StringRes resId: Int): String = localizedContext.getString(resId)

    fun getString(@StringRes resId: Int, vararg formatArgs: Any): String =
        localizedContext.getString(resId, *formatArgs)
}

val LocalEchoLocale = staticCompositionLocalOf<EchoLocaleContext> {
    error("LocalEchoLocale must be provided at the root of EchoApp")
}

@Composable
fun echoString(@StringRes resId: Int): String {
    return LocalEchoLocale.current.getString(resId)
}

@Composable
fun echoString(@StringRes resId: Int, vararg formatArgs: Any): String {
    return LocalEchoLocale.current.getString(resId, *formatArgs)
}
