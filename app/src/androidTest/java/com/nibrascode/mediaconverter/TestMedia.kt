package com.nibrascode.mediaconverter

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.net.Uri
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File

object TestMedia {
    val context: Context get() = InstrumentationRegistry.getInstrumentation().targetContext
    private val testContext: Context get() = InstrumentationRegistry.getInstrumentation().context

    fun dir(): File = File(context.cacheDir, "test-input").apply { mkdirs() }

    /** Copies an androidTest asset to a file and returns its file Uri. */
    fun asset(name: String): Uri {
        val out = File(dir(), name)
        testContext.assets.open(name).use { input -> out.outputStream().use { input.copyTo(it) } }
        return Uri.fromFile(out)
    }

    /** Writes a synthetic image; [transparent] adds a fully transparent region. */
    fun image(name: String, w: Int, h: Int, format: Bitmap.CompressFormat, transparent: Boolean = false): Uri {
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(if (transparent) Color.TRANSPARENT else Color.rgb(20, 120, 200))
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        for (i in 0 until 40) {
            p.color = Color.rgb((i * 37) % 255, (i * 91) % 255, (i * 53) % 255)
            c.drawCircle((i * 97 % w).toFloat(), (i * 61 % h).toFloat(), (w / 10).toFloat(), p)
        }
        val f = File(dir(), name)
        f.outputStream().use { bmp.compress(format, 95, it) }
        bmp.recycle()
        return Uri.fromFile(f)
    }
}
