package com.bahnseninstitute.android.ui.language

import android.content.res.Configuration
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import com.bahnseninstitute.android.data.remote.MediaLang
import java.util.Locale

enum class AppLanguageOption {
    System,
    English,
    Spanish,
}

object AppLanguage {
    fun currentOption(): AppLanguageOption {
        val locales = AppCompatDelegate.getApplicationLocales()
        if (locales.isEmpty) return AppLanguageOption.System
        val language = locales[0]?.language ?: return AppLanguageOption.System
        return when {
            language.equals("es", ignoreCase = true) -> AppLanguageOption.Spanish
            language.equals("en", ignoreCase = true) -> AppLanguageOption.English
            else -> AppLanguageOption.System
        }
    }

    fun isSpanish(configuration: Configuration): Boolean {
        val locale = configuration.locales[0] ?: Locale.getDefault()
        return locale.language.equals("es", ignoreCase = true)
    }

    fun isSpanish(): Boolean {
        val locales = AppCompatDelegate.getApplicationLocales()
        val locale = if (locales.isEmpty) {
            Locale.getDefault()
        } else {
            locales[0] ?: Locale.getDefault()
        }
        return locale.language.equals("es", ignoreCase = true)
    }

    fun mediaCode(): String = if (isSpanish()) MediaLang.ES else MediaLang.EN

    fun apply(option: AppLanguageOption) {
        val list = when (option) {
            AppLanguageOption.System -> LocaleListCompat.getEmptyLocaleList()
            AppLanguageOption.English -> LocaleListCompat.forLanguageTags("en")
            AppLanguageOption.Spanish -> LocaleListCompat.forLanguageTags("es")
        }
        AppCompatDelegate.setApplicationLocales(list)
    }

    fun toggleExplicit(configuration: Configuration) {
        apply(
            if (isSpanish(configuration)) AppLanguageOption.English else AppLanguageOption.Spanish,
        )
    }
}
