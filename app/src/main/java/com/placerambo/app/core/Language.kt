package com.placerambo.app.core

import android.content.Context
import android.content.res.Configuration
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import com.placerambo.app.R
import java.util.Locale

/** The website's four languages; French is the default (values/). */
enum class AppLanguage(val tag: String) {
    FR("fr"), EN("en"), AR("ar"), SO("so");

    companion object {
        fun fromTag(tag: String?): AppLanguage? = entries.firstOrNull { tag != null && tag.startsWith(it.tag) }
    }
}

/** Per-app language (AndroidX AppCompat; Android 13+ system setting, stored by AppCompat on older versions). */
object LanguageManager {
    fun set(language: AppLanguage) {
        AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(language.tag))
    }

    /** The language the UI is currently shown in, chosen like the website: saved choice, else device language, else French. */
    fun current(context: Context): AppLanguage {
        val chosen = AppCompatDelegate.getApplicationLocales()
        if (!chosen.isEmpty) AppLanguage.fromTag(chosen[0]?.language)?.let { return it }
        val device = context.resources.configuration.locales[0]?.language
        return AppLanguage.fromTag(device) ?: AppLanguage.FR
    }

    /** A language's own name ("Français", "العربية"…), read from that language's resources. */
    fun nativeName(context: Context, language: AppLanguage): String {
        val config = Configuration(context.resources.configuration).apply { setLocale(Locale.forLanguageTag(language.tag)) }
        return context.createConfigurationContext(config).getString(R.string.lang_name)
    }
}
