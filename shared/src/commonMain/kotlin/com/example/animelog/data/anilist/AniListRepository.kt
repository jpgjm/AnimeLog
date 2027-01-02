package com.example.animelog.data.anilist

import com.example.animelog.data.annict.AnnictException
import com.example.animelog.data.annict.annictJson
import com.example.animelog.data.annict.withRateLimitRetry
import com.example.animelog.log.AppLog
import io.ktor.client.HttpClient
import io.ktor.client.request.accept
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject

private const val TAG = "AniList"

/** AniList's `title { romaji english }` for one work. Either can be null. */
data class AniListTitles(val romaji: String?, val english: String?)

/**
 * English and romaji titles from AniList (https://graphql.anilist.co, no key), looked up by the
 * MyAnimeList ID that Annict has (`Work.malAnimeId`). Annict's own English title field (titleEn) often holds romaji, and
 * `titleRo` is often empty, so AniList is the source for English.
 *
 * - `english` is null when AniList has no official English title.
 * - Used only by the detail screen, one work at a time, cached in memory for the process.
 * - Limits (2026-12-31): 90 requests/min normally, 30/min while AniList is degraded (`x-ratelimit-limit: 30`);
 *   429 waits Retry-After once. Terms: free for non-commercial use; no bulk collection or storage.
 */
class AniListRepository(private val http: HttpClient) {
    companion object {
        const val ENDPOINT = "https://graphql.anilist.co"
        const val QUERY = """
query AniListTitles(${'$'}idMal: Int) {
  Media(idMal: ${'$'}idMal, type: ANIME) { idMal title { romaji english } }
}"""
    }

    private val cache = mutableMapOf<Int, AniListTitles?>()
    private val mutex = Mutex()

    /** Titles for [malAnimeId], or null when AniList has no work with that MyAnimeList ID. */
    suspend fun titles(malAnimeId: Int): AniListTitles? {
        mutex.withLock { if (malAnimeId in cache) return cache[malAnimeId] }
        val body = buildJsonObject {
            put("query", QUERY)
            putJsonObject("variables") { put("idMal", malAnimeId) }
        }
        val response = withRateLimitRetry {
            http.post(ENDPOINT) {
                contentType(ContentType.Application.Json)
                accept(ContentType.Application.Json)
                setBody(body.toString())
            }
        }
        AppLog.d(TAG, "Media idMal=$malAnimeId: HTTP ${response.status.value} x-ratelimit-remaining=${response.headers["x-ratelimit-remaining"]}")
        val result = when (response.status) {
            HttpStatusCode.OK -> parse(annictJson.parseToJsonElement(response.bodyAsText()).jsonObject)
            HttpStatusCode.NotFound -> null // AniList answers 404 with errors[] when no Media matches
            else -> throw AnnictException.Http(response.status.value)
        }
        mutex.withLock { cache[malAnimeId] = result }
        return result
    }

    internal fun parse(root: JsonObject): AniListTitles? {
        val media = root["data"]?.takeIf { it !is JsonNull }?.jsonObject?.get("Media")?.takeIf { it !is JsonNull }?.jsonObject ?: return null
        val title = media["title"]?.takeIf { it !is JsonNull }?.jsonObject ?: return null
        fun field(name: String) = title[name]?.takeIf { it !is JsonNull }?.jsonPrimitive?.content?.takeIf { it.isNotBlank() }
        return AniListTitles(romaji = field("romaji"), english = field("english"))
    }
}
