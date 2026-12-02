package io.github.watsonagenda.moonbell.data

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.res.Configuration
import java.util.Locale

/**
 * Per-app language without dragging in AppCompat: the choice lives in plain
 * SharedPreferences (readable synchronously in attachBaseContext) and every
 * Activity/notification resource lookup goes through [wrap].
 *
 * The default is Simplified Chinese because that is the product's primary
 * language; English and "follow system" are one tap away in Settings.
 */
object AppLanguage {
    const val SYSTEM = "system"
    const val CHINESE = "zh-CN"
    const val ENGLISH = "en-US"

    private const val PREFS = "moonbell_locale"
    private const val KEY = "language"

    fun stored(context: Context): String =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, CHINESE) ?: CHINESE

    fun set(context: Context, languageTag: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY, languageTag)
            .apply()
    }

    fun wrap(context: Context): Context {
        val tag = stored(context)
        if (tag == SYSTEM) return context
        val locale = Locale.forLanguageTag(tag)
        Locale.setDefault(locale)
        val configuration = Configuration(context.resources.configuration)
        configuration.setLocale(locale)
        configuration.setLayoutDirection(locale)
        return context.createConfigurationContext(configuration)
    }

    fun findActivity(context: Context): Activity? {
        var current: Context = context
        while (current is ContextWrapper) {
            if (current is Activity) return current
            current = current.baseContext
        }
        return null
    }
}
