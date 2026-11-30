package com.nibrascode.mediaconverter

import com.nibrascode.mediaconverter.domain.PdfFitMode
import com.nibrascode.mediaconverter.domain.PdfOptions
import com.nibrascode.mediaconverter.domain.PdfOrientation
import com.nibrascode.mediaconverter.domain.PdfPageSize
import com.nibrascode.mediaconverter.pdf.PdfLayout
import com.nibrascode.mediaconverter.pdf.PdfWriter
import com.nibrascode.mediaconverter.pdf.PtRect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class PdfTest {
    @Test fun fitKeepsWholeImageInsideMargins() {
        val l = PdfLayout.layout(PdfOptions(PdfPageSize.A4, PdfOrientation.PORTRAIT, 36, PdfFitMode.FIT), 4000, 3000)
        assertEquals(PdfLayout.A4_W, l.pageW, 0.01f)
        assertTrue(l.image.w <= l.content.w + 0.01f && l.image.h <= l.content.h + 0.01f)
        assertEquals(4000f / 3000f, l.image.w / l.image.h, 0.001f)
    }

    @Test fun fillCoversContent() {
        val l = PdfLayout.layout(PdfOptions(PdfPageSize.LETTER, PdfOrientation.LANDSCAPE, 0, PdfFitMode.FILL), 1000, 1000)
        assertEquals(PdfLayout.LETTER_H, l.pageW, 0.01f)
        assertTrue(l.image.w >= l.content.w - 0.01f && l.image.h >= l.content.h - 0.01f)
    }

    @Test fun originalRatioPageMatchesImage() {
        val l = PdfLayout.layout(PdfOptions(PdfPageSize.ORIGINAL, marginPt = 0), 1200, 600)
        assertEquals(2f, l.pageW / l.pageH, 0.001f)
    }

    @Test fun writerProducesValidStructure() {
        val f = File.createTempFile("test", ".pdf")
        val fakeJpeg = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 1, 2, 3, 0xFF.toByte(), 0xD9.toByte())
        PdfWriter(f).use { w ->
            repeat(3) { w.addJpegPage(595f, 842f, fakeJpeg, 10, 10, PtRect(10f, 10f, 100f, 100f), PtRect(0f, 0f, 595f, 842f)) }
            w.finish()
        }
        val text = f.readBytes().toString(Charsets.ISO_8859_1)
        assertTrue(text.startsWith("%PDF-1.4"))
        assertTrue(text.contains("/Count 3"))
        assertTrue(text.contains("/Filter /DCTDecode"))
        assertTrue(text.trimEnd().endsWith("%%EOF"))
        // Every xref offset must point at "N 0 obj".
        val startXref = text.substringAfterLast("startxref\n").substringBefore("\n").toInt()
        val xref = text.substring(startXref).lines()
        val count = xref[1].split(" ")[1].toInt()
        for (id in 1 until count) {
            val off = xref[2 + id].substring(0, 10).toInt()
            assertTrue("object $id", text.startsWith("$id 0 obj", off))
        }
        f.delete()
    }
}
