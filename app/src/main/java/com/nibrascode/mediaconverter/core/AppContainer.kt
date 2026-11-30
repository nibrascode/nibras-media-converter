package com.nibrascode.mediaconverter.core

import android.content.Context
import com.nibrascode.mediaconverter.data.RecentFilesRepository
import com.nibrascode.mediaconverter.data.SettingsRepository
import com.nibrascode.mediaconverter.image.ImageProcessor
import com.nibrascode.mediaconverter.media.MediaInspector
import com.nibrascode.mediaconverter.pdf.PdfGenerator
import com.nibrascode.mediaconverter.storage.OutputStorage
import com.nibrascode.mediaconverter.storage.TempFiles
import com.nibrascode.mediaconverter.video.VideoProcessor

/** Simple manual dependency container; avoids a DI framework for a small app. */
class AppContainer(context: Context) {
    private val app = context.applicationContext
    val settings = SettingsRepository(app)
    val recents = RecentFilesRepository(app)
    val tempFiles = TempFiles(app)
    val output = OutputStorage(app)
    val inspector = MediaInspector(app)
    val imageProcessor = ImageProcessor(app)
    val videoProcessor = VideoProcessor(app)
    val pdfGenerator = PdfGenerator(app)
}
