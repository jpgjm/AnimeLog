package com.example.animelog.data.annict

import com.example.animelog.log.AppLog
import com.fleeksoft.ksoup.Ksoup
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

private const val TAG = "WorkPage"

/** What fetching a synopsis can end in. */
sealed interface SynopsisResult {
    data class Found(val synopsis: Synopsis) : SynopsisResult
    /** The page has no synopsis (common: about 1 in 3 popular works has one). */
    data object None : SynopsisResult
}

/** What the app reads from a work page: the synopsis and Annict's own image. */
data class WorkPage(val synopsis: SynopsisResult, val imageUrl: String?)

/**
 * Fetches https://annict.com/works/<annictId> once per work and process, for the synopsis (the API has
 * none) and the image (image.annict.com). API terms section 8 allows reading work information the API
 * lacks from the website (robots.txt and 300 requests/min per IP); section 7 allows keeping it.
 */
class WorkPageRepository(private val http: HttpClient) {
    private val cache = mutableMapOf<Int, WorkPage>()
    private val mutex = Mutex()

    suspend fun getPage(annictId: Int): WorkPage {
        mutex.withLock { cache[annictId] }?.let { return it }
        val response = withRateLimitRetry { http.get("${AnnictHosts.WEB}/works/$annictId") }
        val page = when (response.status) {
            HttpStatusCode.OK -> {
                val doc = Ksoup.parse(response.bodyAsText())
                WorkPage(
                    synopsis = SynopsisParser.parse(doc)?.let { SynopsisResult.Found(it) } ?: SynopsisResult.None,
                    imageUrl = AnnictImageParser.workPageImage(doc),
                )
            }
            HttpStatusCode.NotFound -> WorkPage(SynopsisResult.None, null)
            else -> throw AnnictException.Http(response.status.value)
        }
        AppLog.d(
            TAG,
            "work $annictId: synopsis=${(page.synopsis as? SynopsisResult.Found)?.synopsis?.text?.length ?: "none"} " +
                "image=${if (page.imageUrl != null) "yes" else "none"}",
        )
        mutex.withLock { cache[annictId] = page }
        return page
    }

    suspend fun getSynopsis(annictId: Int): SynopsisResult = getPage(annictId).synopsis
}
