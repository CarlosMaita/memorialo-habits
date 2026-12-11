package com.memorialo.app.core.i18n

import android.content.Context
import android.content.res.Configuration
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

class AndroidLocaleApplier(private val context: Context) : LocaleApplier {
    private val prefs by lazy {
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    override fun apply(locale: SupportedLocale) {
        prefs.edit().putString(KEY_LOCALE, locale.code).apply()
        val current = AppCompatDelegate.getApplicationLocales().toLanguageTags()
        if (current != locale.code) {
            AppCompatDelegate.setApplicationLocales(
                LocaleListCompat.forLanguageTags(locale.code),
            )
        }
    }

    fun applySavedLocaleIfPresent() {
        val saved = prefs.getString(KEY_LOCALE, null) ?: return
        val locale = SupportedLocale.fromCode(saved)
        val current = AppCompatDelegate.getApplicationLocales().toLanguageTags()
        if (current != locale.code) {
            AppCompatDelegate.setApplicationLocales(
                LocaleListCompat.forLanguageTags(locale.code),
            )
        }
    }

    companion object {
        private const val PREFS_NAME = "memorialo_locale_prefs"
        private const val KEY_LOCALE = "preferred_locale"

        /**
         * Returns a Context wrapped with the user's configured in-app locale so background
         * components (BroadcastReceivers, Services, WorkManager, Widgets) always load
         * strings in the language selected in Settings — even on Android 12 and below.
         */
        fun createLocalizedContext(
            context: Context,
            fallbackLocaleCode: String? = null,
        ): Context {
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val savedCode = prefs.getString(KEY_LOCALE, null)
                ?: fallbackLocaleCode
                ?: AppCompatDelegate.getApplicationLocales().toLanguageTags().takeIf { it.isNotBlank() }
                ?: Locale.getDefault().language
            val targetLocale = Locale(SupportedLocale.fromCode(savedCode).code)
            val config = Configuration(context.resources.configuration)
            config.setLocale(targetLocale)
            return context.createConfigurationContext(config)
        }
    }
}
