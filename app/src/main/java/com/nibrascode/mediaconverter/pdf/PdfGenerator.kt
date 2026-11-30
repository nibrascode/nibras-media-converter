package com.nibrascode.mediaconverter.pdf

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import com.nibrascode.mediaconverter.domain.PdfOptions
import com.nibrascode.mediaconverter.domain.PdfPageItem
import com.nibrascode.mediaconverter.domain.ProcessingError
import com.nibrascode.mediaconverter.domain.ProcessingException
import com.nibrascode.mediaconverter.image.ImageProcessor
import com.nibrascode.mediaconverter.storage.OutputStorage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException

/** Builds a PDF whose pages contain the actual images, re-encoded as JPEG at print resolution. */
class PdfGenerator(context: Context) {
    private val images = ImageProcessor(context)

    suspend fun generate(
        items: List<PdfPageItem>,
        options: PdfOptions,
        output: File,
        dpi: Int = 200,
        jpegQuality: Int = 85,
        onProgress: (done: Int, total: Int) -> Unit,
    ): Int = withContext(Dispatchers.IO) {
        if (items.isEmpty()) throw ProcessingException(ProcessingError.UNSUPPORTED_IMAGE)
        try {
            PdfWriter(output).use { writer ->
                items.forEachIndexed { index, item ->
                    ensureActive()
                    // First decode small to learn the oriented aspect ratio, then decode at print size.
                    val probe = images.decode(item.uri, 512, item.rotation)
                    val pw = probe.width
                    val ph = probe.height
                    probe.recycle()
                    val layout = PdfLayout.layout(options, pw, ph)
                    val target = PdfLayout.targetPixels(layout, dpi)
                    val bmp = images.decode(item.uri, target, item.rotation)
                    val jpeg = try {
                        toJpeg(bmp, jpegQuality)
                    } finally {
                        bmp.recycle()
                    }
                    val w = jpeg.second
                    val h = jpeg.third
                    writer.addJpegPage(layout.pageW, layout.pageH, jpeg.first, w, h, layout.image, layout.content)
                    onProgress(index + 1, items.size)
                }
                writer.finish()
                writer.pageCount
            }
        } catch (e: ProcessingException) {
            output.delete(); throw e
        } catch (e: OutOfMemoryError) {
            output.delete(); throw ProcessingException(ProcessingError.TOO_LARGE, e)
        } catch (e: IOException) {
            output.delete()
            throw ProcessingException(if (OutputStorage.isNoSpace(e)) ProcessingError.NO_SPACE else ProcessingError.EXPORT_FAILED, e)
        } catch (e: kotlinx.coroutines.CancellationException) {
            output.delete(); throw e
        }
    }

    private fun toJpeg(src: Bitmap, quality: Int): Triple<ByteArray, Int, Int> {
        val opaque = if (src.hasAlpha()) {
            Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888).also {
                val c = Canvas(it); c.drawColor(Color.WHITE); c.drawBitmap(src, 0f, 0f, Paint(Paint.FILTER_BITMAP_FLAG))
            }
        } else src
        try {
            val bos = ByteArrayOutputStream(opaque.width * opaque.height / 4)
            if (!opaque.compress(Bitmap.CompressFormat.JPEG, quality, bos)) throw ProcessingException(ProcessingError.ENCODER)
            return Triple(bos.toByteArray(), opaque.width, opaque.height)
        } finally {
            if (opaque !== src) opaque.recycle()
        }
    }
}
