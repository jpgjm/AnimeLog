package com.example.animelog

import androidx.compose.ui.window.ComposeUIViewController
import com.example.animelog.config.BuildConfig
import com.example.animelog.data.device.DeviceBuildInfo
import com.example.animelog.log.AppLog
import com.example.animelog.platform.SecureStore
import com.example.animelog.ui.App
import platform.UIKit.UIViewController

private var graph: AppGraph? = null

/**
 * Called once from SwiftUI. [secureStore] (Keychain) is implemented in Swift
 * (iosApp/Source/App/IosPlatform.swift).
 */
fun MainViewController(secureStore: SecureStore): UIViewController {
    val g = graph ?: AppGraph(secureStore).also {
        AppLog.i("AnimeLog", "start v${BuildConfig.APP_VERSION} (iOS) ${DeviceBuildInfo.deviceInfo}")
        graph = it
    }
    return ComposeUIViewController { App(g) }
}
