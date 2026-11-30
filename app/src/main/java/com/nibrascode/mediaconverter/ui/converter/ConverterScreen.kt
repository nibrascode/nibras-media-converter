package com.nibrascode.mediaconverter.ui.converter

import androidx.activity.compose.BackHandler
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.nibrascode.mediaconverter.R
import com.nibrascode.mediaconverter.domain.Tool
import com.nibrascode.mediaconverter.ui.components.ToolScaffold
import com.nibrascode.mediaconverter.ui.components.title
import com.nibrascode.mediaconverter.ui.imagecompress.ExitConfirm
import com.nibrascode.mediaconverter.ui.imagecompress.ImageToolContent
import com.nibrascode.mediaconverter.ui.imagecompress.ImageToolViewModel
import com.nibrascode.mediaconverter.ui.videocompress.VideoToolContent
import com.nibrascode.mediaconverter.ui.videocompress.VideoToolViewModel

@Composable
fun ConverterScreen(onBack: () -> Unit) {
    val imageVm: ImageToolViewModel = viewModel(key = "converter_image")
    val videoVm: VideoToolViewModel = viewModel(key = "converter_video")
    LaunchedEffect(Unit) {
        imageVm.init(Tool.CONVERTER)
        videoVm.init(Tool.CONVERTER)
    }
    val imageState by imageVm.state.collectAsStateWithLifecycle()
    val videoState by videoVm.state.collectAsStateWithLifecycle()
    val busy = imageState.isProcessing || videoState.isProcessing
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var confirmExit by rememberSaveable { mutableStateOf(false) }
    val back = { if (busy) confirmExit = true else onBack() }
    BackHandler(onBack = back)
    ToolScaffold(title = Tool.CONVERTER.title(), onBack = back) {
        PrimaryTabRow(selectedTabIndex = tab) {
            Tab(selected = tab == 0, onClick = { if (!busy) tab = 0 }, text = { Text(stringResource(R.string.converter_images)) })
            Tab(selected = tab == 1, onClick = { if (!busy) tab = 1 }, text = { Text(stringResource(R.string.converter_videos)) })
        }
        if (tab == 0) ImageToolContent(imageVm, Tool.CONVERTER) else VideoToolContent(videoVm, Tool.CONVERTER)
    }
    if (confirmExit) {
        ExitConfirm(
            onStop = { confirmExit = false; imageVm.cancel(); videoVm.cancel(); onBack() },
            onDismiss = { confirmExit = false },
        )
    }
}
