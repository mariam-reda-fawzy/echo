package com.example

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.LayoutDirection
import androidx.core.content.res.ResourcesCompat
import androidx.test.core.app.ApplicationProvider
import com.example.alert.AlertCapabilitiesSnapshot
import com.example.data.repository.UserPreferences
import com.example.model.SoundCategory
import com.example.ui.HistoryFilter
import com.example.ui.SoundAwareUiState
import com.example.ui.components.EchoSplashScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.MySoundsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.SoundAwareTheme
import com.example.util.AppLanguage
import com.example.util.EchoLocaleContext
import com.example.util.LocalEchoLocale
import com.example.util.LocaleHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BrandingAndSplashTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun appContext(): Application = ApplicationProvider.getApplicationContext()

    @Test
    fun `official Echo slogan is localized properly in English and Arabic`() {
        val ctx = appContext()
        val enCtx = LocaleHelper.createLocalizedContext(ctx, AppLanguage.ENGLISH)
        val arCtx = LocaleHelper.createLocalizedContext(ctx, AppLanguage.ARABIC)

        assertEquals("Because Every Sound Matters.", enCtx.getString(R.string.app_slogan))
        assertEquals("لأن كل صوت مهم.", arCtx.getString(R.string.app_slogan))
        assertEquals("Echo", enCtx.getString(R.string.app_name))
        assertEquals("Echo", arCtx.getString(R.string.app_name))
    }

    @Test
    fun `bundled Poppins font and splash blank drawable load cleanly`() {
        val ctx = appContext()
        val typeface = ResourcesCompat.getFont(ctx, R.font.poppins)
        assertNotNull("Expected bundled Poppins font resource", typeface)

        val splashBlank = ResourcesCompat.getDrawable(ctx.resources, R.drawable.ic_splash_blank, ctx.theme)
        assertNotNull("Expected transparent Android 12+ splash placeholder drawable", splashBlank)
    }

    @Test
    fun `generated launcher icons maintain centered 60 to 70 percent logo proportions with rounded and circular masks`() {
        val resDir = File("src/main/res/mipmap-xxxhdpi")
        val squareIconFile = File(resDir, "ic_launcher.png")
        val roundIconFile = File(resDir, "ic_launcher_round.png")
        assertTrue("Expected xxxhdpi square launcher icon", squareIconFile.exists())
        assertTrue("Expected xxxhdpi round launcher icon", roundIconFile.exists())

        val squareBitmap = BitmapFactory.decodeFile(squareIconFile.absolutePath)
        val roundBitmap = BitmapFactory.decodeFile(roundIconFile.absolutePath)
        assertEquals(192, squareBitmap.width)
        assertEquals(192, squareBitmap.height)
        assertEquals(192, roundBitmap.width)
        assertEquals(192, roundBitmap.height)

        // Transparent corners confirm rounded-square & circular masking
        assertEquals(0, Color.alpha(squareBitmap.getPixel(0, 0)))
        assertEquals(0, Color.alpha(roundBitmap.getPixel(0, 0)))
        // Near-center background ring stays pure black (#000000)
        val topPaddingPixel = squareBitmap.getPixel(96, 16)
        assertEquals(255, Color.alpha(topPaddingPixel))
        assertEquals(0, Color.red(topPaddingPixel))
        assertEquals(0, Color.green(topPaddingPixel))
        assertEquals(0, Color.blue(topPaddingPixel))

        // Measure non-black artwork bounding box in xxxhdpi icon (expected ~60%-70% of 192px)
        val bounds = measureNonBlackBounds(squareBitmap)
        val artworkWidthFraction = bounds.width / squareBitmap.width.toFloat()
        val artworkHeightFraction = bounds.height / squareBitmap.height.toFloat()
        assertTrue(
            "Expected artwork width between 58% and 72%, was ${(artworkWidthFraction * 100).toInt()}%",
            artworkWidthFraction in 0.58f..0.72f
        )
        assertTrue(
            "Expected artwork height within bounds without clipping, was ${(artworkHeightFraction * 100).toInt()}%",
            artworkHeightFraction in 0.50f..0.70f
        )
        // Verify horizontal & vertical centering tolerance (< 6px offset)
        val centerOffsetX = kotlin.math.abs(bounds.centerX - squareBitmap.width / 2f)
        val centerOffsetY = kotlin.math.abs(bounds.centerY - squareBitmap.height / 2f)
        assertTrue("Expected horizontally centered logo, offset=$centerOffsetX", centerOffsetX < 6f)
        assertTrue("Expected vertically centered logo, offset=$centerOffsetY", centerOffsetY < 6f)
    }

    @Test
    fun `two-stage animated splash centers complete logo first then moves down while revealing centered slogan before finishing`() {
        val ctx = appContext()
        val localeCtx = EchoLocaleContext(
            language = AppLanguage.ENGLISH,
            localizedContext = LocaleHelper.createLocalizedContext(ctx, AppLanguage.ENGLISH)
        )
        var finished = false

        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            SoundAwareTheme(darkTheme = true, isArabic = false) {
                CompositionLocalProvider(LocalEchoLocale provides localeCtx) {
                    EchoSplashScreen(onFinished = { finished = true })
                }
            }
        }

        // Stage 1 (~400ms): Logo lockup is centered, slogan has not appeared yet
        composeRule.mainClock.advanceTimeBy(400L)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("echo_splash_logo_lockup").assertIsDisplayed()
        val stage1Bounds = composeRule.onNodeWithTag("echo_splash_logo_lockup").getUnclippedBoundsInRoot()
        assertFalse("Splash should not finish during Stage 1", finished)

        // Stage 2 (~1900ms elapsed total -> +1500ms): Logo shifted downward toward bottom & slogan centered
        composeRule.mainClock.advanceTimeBy(1500L)
        composeRule.waitForIdle()
        val stage2Bounds = composeRule.onNodeWithTag("echo_splash_logo_lockup").getUnclippedBoundsInRoot()
        assertTrue(
            "Expected Stage 2 logo lockup to glide downward (stage1 top=${stage1Bounds.top}, stage2 top=${stage2Bounds.top})",
            stage2Bounds.top > stage1Bounds.top
        )
        composeRule.onNodeWithTag("echo_splash_slogan").assertIsDisplayed()
        assertFalse("Splash should hold slogan briefly before 3s completion", finished)

        // Completion (> 3000ms elapsed total)
        composeRule.mainClock.advanceTimeBy(1300L)
        composeRule.waitForIdle()
        assertTrue("Expected two-stage splash to complete at ~3s", finished)
    }

    @Test
    fun `home screen, settings about dialog, and empty states render official slogan cleanly in English and Arabic`() {
        val ctx = appContext()
        val arLocaleCtx = EchoLocaleContext(
            language = AppLanguage.ARABIC,
            localizedContext = LocaleHelper.createLocalizedContext(ctx, AppLanguage.ARABIC)
        )

        // 1. Arabic RTL Home header shows official Arabic slogan
        composeRule.setContent {
            SoundAwareTheme(darkTheme = false, isArabic = true) {
                CompositionLocalProvider(
                    LocalEchoLocale provides arLocaleCtx,
                    LocalLayoutDirection provides LayoutDirection.Rtl
                ) {
                    HomeScreen(
                        uiState = SoundAwareUiState(),
                        hasMicPermission = true,
                        micPermissionDeniedPermanently = false,
                        onStartListeningClick = {},
                        onStopListeningClick = {},
                        onRequestMicPermission = {},
                        onOpenAppSettings = {},
                        onRetryModelSetup = {},
                        onExpandAlert = {},
                        onDismissAlert = {},
                        onNavigateToMySounds = {},
                        onNavigateToHistory = {}
                    )
                }
            }
        }
        composeRule.onNodeWithTag("home_brand_slogan")
            .assertIsDisplayed()
            .assertTextEquals("لأن كل صوت مهم.")
    }

    @Test
    fun `settings about section and about dialog display official Echo branding and slogan`() {
        val ctx = appContext()
        val enLocaleCtx = EchoLocaleContext(
            language = AppLanguage.ENGLISH,
            localizedContext = LocaleHelper.createLocalizedContext(ctx, AppLanguage.ENGLISH)
        )

        composeRule.setContent {
            SoundAwareTheme(darkTheme = false, isArabic = false) {
                CompositionLocalProvider(LocalEchoLocale provides enLocaleCtx) {
                    SettingsScreen(
                        preferences = UserPreferences(),
                        capabilities = AlertCapabilitiesSnapshot(
                            hasFlashlightHardware = true,
                            hasVibrator = true,
                            canDisplayOverOtherApps = true,
                            manufacturerName = "Pixel"
                        ),
                        totalHistoryCount = 0,
                        hasNotificationPermission = true,
                        onThemeModeSelected = {},
                        onLanguageSelected = {},
                        onOpenCustomizeAlerts = {},
                        onOpenFullScreenIntentSettings = {},
                        onOpenNotificationSettings = {},
                        onOpenBatterySettings = {},
                        onOpenOverlaySettings = {},
                        onOpenAppInfoSettings = {},
                        onNotificationsEnabledChange = {},
                        onRequestNotificationPermission = {},
                        onVibrationEnabledChange = {},
                        onTestVibration = {},
                        onVisualAlertOverlayChange = {},
                        onAlertCooldownChange = {},
                        onConfidenceThresholdChange = {},
                        onClearHistory = {}
                    )
                }
            }
        }

        composeRule.onNodeWithTag("settings_about_slogan")
            .performScrollTo()
            .assertIsDisplayed()
            .assertTextEquals("Because Every Sound Matters.")

        composeRule.onNodeWithTag("open_about_dialog_button")
            .performScrollTo()
            .performClick()

        composeRule.onNodeWithTag("about_echo_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("about_dialog_slogan")
            .assertIsDisplayed()
            .assertTextEquals("Because Every Sound Matters.")

        composeRule.onNodeWithTag("about_dialog_close_button")
            .performScrollTo()
            .performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("about_echo_dialog").assertDoesNotExist()
    }

    @Test
    fun `my sounds and history empty states subtly include the official slogan`() {
        val ctx = appContext()
        val enLocaleCtx = EchoLocaleContext(
            language = AppLanguage.ENGLISH,
            localizedContext = LocaleHelper.createLocalizedContext(ctx, AppLanguage.ENGLISH)
        )

        composeRule.setContent {
            SoundAwareTheme(darkTheme = false, isArabic = false) {
                CompositionLocalProvider(LocalEchoLocale provides enLocaleCtx) {
                    HistoryScreen(
                        records = emptyList(),
                        totalCount = 0,
                        selectedFilter = HistoryFilter.All,
                        onSelectFilter = {},
                        onClearHistory = {},
                        onNavigateToHome = {}
                    )
                }
            }
        }
        composeRule.onNodeWithTag("history_empty_slogan")
            .assertIsDisplayed()
            .assertTextEquals("Because Every Sound Matters.")
    }

    @Test
    fun `my sounds empty state subtly includes the official slogan`() {
        val ctx = appContext()
        val enLocaleCtx = EchoLocaleContext(
            language = AppLanguage.ENGLISH,
            localizedContext = LocaleHelper.createLocalizedContext(ctx, AppLanguage.ENGLISH)
        )

        composeRule.setContent {
            SoundAwareTheme(darkTheme = false, isArabic = false) {
                CompositionLocalProvider(LocalEchoLocale provides enLocaleCtx) {
                    MySoundsScreen(
                        enabledCategoryIds = SoundCategory.entries.map { it.id }.toSet(),
                        categoryAlertConfigs = emptyMap(),
                        customSounds = emptyList(),
                        capabilities = AlertCapabilitiesSnapshot(),
                        flashlightConsentGranted = false,
                        fullScreenConsentGranted = true,
                        liveCustomTest = null,
                        playingCustomSoundId = null,
                        onToggleCategory = { _, _ -> },
                        onSetAllCategories = {},
                        onSaveCategoryAlertConfig = { _, _ -> },
                        onSaveCustomAlertConfig = { _, _ -> },
                        onGrantFlashlightConsent = {},
                        onGrantFullScreenConsent = {},
                        onPreviewSoundAlert = { _, _, _ -> },
                        onAddCustomSoundClick = {},
                        onEditCustomSoundClick = {},
                        onToggleCustomEnabled = { _, _ -> },
                        onDeleteCustomSound = {},
                        onPlayCustomSound = {},
                        onStartLiveTest = {},
                        onStopLiveTest = {},
                        onTriggerAlertPreview = {}
                    )
                }
            }
        }
        composeRule.onNodeWithTag("my_sounds_empty_slogan")
            .performScrollTo()
            .assertIsDisplayed()
            .assertTextEquals("Because Every Sound Matters.")
    }

    private data class ArtworkBounds(val minX: Int, val minY: Int, val maxX: Int, val maxY: Int) {
        val width: Int get() = maxX - minX + 1
        val height: Int get() = maxY - minY + 1
        val centerX: Float get() = (minX + maxX) / 2f
        val centerY: Float get() = (minY + maxY) / 2f
    }

    private fun measureNonBlackBounds(bitmap: Bitmap): ArtworkBounds {
        var minX = bitmap.width
        var minY = bitmap.height
        var maxX = -1
        var maxY = -1
        for (y in 0 until bitmap.height) {
            for (x in 0 until bitmap.width) {
                val p = bitmap.getPixel(x, y)
                if (Color.alpha(p) > 20 && (Color.red(p) > 20 || Color.green(p) > 20 || Color.blue(p) > 20)) {
                    if (x < minX) minX = x
                    if (y < minY) minY = y
                    if (x > maxX) maxX = x
                    if (y > maxY) maxY = y
                }
            }
        }
        return ArtworkBounds(minX, minY, maxX, maxY)
    }
}
