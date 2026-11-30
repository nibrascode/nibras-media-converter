package com.nibrascode.mediaconverter

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.util.Log
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until
import com.nibrascode.mediaconverter.core.IncomingShare
import com.nibrascode.mediaconverter.domain.Tool
import com.nibrascode.mediaconverter.localization.LanguageManager
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.Locale

/**
 * Store screenshots of the real app UI in every language, with real sample media opened through
 * the app's share target. Runs only when the instrumentation argument `screenshots=true` is set
 * (see tools/ci/screenshots.sh); it is skipped in the normal smoke-test run.
 */
@RunWith(AndroidJUnit4::class)
class ScreenshotTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context: Context = instrumentation.targetContext
    private val device = UiDevice.getInstance(instrumentation)
    private val outRoot = File(context.getExternalFilesDir(null), "screenshots")

    @Test fun captureAllLanguages() {
        assumeTrue(InstrumentationRegistry.getArguments().getString("screenshots") == "true")
        outRoot.deleteRecursively()
        val video = insert("Baku Boulevard.mp4", "video/mp4", "screens/baku_boulevard.mp4", MediaStore.Video.Media.getContentUri(volume()), "Movies/Samples")
        val sea = insert("Caspian Sea.jpg", "image/jpeg", "screens/sea.jpg", images(), "Pictures/Samples")
        val mountain = insert("Mountain Valley.jpg", "image/jpeg", "screens/mountain.jpg", images(), "Pictures/Samples")
        val breakfast = insert("Breakfast.jpg", "image/jpeg", "screens/breakfast.jpg", images(), "Pictures/Samples")
        val invoice = insert("Invoice.jpg", "image/jpeg", "screens/invoice.jpg", images(), "Pictures/Samples")
        val photos = arrayListOf(sea, mountain, breakfast)

        val failures = mutableListOf<String>()
        for (lang in LanguageManager.languages) {
            val folder = if (lang.tag == "id") "in" else lang.tag
            val res = localized(lang.tag)
            try {
                setLanguage(lang.tag)

                ActivityScenario.launch(MainActivity::class.java).use {
                    settle(); shot(folder, "01_home")
                    val settings = find(By.desc(res.getString(R.string.settings_title)), "$folder-home")
                    if (settings != null) { settings.click(); settle(); shot(folder, "06_settings") } else failures += "$folder settings"
                }

                ActivityScenario.launch<MainActivity>(share(Intent.ACTION_SEND, "video/*", arrayListOf(video), null)).use {
                    settle(4_000); shot(folder, "02_video_compressor")
                }

                ActivityScenario.launch<MainActivity>(share(Intent.ACTION_SEND_MULTIPLE, "image/*", photos, null)).use {
                    settle(3_000); shot(folder, "03_image_compressor")
                    val compress = res.getString(R.string.action_compress)
                    val button = findScrolling(compress, "$folder-images")
                    if (button != null) {
                        button.click()
                        val done = device.wait(Until.hasObject(By.text(res.getString(R.string.result_title))), 60_000)
                        settle(); if (done) shot(folder, "04_image_result") else failures += "$folder image result"
                    } else failures += "$folder compress button"
                }

                ActivityScenario.launch<MainActivity>(share(Intent.ACTION_SEND_MULTIPLE, "image/*", arrayListOf(invoice, sea, mountain), Tool.IMAGE_TO_PDF)).use {
                    settle(3_000); shot(folder, "05_image_to_pdf")
                }
            } catch (t: Throwable) {
                Log.e(TAG, "language $folder failed", t)
                failures += "$folder: ${t.message}"
            }
        }
        setLanguage(null)
        Log.i(TAG, "failures: $failures")
        val count = outRoot.walk().count { it.extension == "png" }
        // Six screens per language: home, video, images, image result, PDF, settings.
        assertTrue("only $count screenshots; failures=$failures", count == LanguageManager.languages.size * 6 && failures.isEmpty())
    }

    private fun setLanguage(tag: String?) {
        ActivityScenario.launch(MainActivity::class.java).use { s ->
            instrumentation.runOnMainSync { LanguageManager.apply(tag) }
            val want = tag?.let { if (it == "id") "in" else it }
            val end = System.currentTimeMillis() + 15_000
            while (System.currentTimeMillis() < end) {
                var lang: String? = null
                runCatching { s.onActivity { lang = it.resources.configuration.locales[0].language } }
                if (want == null || lang == want || (want == "in" && lang == "id")) break
                Thread.sleep(250)
            }
            Thread.sleep(500)
        }
    }

    private fun share(action: String, type: String, uris: ArrayList<Uri>, tool: Tool?): Intent =
        Intent(context, MainActivity::class.java).apply {
            this.action = action
            this.type = type
            if (action == Intent.ACTION_SEND) putExtra(Intent.EXTRA_STREAM, uris.first())
            else putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
            tool?.let { putExtra(IncomingShare.EXTRA_TOOL, it.name) }
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }

    /** Waits (with retries) for a UI element; dumps the window hierarchy if it never shows up. */
    private fun find(selector: androidx.test.uiautomator.BySelector, tag: String, scroll: Boolean = false): androidx.test.uiautomator.UiObject2? {
        repeat(5) { attempt ->
            device.waitForIdle(3_000)
            device.wait(Until.findObject(selector), 6_000)?.let { return it }
            Log.w(TAG, "$tag: element not found (attempt ${attempt + 1})")
            if (scroll) {
                device.swipe(device.displayWidth / 2, device.displayHeight * 3 / 4, device.displayWidth / 2, device.displayHeight / 4, 20)
                Thread.sleep(600)
            }
        }
        runCatching {
            val dir = File(outRoot, "_debug").apply { mkdirs() }
            File(dir, "$tag.xml").outputStream().use { device.dumpWindowHierarchy(it) }
        }
        return null
    }

    private fun findScrolling(text: String, tag: String) = find(By.text(text), tag, scroll = true)

    private fun settle(ms: Long = 1_800) {
        device.waitForIdle(3_000)
        Thread.sleep(ms)
    }

    private fun shot(folder: String, name: String) {
        val bmp: Bitmap = instrumentation.uiAutomation.takeScreenshot() ?: error("screenshot failed")
        val dir = File(outRoot, folder).apply { mkdirs() }
        File(dir, "$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        bmp.recycle()
        Log.i(TAG, "saved $folder/$name.png")
    }

    private fun localized(tag: String): Context {
        val conf = Configuration(context.resources.configuration)
        conf.setLocale(Locale.forLanguageTag(tag))
        return context.createConfigurationContext(conf)
    }

    private fun volume() = if (Build.VERSION.SDK_INT >= 29) MediaStore.VOLUME_EXTERNAL_PRIMARY else "external"
    private fun images() = MediaStore.Images.Media.getContentUri(volume())

    private fun insert(name: String, mime: String, asset: String, collection: Uri, relPath: String): Uri {
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, name)
            put(MediaStore.MediaColumns.MIME_TYPE, mime)
            if (Build.VERSION.SDK_INT >= 29) {
                put(MediaStore.MediaColumns.RELATIVE_PATH, relPath)
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
        }
        val uri = resolver.insert(collection, values) ?: error("insert $name failed")
        resolver.openOutputStream(uri)!!.use { out -> instrumentation.context.assets.open(asset).use { it.copyTo(out) } }
        if (Build.VERSION.SDK_INT >= 29) {
            resolver.update(uri, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
        }
        return uri
    }

    private companion object { const val TAG = "NibrasScreens" }
}
