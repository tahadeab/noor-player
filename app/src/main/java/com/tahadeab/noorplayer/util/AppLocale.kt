package com.tahadeab.noorplayer.util

import android.content.Context
import android.content.res.Configuration
import android.os.LocaleList
import java.util.Locale

/**
 * Lightweight persistence for the in-app language choice. The language is stored in
 * SharedPreferences so it can be applied in Activity.attachBaseContext before resources load.
 */
object AppLocale {
    const val SYSTEM = "system"
    const val ENGLISH = "en"
    const val ARABIC = "ar"

    private const val PREFS = "noor_player_prefs"
    private const val KEY_LANGUAGE = "language"

    fun getLanguage(context: Context): String =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_LANGUAGE, SYSTEM) ?: SYSTEM

    fun setLanguage(context: Context, language: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_LANGUAGE, language)
            .apply()
    }

    fun wrap(base: Context): Context {
        val language = getLanguage(base)
        if (language == SYSTEM) return base
        val locale = when (language) {
            ARABIC -> Locale("ar")
            ENGLISH -> Locale.ENGLISH
            else -> return base
        }
        Locale.setDefault(locale)
        val config = Configuration(base.resources.configuration)
        config.setLocale(locale)
        config.setLayoutDirection(locale)
        config.setLocales(LocaleList(locale))
        return base.createConfigurationContext(config)
    }
}
