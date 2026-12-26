package com.example.meterreader

import android.app.Application
import com.yandex.mobile.ads.common.YandexAds

class MyApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        YandexAds.initialize(this) {}
    }
}
