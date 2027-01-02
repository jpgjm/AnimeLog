package com.example.animelog.data

import com.example.animelog.FakeAnnict
import com.example.animelog.data.anilist.AniListRepository
import com.example.animelog.data.anilist.AniListTitles
import com.example.animelog.json
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Responses in the shape graphql.anilist.co returned on 2026-12-31. */
class AniListRepositoryTest {
    private var status = HttpStatusCode.OK
    private var body = """{"data":{"Media":{"idMal":49828,"title":{"romaji":"Kidou Senshi Gundam: Suisei no Majo","english":"Mobile Suit Gundam: The Witch from Mercury"}}}}"""
    private val api = FakeAnnict { _, _ -> json(body, status) }
    private val repo = AniListRepository(api.client)

    @Test
    fun sendsTheMalIdAndReadsBothTitles() = runBlocking {
        assertEquals(AniListTitles("Kidou Senshi Gundam: Suisei no Majo", "Mobile Suit Gundam: The Witch from Mercury"), repo.titles(49828))
        val sent = Json.parseToJsonElement(api.sent.single().body).jsonObject
        assertEquals("49828", sent["variables"]!!.jsonObject["idMal"].toString())
        assertTrue("Media(idMal:" in sent["query"].toString())
    }

    @Test
    fun noOfficialEnglishTitleIsNull() = runBlocking {
        body = """{"data":{"Media":{"idMal":1,"title":{"romaji":"Tsuihou Sareta","english":null}}}}"""
        assertEquals(AniListTitles("Tsuihou Sareta", null), repo.titles(1))
    }

    @Test
    fun unknownMalIdIsNullAndCached() = runBlocking {
        status = HttpStatusCode.NotFound
        body = """{"errors":[{"message":"Not Found.","status":404}],"data":{"Media":null}}"""
        assertNull(repo.titles(99999999))
        assertNull(repo.titles(99999999))
        assertEquals(1, api.sent.size, "the second lookup must come from the cache")
    }

    @Test
    fun blankTitlesAreNull() {
        assertEquals(AniListTitles(null, null), repo.parse(Json.parseToJsonElement("""{"data":{"Media":{"title":{"romaji":" ","english":""}}}}""").jsonObject))
    }
}
