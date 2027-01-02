package com.example.animelog.data.annict

import com.example.animelog.data.season.Season
import com.example.animelog.log.AppLog
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit

private const val TAG = "WorkImage"

/**
 * Annict-hosted images (image.annict.com) for list rows, keyed by annictId.
 *
 * - A season list asks for the matching season page (https://annict.com/works/<season>?page=<n>):
 *   one request gives the images of 30 works. Its order differs from the API's, so cards are matched by id.
 * - A row whose image is still unknown (search, library, or a work on another season page) asks for its
 *   work page after any season page in flight has arrived, at most [MAX_PARALLEL] at a time.
 * - [images] maps annictId to the URL, or to null when Annict has no image (the row then falls back to
 *   the API's recommendedImageUrl). A failed fetch leaves the id unknown, so the row asks again next time.
 */
class WorkImageRepository(
    private val http: HttpClient,
    private val pages: WorkPageRepository,
    private val scope: CoroutineScope,
) {
    private companion object {
        const val MAX_PARALLEL = 3
    }

    private val _images = MutableStateFlow<Map<Int, String?>>(emptyMap())
    val images: StateFlow<Map<Int, String?>> = _images.asStateFlow()

    private val lock = Mutex()
    private val pending = mutableSetOf<Int>()
    private val seasonJobs = mutableMapOf<String, Job>()
    private val permits = Semaphore(MAX_PARALLEL)

    /** Records an image found elsewhere (the detail screen reads the same work page). */
    fun put(annictId: Int, url: String?) = _images.update { it + (annictId to url) }

    /**
     * Starts loading the images of one season page (1-based, 30 works), once per page and process.
     * Suspends only to register the load, so rows asked for afterwards wait for it instead of fetching their
     * own work pages.
     */
    suspend fun loadSeasonPage(season: Season, page: Int) {
        val key = "${season.apiValue}?page=$page"
        val job = lock.withLock {
            if (key in seasonJobs) return
            // registered before it starts (bug-hunting-tests 4.1)
            scope.launch(start = CoroutineStart.LAZY) { fetchSeasonPage(key) }.also { seasonJobs[key] = it }
        }
        job.start()
    }

    /** Asks for the image of [annictId] if it is still unknown. Safe to call on every composition of a row. */
    fun request(annictId: Int) {
        if (annictId in _images.value) return
        scope.launch {
            val waitFor = lock.withLock {
                if (annictId in _images.value || !pending.add(annictId)) return@launch
                seasonJobs.values.toList()
            }
            try {
                waitFor.joinAll() // a season page may bring this image without a request of its own
                if (annictId in _images.value) return@launch
                val url = permits.withPermit { pages.getPage(annictId).imageUrl }
                put(annictId, url)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                AppLog.w(TAG, "work $annictId: ${e::class.simpleName}: ${e.message}")
            } finally {
                lock.withLock { pending.remove(annictId) }
            }
        }
    }

    private suspend fun fetchSeasonPage(key: String) {
        try {
            val response = permits.withPermit { withRateLimitRetry { http.get("${AnnictHosts.WEB}/works/$key") } }
            if (response.status != HttpStatusCode.OK) {
                AppLog.w(TAG, "season page $key: HTTP ${response.status.value}")
                lock.withLock { seasonJobs.remove(key) } // try again next time
                return
            }
            val found = AnnictImageParser.seasonPageImages(response.bodyAsText())
            _images.update { it + found }
            AppLog.d(TAG, "season page $key: ${found.size} images")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            AppLog.w(TAG, "season page $key: ${e::class.simpleName}: ${e.message}")
            lock.withLock { seasonJobs.remove(key) }
        }
    }
}
