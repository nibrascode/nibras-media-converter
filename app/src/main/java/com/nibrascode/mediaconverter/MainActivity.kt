package com.nibrascode.mediaconverter

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nibrascode.mediaconverter.data.AppSettings
import com.nibrascode.mediaconverter.domain.ThemeMode
import com.nibrascode.mediaconverter.navigation.AppNavHost
import com.nibrascode.mediaconverter.ui.theme.NibrasTheme
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

import android.content.Intent
import com.nibrascode.mediaconverter.core.IncomingShare

class MainActivity : AppCompatActivity() {
    private val loaded = MutableStateFlow<AppSettings?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        val splash = installSplashScreen()
        super.onCreate(savedInstanceState)
        // Keep the splash screen until settings (theme) are read, so the UI never flashes the wrong theme.
        splash.setKeepOnScreenCondition { loaded.value == null }
        enableEdgeToEdge()
        if (savedInstanceState == null) IncomingShare.handle(intent)
        val container = NibrasApp.container(this)
        setContent {
            val settings by container.settings.settings.collectAsStateWithLifecycle(initialValue = null)
            val current = settings
            LaunchedEffect(current) { loaded.value = current }
            if (current != null) {
                LaunchedEffect(current.themeMode) { applyNightMode(current.themeMode) }
                NibrasTheme(current.themeMode) { AppNavHost() }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (IncomingShare.handle(intent)) setIntent(intent)
    }

    val settingsState: StateFlow<AppSettings?> get() = loaded

    companion object {
        fun applyNightMode(theme: ThemeMode) {
            val mode = when (theme) {
                ThemeMode.SYSTEM -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
                ThemeMode.LIGHT -> AppCompatDelegate.MODE_NIGHT_NO
                ThemeMode.DARK -> AppCompatDelegate.MODE_NIGHT_YES
            }
            if (AppCompatDelegate.getDefaultNightMode() != mode) AppCompatDelegate.setDefaultNightMode(mode)
        }
    }
}
