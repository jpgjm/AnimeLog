package com.example.animelog.app

import android.app.Application
import com.example.animelog.AppGraph
import com.example.animelog.data.device.DeviceBuildInfo
import com.example.animelog.log.AppLog
import com.example.animelog.platform.KeystoreSecureStore

/** Builds the data layer once for the process (manual DI). */
class MainApplication : Application() {
    lateinit var graph: AppGraph
        private set

    override fun onCreate() {
        super.onCreate()
        val version = packageManager.getPackageInfo(packageName, 0).versionName
        AppLog.i("AnimeLog", "start v$version (Android) ${DeviceBuildInfo.deviceInfo}")
        graph = AppGraph(KeystoreSecureStore(this))
    }
}
