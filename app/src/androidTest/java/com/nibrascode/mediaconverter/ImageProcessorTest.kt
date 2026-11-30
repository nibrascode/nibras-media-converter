package com.nibrascode.mediaconverter

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.nibrascode.mediaconverter.domain.ImageFormat
import com.nibrascode.mediaconverter.image.ImageProcessor
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class ImageProcessorTest {
    private val processor = ImageProcessor(TestMedia.context)

    private fun out(ext: String) = File.createTempFile("out", ".$ext", TestMedia.dir())

    private fun mimeOf(f: File): String? = BitmapFactory.Options().apply { inJustDecodeBounds = true }.also { BitmapFactory.decodeFile(f.path, it) }.outMimeType

    @Test fun compressesJpegAndResizes() = runBlocking {
        val src = TestMedia.image("big.jpg", 3000, 2000, Bitmap.CompressFormat.JPEG)
        val o = out("jpg")
        val r = processor.process(src, ImageFormat.JPEG, 60, 1200, o)
        assertEquals(1200, r.width)
        assertEquals(800, r.height)
        assertTrue(o.length() > 0)
        assertEquals("image/jpeg", mimeOf(o))
    }

    @Test fun batchOfFiveImages() = runBlocking {
        repeat(5) { i ->
            val src = TestMedia.image("batch$i.png", 800 + i * 10, 600, Bitmap.CompressFormat.PNG)
            val o = out("webp")
            val r = processor.process(src, ImageFormat.WEBP, 80, 0, o)
            assertEquals(800 + i * 10, r.width)
            assertEquals("image/webp", mimeOf(o))
        }
    }

    @Test fun allSixFormatConversionsReallyReencode() = runBlocking {
        val pairs = listOf(
            Bitmap.CompressFormat.JPEG to ImageFormat.PNG,
            Bitmap.CompressFormat.PNG to ImageFormat.JPEG,
            Bitmap.CompressFormat.WEBP to ImageFormat.JPEG,
            Bitmap.CompressFormat.JPEG to ImageFormat.WEBP,
            Bitmap.CompressFormat.PNG to ImageFormat.WEBP,
            Bitmap.CompressFormat.WEBP to ImageFormat.PNG,
        )
        pairs.forEachIndexed { i, (from, to) ->
            @Suppress("DEPRECATION")
            val src = TestMedia.image("conv$i", 640, 480, from)
            val o = out(to.extension)
            processor.process(src, to, 90, 0, o)
            assertEquals("conversion $i", to.mimeType, mimeOf(o))
        }
    }

    @Test fun transparencyIsDetectedAndPreservedInPngAndWebp() = runBlocking {
        val src = TestMedia.image("alpha.png", 400, 400, Bitmap.CompressFormat.PNG, transparent = true)
        val png = out("png")
        val r1 = processor.process(src, ImageFormat.PNG, 100, 0, png)
        assertFalse(r1.flattenedTransparency)
        assertTrue(BitmapFactory.decodeFile(png.path).hasAlpha())
        val webp = out("webp")
        processor.process(src, ImageFormat.WEBP, 90, 0, webp)
        assertTrue(BitmapFactory.decodeFile(webp.path).hasAlpha())
        val jpg = out("jpg")
        val r3 = processor.process(src, ImageFormat.JPEG, 90, 0, jpg)
        assertTrue("JPEG output must report flattened transparency", r3.flattenedTransparency)
        // Auto format keeps PNG for transparent images.
        val auto = out("img")
        assertEquals(ImageFormat.PNG, processor.process(src, null, 90, 0, auto).format)
    }

    @Test fun corruptedFileFailsWithError() = runBlocking {
        val f = File(TestMedia.dir(), "broken.jpg").apply { writeBytes(ByteArray(2048) { (it * 7).toByte() }) }
        val result = runCatching { processor.process(android.net.Uri.fromFile(f), ImageFormat.JPEG, 80, 0, out("jpg")) }
        assertTrue(result.isFailure)
    }
}
