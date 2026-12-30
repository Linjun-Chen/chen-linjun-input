// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import android.app.LocaleManager
import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.os.LocaleList
import androidx.activity.ComponentActivity
import java.util.Locale

internal object UiLanguage {
    private const val PREFERENCES = "unified_ui"
    private const val KEY = "language"

    fun selection(context: Context): String =
        if (Build.VERSION.SDK_INT >= 33) {
            context.getSystemService(LocaleManager::class.java).applicationLocales.toLanguageTags()
        } else {
            context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE).getString(KEY, "").orEmpty()
        }

    fun set(activity: ComponentActivity, tag: String) {
        if (tag == selection(activity)) return
        if (Build.VERSION.SDK_INT >= 33) {
            activity.getSystemService(LocaleManager::class.java).applicationLocales = LocaleList.forLanguageTags(tag)
        } else {
            activity.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE).edit().putString(KEY, tag).apply()
            activity.recreate()
        }
    }

    @JvmStatic
    fun contextFor(context: Context): Context {
        val selected = selection(context)
        if (selected.isEmpty()) return context
        val locales = LocaleList.forLanguageTags(selected)
        val current = context.resources.configuration
        if (locales == current.locales) return context
        return context.createConfigurationContext(Configuration(current).apply { setLocales(locales) })
    }

    fun usesChinese(context: Context): Boolean {
        val tag = selection(context).substringBefore(',')
        val locale = if (tag.isEmpty()) context.resources.configuration.locales[0] else Locale.forLanguageTag(tag)
        return locale?.language == "zh"
    }

    @JvmStatic
    fun text(context: Context, chinese: String, english: String): String =
        if (usesChinese(context)) chinese else english
}

abstract class LocalizedActivity : ComponentActivity() {
    override fun attachBaseContext(newBase: Context) = super.attachBaseContext(UiLanguage.contextFor(newBase))
}
