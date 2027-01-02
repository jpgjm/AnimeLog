package com.example.animelog.platform

import android.os.Build
import android.util.Log

actual fun platformDescription(): String =
    "model=${Build.MODEL} device=${Build.DEVICE} Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT}) " +
        "manufacturer=${Build.MANUFACTURER} brand=${Build.BRAND} board=${Build.BOARD} display=${Build.DISPLAY} id=${Build.ID}"

actual fun platformLog(level: String, tag: String, message: String) {
    when (level) {
        "ERROR" -> Log.e(tag, message)
        "WARN" -> Log.w(tag, message)
        "INFO" -> Log.i(tag, message)
        else -> Log.d(tag, message)
    }
}

actual val platformName: String = "Android"
