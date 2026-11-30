package com.nibrascode.mediaconverter

import android.app.Application
import android.content.Context
import com.nibrascode.mediaconverter.core.AppContainer
import com.nibrascode.mediaconverter.core.AppScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking

class NibrasApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        // Apply the saved theme before the first activity is created (small local read, no network).
        val theme = runBlocking { runCatching { container.settings.current().themeMode }.getOrNull() }
        if (theme != null) MainActivity.applyNightMode(theme)
        AppScope.launch {
            // Leftovers from a run that was interrupted (e.g. the app was closed) are removed at start.
            runCatching { container.tempFiles.clear() }
            container.recents.load()
        }
    }

    companion object {
        fun container(context: Context): AppContainer = (context.applicationContext as NibrasApp).container
    }
}
