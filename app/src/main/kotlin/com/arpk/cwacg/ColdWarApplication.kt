package com.arpk.cwacg

import android.app.Application
import com.arpk.cwacg.feature.menu.BuildInfo
import dagger.hilt.android.HiltAndroidApp

@HiltAndroidApp
class ColdWarApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        BuildInfo.versionName = BuildConfig.VERSION_NAME
        BuildInfo.versionCode = BuildConfig.VERSION_CODE
    }
}
