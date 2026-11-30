package com.nibrascode.mediaconverter.localization

import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat

/** A supported app language. Names are shown in their own language (endonyms), as is standard. */
data class AppLanguage(val tag: String, val nativeName: String, val rtl: Boolean = false)

/**
 * Per-app language using AndroidX AppCompat. On Android 13+ the system stores the choice
 * (and it appears in system Settings › Apps › Language); on older versions AppCompat stores it.
 */
object LanguageManager {
    val languages = listOf(
        AppLanguage("en", "English"),
        AppLanguage("ar", "العربية", rtl = true),
        AppLanguage("az", "Azərbaycan dili"),
        AppLanguage("tr", "Türkçe"),
        AppLanguage("ru", "Русский"),
        AppLanguage("fr", "Français"),
        AppLanguage("de", "Deutsch"),
        AppLanguage("es", "Español"),
        AppLanguage("pt", "Português"),
        AppLanguage("id", "Bahasa Indonesia"),
        AppLanguage("ur", "اردو", rtl = true),
        AppLanguage("fa", "فارسی", rtl = true),
        AppLanguage("hi", "हिन्दी"),
        AppLanguage("zh", "中文"),
        AppLanguage("ja", "日本語"),
        AppLanguage("ko", "한국어"),
    )

    /** Currently selected language tag, or null when following the system language. */
    fun currentTag(): String? {
        val locales = AppCompatDelegate.getApplicationLocales()
        if (locales.isEmpty) return null
        val lang = locales[0]?.language ?: return null
        // Android reports Indonesian with the legacy code "in".
        return if (lang == "in") "id" else lang
    }

    fun apply(tag: String?) {
        val list = if (tag == null) LocaleListCompat.getEmptyLocaleList() else LocaleListCompat.forLanguageTags(tag)
        AppCompatDelegate.setApplicationLocales(list)
    }
}
