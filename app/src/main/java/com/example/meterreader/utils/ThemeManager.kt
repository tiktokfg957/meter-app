package com.example.meterreader.utils

import android.content.Context
import androidx.appcompat.app.AppCompatDelegate

object ThemeManager {
    const val PREFS_NAME = "settings"
    const val KEY_THEME = "theme"

    const val THEME_LIGHT = "light"
    const val THEME_DARK = "dark"
    const val THEME_SYSTEM = "system"

    fun normalizeTheme(theme: String?): String {
        return when (theme) {
            THEME_LIGHT -> THEME_LIGHT
            THEME_DARK -> THEME_DARK
            else -> THEME_SYSTEM
        }
    }

    fun getSavedTheme(context: Context): String {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return normalizeTheme(prefs.getString(KEY_THEME, THEME_SYSTEM))
    }

    fun nightModeFor(theme: String): Int {
        return when (normalizeTheme(theme)) {
            THEME_LIGHT -> AppCompatDelegate.MODE_NIGHT_NO
            THEME_DARK -> AppCompatDelegate.MODE_NIGHT_YES
            else -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
        }
    }

    fun applyTheme(theme: String) {
        val mode = nightModeFor(theme)
        // Skip the call when the mode is already set. This prevents extra work
        // on every screen start and avoids unnecessary activity recreation.
        if (AppCompatDelegate.getDefaultNightMode() != mode) {
            AppCompatDelegate.setDefaultNightMode(mode)
        }
    }

    fun applySavedTheme(context: Context) {
        applyTheme(getSavedTheme(context))
    }

    fun saveTheme(context: Context, theme: String): String {
        val safeTheme = normalizeTheme(theme)
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        // commit() writes the value to disk before the activity is recreated.
        prefs.edit().putString(KEY_THEME, safeTheme).commit()
        applyTheme(safeTheme)
        return safeTheme
    }
}
