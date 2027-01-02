package com.example.animelog.data

import com.example.animelog.data.annict.AnnictImageParser
import com.example.animelog.data.annict.WorkPageRepository
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import kotlin.test.assertEquals
import com.example.animelog.data.annict.SynopsisResult
import com.example.animelog.data.annict.createAnnictHttpClient
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertIs
import kotlin.test.assertTrue

/**
 * Reads real annict.com work pages. Opt-in: ANIMELOG_LIVE=1 ./gradlew :shared:desktopTest --tests "*LiveAnnictTest*"
 * (skipped otherwise, so normal runs and CI don't depend on the network).
 */
class LiveAnnictTest {
    @Test
    fun synopsisFromRealPages() = runBlocking {
        if (System.getenv("ANIMELOG_LIVE") != "1") return@runBlocking
        val http = createAnnictHttpClient()
        val repo = WorkPageRepository(http)
        val found = assertIs<SynopsisResult.Found>(repo.getSynopsis(2108))
        println("LIVE 2108: ${found.synopsis.text.length} chars, ${found.synopsis.text.lines().size} lines, source=${found.synopsis.source}")
        assertTrue(found.synopsis.text.lines().size >= 3 && found.synopsis.source!!.startsWith("http"))
        assertTrue("\u5168\u6587" !in found.synopsis.text, "the read-more button text must not leak in")
        // works without a synopsis on the page, and a missing work
        assertIs<SynopsisResult.None>(repo.getSynopsis(4840))
        assertIs<SynopsisResult.None>(repo.getSynopsis(99999999))
        println("LIVE none: 4840, 99999999")
        // images: the work page's og:image and a season page, both on image.annict.com and loadable
        val image = repo.getPage(16290).imageUrl!!
        assertEquals(HttpStatusCode.OK, http.get(image).status)
        val season = AnnictImageParser.seasonPageImages(http.get("https://annict.com/works/2026-autumn?page=1").bodyAsText())
        println("LIVE images: work 16290 ok, season page 1: ${season.size} images")
        assertTrue(season.size >= 20)
        assertEquals(HttpStatusCode.OK, http.get(season.values.first()).status)
    }
}
