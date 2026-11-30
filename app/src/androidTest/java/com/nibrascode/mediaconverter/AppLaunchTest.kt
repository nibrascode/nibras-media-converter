package com.nibrascode.mediaconverter

import android.content.res.Configuration
import android.view.View
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.nibrascode.mediaconverter.localization.LanguageManager
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.Locale

@RunWith(AndroidJUnit4::class)
class AppLaunchTest {
    @After fun reset() {
        InstrumentationRegistry.getInstrumentation().runOnMainSync { LanguageManager.apply(null) }
    }

    @Test fun launchesHome() {
        ActivityScenario.launch(MainActivity::class.java).use { s ->
            Thread.sleep(1500)
            assertEquals(Lifecycle.State.RESUMED, s.state)
        }
    }

    @Test fun launchesInArabicWithRtlLayout() {
        ActivityScenario.launch(MainActivity::class.java).use { s ->
            // Switching the per-app language recreates the activity asynchronously; wait for it.
            InstrumentationRegistry.getInstrumentation().runOnMainSync { LanguageManager.apply("ar") }
            assertTrue("activity did not switch to Arabic", waitFor(s) { it.resources.configuration.locales[0].language == "ar" })
            s.onActivity { a ->
                assertEquals(View.LAYOUT_DIRECTION_RTL, a.resources.configuration.layoutDirection)
                assertEquals(View.LAYOUT_DIRECTION_RTL, a.window.decorView.layoutDirection)
                assertEquals("ar", LanguageManager.currentTag())
            }
            InstrumentationRegistry.getInstrumentation().runOnMainSync { LanguageManager.apply(null) }
            waitFor(s) { it.resources.configuration.locales[0].language != "ar" }
        }
    }

    private fun waitFor(s: ActivityScenario<MainActivity>, timeoutMs: Long = 15_000, check: (MainActivity) -> Boolean): Boolean {
        val end = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < end) {
            var ok = false
            runCatching { s.onActivity { ok = check(it) } }
            if (ok) return true
            Thread.sleep(250)
        }
        return false
    }

    @Test fun everyLanguageHasTranslatedStrings() {
        val ctx = TestMedia.context
        val english = localized(ctx, "en").getString(R.string.tool_video_compressor)
        for (lang in LanguageManager.languages.map { it.tag }.filter { it != "en" }) {
            val c = localized(ctx, lang)
            assertNotEquals("language $lang", english, c.getString(R.string.tool_video_compressor))
        }
        for (rtl in listOf("ar", "ur", "fa")) {
            assertEquals(View.LAYOUT_DIRECTION_RTL, localized(ctx, rtl).resources.configuration.layoutDirection)
        }
    }

    private fun localized(ctx: android.content.Context, tag: String): android.content.Context {
        val conf = Configuration(ctx.resources.configuration)
        conf.setLocale(Locale.forLanguageTag(tag))
        return ctx.createConfigurationContext(conf)
    }
}
