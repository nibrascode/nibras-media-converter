package com.nibrascode.mediaconverter.core

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource

/** A translatable message created outside the UI layer and resolved in the current language. */
data class UiText(@param:StringRes val id: Int, val args: List<Any> = emptyList()) {
    @Composable
    fun resolve(): String = stringResource(id, *args.map { if (it is UiText) it.resolve() else it }.toTypedArray())
}
