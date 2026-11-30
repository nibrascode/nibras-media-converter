package com.nibrascode.mediaconverter.navigation

import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.nibrascode.mediaconverter.core.IncomingShare
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.nibrascode.mediaconverter.domain.Tool
import com.nibrascode.mediaconverter.settings.PrivacyScreen
import com.nibrascode.mediaconverter.settings.SettingsScreen
import com.nibrascode.mediaconverter.ui.converter.ConverterScreen
import com.nibrascode.mediaconverter.ui.home.HomeScreen
import com.nibrascode.mediaconverter.ui.imagecompress.ImageCompressorScreen
import com.nibrascode.mediaconverter.ui.pdf.PdfScreen
import com.nibrascode.mediaconverter.ui.recents.RecentsScreen
import com.nibrascode.mediaconverter.ui.videocompress.VideoToolScreen

object Routes {
    const val HOME = "home"
    const val SETTINGS = "settings"
    const val PRIVACY = "privacy"
    fun of(tool: Tool) = "tool/${tool.name}"
}

@Composable
fun AppNavHost() {
    val nav = rememberNavController()
    val open: (Tool) -> Unit = { nav.navigate(Routes.of(it)) { launchSingleTop = true } }
    val back: () -> Unit = { nav.popBackStack() }
    val shared by IncomingShare.pending.collectAsState()
    LaunchedEffect(shared) {
        shared?.let { s -> nav.navigate(Routes.of(s.tool)) { popUpTo(Routes.HOME); launchSingleTop = true } }
    }
    NavHost(
        navController = nav,
        startDestination = Routes.HOME,
        enterTransition = { slideInHorizontally { it / 6 } + fadeIn() },
        exitTransition = { fadeOut() },
        popEnterTransition = { fadeIn() },
        popExitTransition = { slideOutHorizontally { it / 6 } + fadeOut() },
    ) {
        composable(Routes.HOME) { HomeScreen(onOpenTool = open, onOpenSettings = { nav.navigate(Routes.SETTINGS) { launchSingleTop = true } }) }
        composable(Routes.of(Tool.VIDEO_COMPRESSOR)) { VideoToolScreen(Tool.VIDEO_COMPRESSOR, back) }
        composable(Routes.of(Tool.IMAGE_COMPRESSOR)) { ImageCompressorScreen(back) }
        composable(Routes.of(Tool.CONVERTER)) { ConverterScreen(back) }
        composable(Routes.of(Tool.VIDEO_RESIZER)) { VideoToolScreen(Tool.VIDEO_RESIZER, back) }
        composable(Routes.of(Tool.IMAGE_TO_PDF)) { PdfScreen(back) }
        composable(Routes.of(Tool.RECENT_FILES)) { RecentsScreen(back, open) }
        composable(Routes.SETTINGS) { SettingsScreen(back) { nav.navigate(Routes.PRIVACY) { launchSingleTop = true } } }
        composable(Routes.PRIVACY) { PrivacyScreen(back) }
    }
}
