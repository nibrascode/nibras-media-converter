package com.nibrascode.mediaconverter.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.nibrascode.mediaconverter.R
import com.nibrascode.mediaconverter.domain.AspectPreset
import com.nibrascode.mediaconverter.domain.ImageFormat
import com.nibrascode.mediaconverter.domain.ImageOutputChoice
import com.nibrascode.mediaconverter.domain.ImagePreset
import com.nibrascode.mediaconverter.domain.MediaKind
import com.nibrascode.mediaconverter.domain.PdfFitMode
import com.nibrascode.mediaconverter.domain.PdfOrientation
import com.nibrascode.mediaconverter.domain.PdfPageSize
import com.nibrascode.mediaconverter.domain.ResolutionOption
import com.nibrascode.mediaconverter.domain.ThemeMode
import com.nibrascode.mediaconverter.domain.Tool
import com.nibrascode.mediaconverter.domain.VideoPreset

@Composable
fun VideoPreset.label(): String = stringResource(
    when (this) {
        VideoPreset.MAXIMUM -> R.string.preset_maximum
        VideoPreset.HIGH -> R.string.preset_high
        VideoPreset.BALANCED -> R.string.preset_balanced
        VideoPreset.SMALL -> R.string.preset_small
        VideoPreset.CUSTOM -> R.string.preset_custom
    },
)

@Composable
fun ImagePreset.label(): String = stringResource(
    when (this) {
        ImagePreset.HIGH -> R.string.preset_high
        ImagePreset.BALANCED -> R.string.preset_balanced
        ImagePreset.SMALL -> R.string.preset_small
        ImagePreset.CUSTOM -> R.string.preset_custom
    },
)

@Composable
fun ResolutionOption.label(): String = stringResource(
    when (this) {
        ResolutionOption.ORIGINAL -> R.string.res_original
        ResolutionOption.P2160 -> R.string.res_2160
        ResolutionOption.P1080 -> R.string.res_1080
        ResolutionOption.P720 -> R.string.res_720
        ResolutionOption.P480 -> R.string.res_480
        ResolutionOption.CUSTOM -> R.string.preset_custom
    },
)

@Composable
fun AspectPreset.label(): String = stringResource(
    when (this) {
        AspectPreset.ORIGINAL -> R.string.res_original
        AspectPreset.R16_9 -> R.string.aspect_16_9
        AspectPreset.R9_16 -> R.string.aspect_9_16
        AspectPreset.R1_1 -> R.string.aspect_1_1
        AspectPreset.R4_5 -> R.string.aspect_4_5
        AspectPreset.R4_3 -> R.string.aspect_4_3
        AspectPreset.CUSTOM -> R.string.preset_custom
    },
)

@Composable
fun ImageFormat.label(): String = stringResource(
    when (this) {
        ImageFormat.JPEG -> R.string.format_jpg
        ImageFormat.PNG -> R.string.format_png
        ImageFormat.WEBP -> R.string.format_webp
    },
)

@Composable
fun ImageOutputChoice.label(): String = when (this) {
    ImageOutputChoice.ORIGINAL -> stringResource(R.string.format_same)
    ImageOutputChoice.JPEG -> stringResource(R.string.format_jpg)
    ImageOutputChoice.PNG -> stringResource(R.string.format_png)
    ImageOutputChoice.WEBP -> stringResource(R.string.format_webp)
}

@Composable
fun PdfPageSize.label(): String = stringResource(
    when (this) {
        PdfPageSize.A4 -> R.string.pdf_a4
        PdfPageSize.LETTER -> R.string.pdf_letter
        PdfPageSize.ORIGINAL -> R.string.pdf_original
    },
)

@Composable
fun PdfOrientation.label(): String = stringResource(if (this == PdfOrientation.PORTRAIT) R.string.pdf_portrait else R.string.pdf_landscape)

@Composable
fun PdfFitMode.label(): String = stringResource(if (this == PdfFitMode.FIT) R.string.pdf_fit else R.string.pdf_fill)

@Composable
fun ThemeMode.label(): String = stringResource(
    when (this) {
        ThemeMode.SYSTEM -> R.string.settings_theme_system
        ThemeMode.LIGHT -> R.string.settings_theme_light
        ThemeMode.DARK -> R.string.settings_theme_dark
    },
)

@Composable
fun Tool.title(): String = stringResource(
    when (this) {
        Tool.VIDEO_COMPRESSOR -> R.string.tool_video_compressor
        Tool.IMAGE_COMPRESSOR -> R.string.tool_image_compressor
        Tool.CONVERTER -> R.string.tool_converter
        Tool.VIDEO_RESIZER -> R.string.tool_resizer
        Tool.IMAGE_TO_PDF -> R.string.tool_pdf
        Tool.RECENT_FILES -> R.string.tool_recent
    },
)

@Composable
fun MediaKind.label(): String = when (this) {
    MediaKind.IMAGE -> stringResource(R.string.converter_images)
    MediaKind.VIDEO -> stringResource(R.string.converter_videos)
    MediaKind.PDF -> stringResource(R.string.format_pdf)
}
