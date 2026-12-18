package com.dia.record

import android.app.Activity
import android.app.LocaleManager
import android.content.Context
import android.content.res.Configuration
import android.content.res.Resources
import android.os.Build
import android.os.LocaleList
import java.util.Locale

/**
 * Язык интерфейса внутри приложения. С Android 13 его хранит система (LocaleManager,
 * он же виден в системных настройках приложения); на старых версиях — наши настройки,
 * а контекст подменяется в attachBaseContext.
 */
object AppLocale {
    private const val PREFS = "settings"
    private const val KEY = "uiLanguage"

    /** Код языка ("en", "ru", "ko") или пусто, если язык как в системе. */
    fun current(ctx: Context): String =
        if (Build.VERSION.SDK_INT >= 33) {
            // runCatching: в предпросмотре и тестах экранов службы LocaleManager нет.
            val list = runCatching { ctx.getSystemService(LocaleManager::class.java).applicationLocales }.getOrNull()
            if (list == null || list.isEmpty) "" else list[0].language
        } else ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, "")!!

    fun set(activity: Activity, tag: String) {
        if (Build.VERSION.SDK_INT >= 33) {
            // Система сама пересоздаст экраны с новым языком.
            activity.getSystemService(LocaleManager::class.java).applicationLocales =
                if (tag.isEmpty()) LocaleList.getEmptyLocaleList() else LocaleList.forLanguageTags(tag)
        } else {
            activity.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, tag).commit()
            activity.recreate()
        }
    }

    fun wrap(base: Context): Context {
        if (Build.VERSION.SDK_INT >= 33) return base
        val tag = base.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, "")!!
        val locale = if (tag.isEmpty()) Resources.getSystem().configuration.locales[0] else Locale.forLanguageTag(tag)
        Locale.setDefault(locale)
        val config = Configuration(base.resources.configuration).apply { setLocale(locale) }
        return base.createConfigurationContext(config)
    }
}
