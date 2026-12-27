package com.example.meterreader

import android.content.Context
import android.content.SharedPreferences
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import com.example.meterreader.utils.ThemeManager

abstract class BaseActivity : AppCompatActivity() {

    protected lateinit var prefs: SharedPreferences

    override fun onCreate(savedInstanceState: Bundle?) {
        ThemeManager.applySavedTheme(this)
        prefs = getSharedPreferences(ThemeManager.PREFS_NAME, Context.MODE_PRIVATE)
        super.onCreate(savedInstanceState)
    }
}
