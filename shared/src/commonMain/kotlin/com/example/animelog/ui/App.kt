package com.example.animelog.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import coil3.EventListener
import coil3.ImageLoader
import coil3.annotation.ExperimentalCoilApi
import coil3.compose.setSingletonImageLoaderFactory
import coil3.network.ktor3.KtorNetworkFetcherFactory
import coil3.request.ErrorResult
import coil3.request.ImageRequest
import com.example.animelog.AppGraph
import com.example.animelog.log.AppLog
import com.example.animelog.ui.theme.AppTheme

/** The shared UI for Android and iOS. */
@OptIn(ExperimentalCoilApi::class)
@Composable
fun App(graph: AppGraph) {
    // Images (official-site og:image etc.) through the same Ktor client
    setSingletonImageLoaderFactory { context ->
        ImageLoader.Builder(context)
            .components { add(KtorNetworkFetcherFactory(httpClient = graph.http)) }
            .eventListener(ImageLog)
            .build()
    }
    LaunchedEffect(Unit) { graph.auth.restore() }
    AppTheme {
        AppNavigation(graph)
    }
}

/** Logs failed image loads (host and error only; the in-app Logs screen shows them). */
private object ImageLog : EventListener() {
    override fun onError(request: ImageRequest, result: ErrorResult) {
        val url = request.data.toString()
        val host = url.substringAfter("://").substringBefore('/')
        AppLog.w("Image", "failed $host: ${result.throwable::class.simpleName}: ${result.throwable.message?.take(120)}")
    }
}
