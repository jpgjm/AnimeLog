package com.example.animelog.data

import com.example.animelog.FakeAnnict
import com.example.animelog.awaitUntil
import com.example.animelog.data.annict.WorkImageRepository
import com.example.animelog.data.annict.WorkPageRepository
import com.example.animelog.data.season.Season
import com.example.animelog.data.season.SeasonName
import com.example.animelog.json
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** States: season page not asked / in flight / arrived / failed; work page in flight / failed. */
class WorkImageRepositoryTest {
    private val img = "https://image.annict.com/sig"
    private val autumn = Season(2026, SeasonName.AUTUMN)
    private fun card(id: Int) = """<div class="c-work-card"><a href="/works/$id"><picture><img src="$img/w$id.jpg"></picture></a></div>"""
    private fun workPage(id: Int?) = if (id == null) "<html></html>" else """<html><head><meta property="og:image" content="$img/og$id.jpg"></head></html>"""

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    @AfterTest fun tearDown() = scope.cancel()

    private var seasonGate: CompletableDeferred<Unit>? = null
    private var workGate: CompletableDeferred<Unit>? = null
    private var seasonStatus = HttpStatusCode.OK
    private var workFails = 0
    private val inFlight = AtomicInteger(0)
    private var maxInFlight = 0
    private val noImage = setOf(9)

    private val api = FakeAnnict { req, _ ->
        val path = req.url.encodedPath
        when {
            path == "/works/2026-autumn" -> {
                seasonGate?.await()
                if (seasonStatus != HttpStatusCode.OK) json("", seasonStatus)
                else json("<html><body>${card(1)}${card(2)}</body></html>")
            }
            path.startsWith("/works/") -> {
                val n = inFlight.incrementAndGet(); synchronized(this) { if (n > maxInFlight) maxInFlight = n }
                try {
                    workGate?.await()
                    if (workFails > 0) { workFails--; json("", HttpStatusCode.InternalServerError) }
                    else { val id = path.removePrefix("/works/").toInt(); json(workPage(id.takeIf { it !in noImage })) }
                } finally { inFlight.decrementAndGet() }
            }
            else -> json("", HttpStatusCode.NotFound)
        }
    }
    private val repo = WorkImageRepository(api.client, WorkPageRepository(api.client), scope)
    private fun workPageFetches() = api.sent.count { it.path.matches(Regex("/works/\\d+")) }

    @Test
    fun rowsOnTheSeasonPageNeedNoWorkPage() = runBlocking {
        repo.loadSeasonPage(autumn, 1)
        repo.request(1); repo.request(2)
        awaitUntil(message = { repo.images.value.toString() }) { repo.images.value.size == 2 }
        delay(100)
        assertEquals("$img/w1.jpg", repo.images.value[1])
        assertEquals(0, workPageFetches())
    }

    @Test
    fun rowAskedWhileTheSeasonPageIsInFlightWaitsForIt() = runBlocking {
        seasonGate = CompletableDeferred()
        repo.loadSeasonPage(autumn, 1)
        repo.request(1) // on the season page
        repo.request(3) // not on it
        delay(100)
        assertEquals(0, workPageFetches(), "nothing may be fetched before the season page arrives")
        seasonGate!!.complete(Unit)
        awaitUntil(message = { repo.images.value.toString() }) { 3 in repo.images.value && 1 in repo.images.value }
        assertEquals(listOf("/works/3"), api.sent.map { it.path }.filter { it.matches(Regex("/works/\\d+")) })
        assertEquals("$img/og3.jpg", repo.images.value[3])
    }

    @Test
    fun theSameSeasonPageIsFetchedOnce() = runBlocking {
        repo.loadSeasonPage(autumn, 1)
        repo.loadSeasonPage(autumn, 1)
        awaitUntil { repo.images.value.size == 2 }
        delay(50)
        assertEquals(1, api.sent.count { it.path == "/works/2026-autumn" })
    }

    @Test
    fun failedSeasonPageIsTriedAgainAndRowsStillGetImages() = runBlocking {
        seasonStatus = HttpStatusCode.ServiceUnavailable
        repo.loadSeasonPage(autumn, 1)
        repo.request(1)
        awaitUntil(message = { repo.images.value.toString() }) { 1 in repo.images.value }
        assertEquals("$img/og1.jpg", repo.images.value[1], "falls back to the work page")
        seasonStatus = HttpStatusCode.OK
        repo.loadSeasonPage(autumn, 1)
        awaitUntil { 2 in repo.images.value }
        assertEquals(2, api.sent.count { it.path == "/works/2026-autumn" })
    }

    @Test
    fun repeatedRequestsForOneRowFetchOnce() = runBlocking {
        workGate = CompletableDeferred()
        repeat(20) { repo.request(5) } // recomposition of a row
        delay(100)
        workGate!!.complete(Unit)
        awaitUntil { 5 in repo.images.value }
        delay(50)
        repo.request(5) // known now: no fetch
        delay(50)
        assertEquals(1, workPageFetches())
    }

    @Test
    fun failedWorkPageIsAskedAgainNextTime() = runBlocking {
        workFails = 1
        repo.request(6)
        awaitUntil { workPageFetches() == 1 && api.sent.isNotEmpty() }
        delay(100)
        assertTrue(6 !in repo.images.value, "a failure must not be remembered as 'no image'")
        repo.request(6)
        awaitUntil { 6 in repo.images.value }
        assertEquals("$img/og6.jpg", repo.images.value[6])
    }

    @Test
    fun workWithoutAnAnnictImageIsRememberedAsNull() = runBlocking {
        repo.request(9)
        awaitUntil { 9 in repo.images.value }
        assertEquals(null, repo.images.value[9])
        repo.request(9)
        delay(50)
        assertEquals(1, workPageFetches())
    }

    @Test
    fun atMostThreeWorkPagesAtATime() = runBlocking {
        workGate = CompletableDeferred()
        (10 until 20).forEach { repo.request(it) }
        delay(200)
        assertEquals(3, inFlight.get(), "only 3 in flight while blocked")
        workGate!!.complete(Unit)
        awaitUntil(message = { repo.images.value.toString() }) { (10 until 20).all { it in repo.images.value } }
        assertEquals(3, maxInFlight)
    }
}
