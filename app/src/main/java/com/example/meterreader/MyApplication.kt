package com.example.meterreader

import android.app.Application
import com.yandex.mobile.ads.common.MobileAds

class MyApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        MobileAds.initialize(this) {}
    }
}
