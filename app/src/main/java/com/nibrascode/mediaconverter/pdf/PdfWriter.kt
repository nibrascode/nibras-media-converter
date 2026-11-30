package com.nibrascode.mediaconverter.pdf

import java.io.BufferedOutputStream
import java.io.Closeable
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import java.util.Locale

/**
 * Minimal streaming PDF 1.4 writer. Each page holds one JPEG image embedded directly
 * (DCTDecode), so photos keep their compression and memory stays bounded to one page at a time.
 */
class PdfWriter(file: File) : Closeable {
    private val out = CountingStream(BufferedOutputStream(FileOutputStream(file), 256 * 1024))
    private val offsets = mutableMapOf<Int, Long>()
    private val pageIds = mutableListOf<Int>()
    private var nextId = 3 // 1 = catalog, 2 = page tree
    private var finished = false

    init {
        out.write("%PDF-1.4\n".toByteArray(Charsets.US_ASCII))
        out.write(byteArrayOf('%'.code.toByte(), 0xE2.toByte(), 0xE3.toByte(), 0xCF.toByte(), 0xD3.toByte(), '\n'.code.toByte()))
    }

    /**
     * Adds a page of [pageW]×[pageH] points showing [jpeg] (pixel size [imgW]×[imgH]) at [image],
     * clipped to [clip]. Rectangles use a top-left origin; they are converted to PDF's bottom-left origin.
     */
    fun addJpegPage(pageW: Float, pageH: Float, jpeg: ByteArray, imgW: Int, imgH: Int, image: PtRect, clip: PtRect) {
        val imageId = nextId++
        val contentId = nextId++
        val pageId = nextId++

        beginObject(imageId)
        ascii("<< /Type /XObject /Subtype /Image /Width $imgW /Height $imgH /ColorSpace /DeviceRGB /BitsPerComponent 8 /Filter /DCTDecode /Length ${jpeg.size} >>\nstream\n")
        out.write(jpeg)
        ascii("\nendstream\nendobj\n")

        val imgY = pageH - image.y - image.h
        val clipY = pageH - clip.y - clip.h
        val content = "q ${n(clip.x)} ${n(clipY)} ${n(clip.w)} ${n(clip.h)} re W n " +
            "${n(image.w)} 0 0 ${n(image.h)} ${n(image.x)} ${n(imgY)} cm /Im0 Do Q\n"
        val contentBytes = content.toByteArray(Charsets.US_ASCII)
        beginObject(contentId)
        ascii("<< /Length ${contentBytes.size} >>\nstream\n")
        out.write(contentBytes)
        ascii("\nendstream\nendobj\n")

        beginObject(pageId)
        ascii("<< /Type /Page /Parent 2 0 R /MediaBox [0 0 ${n(pageW)} ${n(pageH)}] /Resources << /XObject << /Im0 $imageId 0 R >> /ProcSet [/PDF /ImageC] >> /Contents $contentId 0 R >>\nendobj\n")
        pageIds += pageId
    }

    val pageCount: Int get() = pageIds.size

    fun finish() {
        check(!finished)
        require(pageIds.isNotEmpty()) { "PDF needs at least one page" }
        beginObject(1)
        ascii("<< /Type /Catalog /Pages 2 0 R >>\nendobj\n")
        beginObject(2)
        ascii("<< /Type /Pages /Count ${pageIds.size} /Kids [${pageIds.joinToString(" ") { "$it 0 R" }}] >>\nendobj\n")
        val xref = out.count
        val size = nextId
        val sb = StringBuilder()
        sb.append("xref\n0 $size\n0000000000 65535 f \n")
        for (id in 1 until size) {
            val off = offsets[id] ?: error("missing object $id")
            sb.append(String.format(Locale.US, "%010d 00000 n \n", off))
        }
        sb.append("trailer\n<< /Size $size /Root 1 0 R /Info << /Producer (Nibras Media Converter) >> >>\nstartxref\n$xref\n%%EOF\n")
        ascii(sb.toString())
        out.flush()
        finished = true
    }

    override fun close() = out.close()

    private fun beginObject(id: Int) {
        offsets[id] = out.count
        ascii("$id 0 obj\n")
    }

    private fun ascii(s: String) = out.write(s.toByteArray(Charsets.US_ASCII))

    private fun n(v: Float): String = String.format(Locale.US, "%.2f", v)

    private class CountingStream(private val target: OutputStream) : OutputStream() {
        var count = 0L
            private set

        override fun write(b: Int) { target.write(b); count++ }
        override fun write(b: ByteArray, off: Int, len: Int) { target.write(b, off, len); count += len }
        override fun flush() = target.flush()
        override fun close() = target.close()
    }
}
