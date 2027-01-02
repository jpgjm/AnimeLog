package com.example.animelog.platform

import platform.UIKit.UIDevice

actual fun platformDescription(): String {
    val d = UIDevice.currentDevice
    return "${d.systemName} ${d.systemVersion}, ${d.model}"
}

// stdout reaches the device console; the in-app log screen is the main way to read logs without a Mac
actual fun platformLog(level: String, tag: String, message: String) = println("$level $tag: $message")

actual val platformName: String = "iOS"
