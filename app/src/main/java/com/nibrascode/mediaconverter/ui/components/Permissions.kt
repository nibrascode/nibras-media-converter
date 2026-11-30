package com.nibrascode.mediaconverter.ui.components

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import com.nibrascode.mediaconverter.R

/**
 * On Android 8–9 saving into shared Pictures/Movies/Documents needs WRITE_EXTERNAL_STORAGE.
 * On Android 10+ (or when the user picked an output folder) this runs the action directly.
 */
@Composable
fun rememberWriteAccess(needsLegacyPermission: Boolean): (() -> Unit) -> Unit {
    val context = LocalContext.current
    var pending by remember { mutableStateOf<(() -> Unit)?>(null) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        val action = pending
        pending = null
        if (granted) action?.invoke() else Toast.makeText(context, R.string.error_permission, Toast.LENGTH_LONG).show()
    }
    return { action ->
        val legacy = needsLegacyPermission && Build.VERSION.SDK_INT < Build.VERSION_CODES.Q
        if (!legacy || ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED) {
            action()
        } else {
            pending = action
            launcher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
        }
    }
}
