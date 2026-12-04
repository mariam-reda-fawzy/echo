package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.util.AppLanguage
import com.example.util.LocaleHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `read Echo app name and English Arabic localized strings`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("Echo", context.getString(R.string.app_name))

        val enCtx = LocaleHelper.createLocalizedContext(context, AppLanguage.ENGLISH)
        assertEquals("My Sounds", enCtx.getString(R.string.nav_my_sounds))
        assertEquals("Start Listening", enCtx.getString(R.string.action_start_listening))

        val arCtx = LocaleHelper.createLocalizedContext(context, AppLanguage.ARABIC)
        assertEquals("أصواتي", arCtx.getString(R.string.nav_my_sounds))
        assertEquals("بدء الاستماع", arCtx.getString(R.string.action_start_listening))
        assertTrue(AppLanguage.ARABIC.isRtl)
    }
}
