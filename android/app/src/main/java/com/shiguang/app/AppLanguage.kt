package com.shiguang.app

import android.app.Activity
import android.app.LocaleManager
import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.os.LocaleList

/** Android 13+ shares its per-app language with system settings. */
internal enum class AppLanguage(val tag: String) {
    System(""), Simplified("zh-CN"), Traditional("zh-Hant-TW"), English("en");

    fun applyTo(activity: Activity) {
        if (current(activity) == this) return
        if (Build.VERSION.SDK_INT >= 33) {
            activity.getSystemService(LocaleManager::class.java).applicationLocales = LocaleList.forLanguageTags(tag)
        } else {
            activity.getSharedPreferences("language", 0).edit().putString("tag", tag).apply()
            activity.recreate()
        }
    }

    companion object {
        fun current(context: Context): AppLanguage {
            val tags = if (Build.VERSION.SDK_INT >= 33)
                context.getSystemService(LocaleManager::class.java).applicationLocales
            else LocaleList.forLanguageTags(context.getSharedPreferences("language", 0).getString("tag", ""))
            if (tags.isEmpty) return System
            val locale = tags[0]
            return when (locale.language) {
                "en" -> English
                "zh" -> if (locale.script == "Hant" || (locale.script.isEmpty() && locale.country in setOf("TW","HK","MO")))
                    Traditional else Simplified
                else -> System
            }
        }

        fun localized(base: Context): Context {
            if (Build.VERSION.SDK_INT >= 33) return base
            val choice = current(base)
            if (choice == System) return base
            return base.createConfigurationContext(Configuration().apply {
                setLocales(LocaleList.forLanguageTags(choice.tag))
            })
        }
    }
}
