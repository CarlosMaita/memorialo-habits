package com.memorialo.app.core.i18n

import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import java.util.Locale

enum class SupportedLocale(
    val code: String,
    val nativeLabel: String,
) {
    EN("en", "English"),
    ES("es", "Español"),
    PT("pt", "Português");

    companion object {
        fun fromCode(raw: String?): SupportedLocale {
            return when (raw?.trim()?.lowercase(Locale.ROOT)?.substringBefore('-')?.substringBefore('_')) {
                "es" -> ES
                "pt" -> PT
                else -> EN
            }
        }

        fun fromSystemLocale(locale: Locale = Locale.getDefault()): SupportedLocale {
            return fromCode(locale.language)
        }
    }
}

interface LocaleApplier {
    fun apply(locale: SupportedLocale)
}

class AndroidLocaleApplier : LocaleApplier {
    override fun apply(locale: SupportedLocale) {
        AppCompatDelegate.setApplicationLocales(
            LocaleListCompat.forLanguageTags(locale.code),
        )
    }
}
