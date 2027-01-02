package com.example.animelog.data.annict

import com.example.animelog.config.BuildConfig
import com.example.animelog.log.AppLog
import com.example.animelog.platform.platformName
import io.ktor.client.HttpClient
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.defaultRequest
import io.ktor.client.statement.HttpResponse
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.delay

private const val TAG = "AnnictHttp"

/** Hosts the app talks to (API terms: annict.com/terms/api). */
object AnnictHosts {
    const val API = "https://api.annict.com"
    const val WEB = "https://annict.com"
    const val SETTINGS_APPS = "https://annict.com/settings/apps"
    const val TERMS = "https://annict.com/terms/api"
}

/** API terms section 8 asks for the app name in User-Agent when reading the website. */
val userAgent: String = "AnimeLog/${BuildConfig.APP_VERSION} ($platformName)"

/** One client for the API and the work pages. The engine comes from the platform dependency. */
fun createAnnictHttpClient(engineClient: HttpClient = HttpClient()): HttpClient = engineClient.config {
    expectSuccess = false
    install(HttpTimeout) {
        requestTimeoutMillis = 30_000
        connectTimeoutMillis = 15_000
    }
    defaultRequest { headers.append(HttpHeaders.UserAgent, userAgent) }
}

/**
 * Sends a request and, on 429, waits Retry-After once (capped at [maxWaitSeconds]) and sends it again.
 * Annict's limits: 600/min per token+IP for the API, 300/min per IP for the website.
 */
suspend fun withRateLimitRetry(maxWaitSeconds: Long = 60, send: suspend () -> HttpResponse): HttpResponse {
    val first = send()
    if (first.status != HttpStatusCode.TooManyRequests) return first
    val wait = first.headers[HttpHeaders.RetryAfter]?.toLongOrNull()
    AppLog.w(TAG, "HTTP 429 ${first.call.request.url.encodedPath} Retry-After=$wait")
    if (wait == null || wait > maxWaitSeconds) throw AnnictException.RateLimited(wait)
    delay(wait * 1000)
    val second = send()
    if (second.status == HttpStatusCode.TooManyRequests) {
        throw AnnictException.RateLimited(second.headers[HttpHeaders.RetryAfter]?.toLongOrNull())
    }
    return second
}
