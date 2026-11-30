package com.nibrascode.mediaconverter

import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.nibrascode.mediaconverter.domain.PdfFitMode
import com.nibrascode.mediaconverter.domain.PdfOptions
import com.nibrascode.mediaconverter.domain.PdfOrientation
import com.nibrascode.mediaconverter.domain.PdfPageItem
import com.nibrascode.mediaconverter.domain.PdfPageSize
import com.nibrascode.mediaconverter.pdf.PdfGenerator
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class PdfGeneratorTest {
    @Test fun createsPdfWithEmbeddedImagesReadableByPdfRenderer() = runBlocking {
        val items = listOf(
            PdfPageItem(1, TestMedia.image("p1.jpg", 1600, 1200, Bitmap.CompressFormat.JPEG), "p1.jpg"),
            PdfPageItem(2, TestMedia.image("p2.png", 800, 1200, Bitmap.CompressFormat.PNG, transparent = true), "p2.png", rotation = 90),
            PdfPageItem(3, TestMedia.image("p3.jpg", 1000, 1000, Bitmap.CompressFormat.JPEG), "p3.jpg"),
        )
        for (options in listOf(
            PdfOptions(PdfPageSize.A4, PdfOrientation.PORTRAIT, 24, PdfFitMode.FIT),
            PdfOptions(PdfPageSize.LETTER, PdfOrientation.LANDSCAPE, 0, PdfFitMode.FILL),
            PdfOptions(PdfPageSize.ORIGINAL, PdfOrientation.PORTRAIT, 12, PdfFitMode.FIT),
        )) {
            val out = File.createTempFile("doc", ".pdf", TestMedia.dir())
            var progress = 0
            val pages = PdfGenerator(TestMedia.context).generate(items, options, out) { done, _ -> progress = done }
            assertEquals(3, pages)
            assertEquals(3, progress)
            val bytes = out.readBytes().toString(Charsets.ISO_8859_1)
            assertTrue(bytes.contains("/DCTDecode"))
            ParcelFileDescriptor.open(out, ParcelFileDescriptor.MODE_READ_ONLY).use { fd ->
                PdfRenderer(fd).use { r ->
                    assertEquals(3, r.pageCount)
                    r.openPage(0).use { p ->
                        val bmp = Bitmap.createBitmap(p.width, p.height, Bitmap.Config.ARGB_8888)
                        p.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        // Centre pixel must come from the embedded photo, not be blank.
                        assertTrue(bmp.getPixel(bmp.width / 2, bmp.height / 2) != 0)
                    }
                }
            }
        }
    }
}
