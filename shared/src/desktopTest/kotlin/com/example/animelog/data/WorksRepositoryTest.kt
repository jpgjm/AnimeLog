package com.example.animelog.data

import com.example.animelog.FakeAnnict
import com.example.animelog.data.annict.AnnictException
import com.example.animelog.data.annict.AnnictGraphQlClient
import com.example.animelog.data.annict.RatingState
import com.example.animelog.data.annict.StatusState
import com.example.animelog.data.season.Season
import com.example.animelog.data.season.SeasonName
import com.example.animelog.data.works.WorksRepository
import com.example.animelog.json
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

class WorksRepositoryTest {
    private fun work(id: Int, status: String = "WATCHING") =
        """{"id":"W$id","annictId":$id,"title":"Work $id","seasonName":"AUTUMN","seasonYear":2026,"media":"TV","episodesCount":12,
           "watchersCount":100,"satisfactionRate":92.5,"viewerStatusState":"$status","image":{"recommendedImageUrl":""}}"""

    private var responses = ArrayDeque<Pair<HttpStatusCode, String>>()
    private val retryAfter = mutableMapOf<Int, String>()
    private val api = FakeAnnict { _, _ ->
        val n = responses.size
        val (status, body) = responses.removeFirst()
        json(body, status, retryAfter[n]?.let { mapOf("Retry-After" to it) } ?: emptyMap())
    }
    private var unauthorized = 0
    private val repo = WorksRepository(AnnictGraphQlClient(api.client) { "tok" }) { unauthorized++ }

    private fun vars(i: Int = 0) = Json.parseToJsonElement(api.sent[i].body).jsonObject["variables"]!!.jsonObject

    @Test
    fun searchSendsTitlesAndReadsThePage() = runBlocking {
        responses += HttpStatusCode.OK to """{"data":{"searchWorks":{"nodes":[${work(1)},${work(2, "SOMETHING_NEW")}],"pageInfo":{"hasNextPage":true,"endCursor":"c1"}}}}"""
        val page = repo.searchWorks("R\u00f6bin")
        assertEquals(listOf(1, 2), page.items.map { it.annictId })
        assertEquals("c1", page.nextCursor)
        assertEquals("[\"R\u00f6bin\"]", vars()["titles"].toString())
        assertEquals(StatusState.WATCHING, page.items[0].viewerStatusState)
        assertNull(page.items[1].viewerStatusState, "an enum value added by Annict later must not break the list")
        assertNull(page.items[0].imageUrl, "an empty image URL is no image")
    }

    @Test
    fun lastPageHasNoCursor() = runBlocking {
        responses += HttpStatusCode.OK to """{"data":{"searchWorks":{"nodes":[],"pageInfo":{"hasNextPage":false,"endCursor":"c9"}}}}"""
        assertNull(repo.seasonWorks(Season(2026, SeasonName.AUTUMN)).nextCursor)
        assertEquals("[\"2026-autumn\"]", vars()["seasons"].toString())
    }

    @Test
    fun detailOfAnUnknownWorkIsNull() = runBlocking {
        responses += HttpStatusCode.OK to """{"data":{"searchWorks":{"nodes":[]}}}"""
        assertNull(repo.workDetail(99999999))
    }

    @Test
    fun graphQlErrorsBecomeAMessage() = runBlocking {
        responses += HttpStatusCode.OK to """{"data":null,"errors":[{"message":"Field 'x' doesn't exist"}]}"""
        val e = assertFailsWith<AnnictException.GraphQl> { repo.searchWorks("a") }
        assertTrue("doesn't exist" in e.message!!)
    }

    @Test
    fun unauthorizedTellsTheAuthRepository() = runBlocking {
        responses += HttpStatusCode.Unauthorized to "{}"
        assertFailsWith<AnnictException.Unauthorized> { repo.searchWorks("a") }
        assertEquals(1, unauthorized)
    }

    @Test
    fun rateLimitWaitsRetryAfterOnceThenSucceeds() = runBlocking {
        retryAfter[2] = "1"
        responses += HttpStatusCode.TooManyRequests to "{}"
        responses += HttpStatusCode.OK to """{"data":{"searchWorks":{"nodes":[${work(1)}]}}}"""
        val start = System.currentTimeMillis()
        assertEquals(1, repo.searchWorks("a").items.size)
        assertTrue(System.currentTimeMillis() - start >= 1000, "must wait Retry-After")
        assertEquals(2, api.sent.size)
    }

    @Test
    fun longRetryAfterFailsAtOnceWithTheWait() = runBlocking {
        retryAfter[1] = "120"
        responses += HttpStatusCode.TooManyRequests to "{}"
        val start = System.currentTimeMillis()
        val e = assertFailsWith<AnnictException.RateLimited> { repo.searchWorks("a") }
        assertTrue(System.currentTimeMillis() - start < 1000)
        assertTrue("120" in e.message!!)
        assertEquals(1, api.sent.size)
    }

    @Test
    fun createRecordLeavesOutEmptyCommentAndNoRating() = runBlocking {
        responses += HttpStatusCode.OK to """{"data":{"createRecord":{"record":{"id":"R1"}}}}"""
        repo.createRecord("E1", null, "  ")
        val v = vars()
        assertEquals("E1", v["episodeId"]!!.jsonPrimitive.content)
        assertTrue("comment" !in v && "ratingState" !in v, v.toString())

        responses += HttpStatusCode.OK to """{"data":{"createRecord":{"record":{"id":"R2"}}}}"""
        repo.createRecord("E1", RatingState.GREAT, "Nice")
        assertEquals("GREAT", vars(1)["ratingState"]!!.jsonPrimitive.content)
    }

    @Test
    fun updateStatusReturnsAnnictsState() = runBlocking {
        responses += HttpStatusCode.OK to """{"data":{"updateStatus":{"work":{"id":"W1","viewerStatusState":"WATCHED"}}}}"""
        assertEquals(StatusState.WATCHED, repo.updateStatus("W1", StatusState.WATCHED))
        assertEquals("WATCHED", vars()["state"]!!.jsonPrimitive.content)
    }
}
