package com.example.meterreader

import android.app.Application
import com.example.meterreader.utils.ReminderManager
import com.example.meterreader.utils.ThemeManager
import com.yandex.mobile.ads.common.YandexAds

class MyApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        ThemeManager.applySavedTheme(this)
        ReminderManager.migrateLegacyWork(this)
        YandexAds.initialize(this) {}
    }
}
