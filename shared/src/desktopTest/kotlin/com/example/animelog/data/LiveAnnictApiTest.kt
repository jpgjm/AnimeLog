package com.example.animelog.data

import com.example.animelog.data.anilist.AniListRepository
import com.example.animelog.data.annict.AnnictGraphQlClient
import com.example.animelog.data.annict.AnnictQueries
import com.example.animelog.data.annict.StatusState
import com.example.animelog.data.annict.createAnnictHttpClient
import com.example.animelog.data.season.Season
import com.example.animelog.data.season.SeasonName
import com.example.animelog.data.works.WorksRepository
import kotlinx.coroutines.runBlocking
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * Read-only queries against the real Annict API with a personal access token, plus AniList.
 * Opt-in: ANIMELOG_TOKEN_FILE=<file holding the token> ./gradlew :shared:desktopTest --tests "*LiveAnnictApiTest*"
 * The token is read from the file and never printed. No mutations are sent.
 */
class LiveAnnictApiTest {
    @Test
    fun readOnlyQueriesAndAniListTitles() = runBlocking {
        val tokenFile = System.getenv("ANIMELOG_TOKEN_FILE") ?: return@runBlocking
        val token = File(tokenFile).readText().trim()
        val http = createAnnictHttpClient()
        val graphQl = AnnictGraphQlClient(http) { token }
        val works = WorksRepository(graphQl) { error("401 from Annict") }

        val viewer = graphQl.execute(AnnictQueries.VIEWER)
        println("LIVE Viewer: ok=${viewer.toString().contains("username")}")

        val search = works.searchWorks("\u6c34\u661f\u306e\u9b54\u5973")
        println("LIVE SearchWorks: ${search.items.size} items, next=${search.nextCursor != null}")
        val gundam = search.items.first { it.title.contains("Season1") }

        val season = works.seasonWorks(Season(2026, SeasonName.AUTUMN))
        println("LIVE SeasonWorks 2026-autumn: ${season.items.size} items, next=${season.nextCursor != null}")
        assertEquals(30, season.items.size)
        val more = works.seasonWorks(Season(2026, SeasonName.AUTUMN), season.nextCursor)
        assertTrue(more.items.none { m -> season.items.any { it.annictId == m.annictId } }, "page 2 must not repeat page 1")

        val detail = assertNotNull(works.workDetail(gundam.annictId))
        println("LIVE WorkDetail ${detail.annictId}: titleRo=${detail.titleRo?.isNotBlank() == true} malAnimeId=${detail.malAnimeId} episodes=${detail.episodes.nodes.size} casts=${detail.casts.nodes.size} staffs=${detail.staffs.nodes.size}")
        assertEquals("49828", detail.malAnimeId)

        val library = works.library(StatusState.WATCHING)
        println("LIVE Library WATCHING: ${library.items.size} items")

        val titles = assertNotNull(AniListRepository(http).titles(detail.malAnimeId!!.toInt()))
        println("LIVE AniList 49828: romaji=${titles.romaji} english=${titles.english}")
        assertEquals("Mobile Suit Gundam: The Witch from Mercury", titles.english)
    }
}
