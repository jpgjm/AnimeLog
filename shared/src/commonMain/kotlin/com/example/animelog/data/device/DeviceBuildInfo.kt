package com.example.animelog.data.device

import com.example.animelog.platform.platformDescription

/** One line with the device and OS build, for the start-up log and the settings screen. */
object DeviceBuildInfo {
    val deviceInfo: String by lazy { platformDescription() }
}
