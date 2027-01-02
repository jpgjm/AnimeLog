package com.example.animelog.data.annict

import kotlinx.serialization.Serializable

/** Annict StatusState values (GraphQL enum). */
enum class StatusState(val label: String) {
    NO_STATE("No status"),
    WANNA_WATCH("Wanna watch"),
    WATCHING("Watching"),
    WATCHED("Watched"),
    ON_HOLD("On hold"),
    STOP_WATCHING("Stop watching"),
}

/** Annict RatingState values (GraphQL enum) for createRecord. */
enum class RatingState(val label: String) {
    GREAT("Great"),
    GOOD("Good"),
    AVERAGE("Average"),
    BAD("Bad"),
}

/** One work in a list (search, season, library). [id] is the GraphQL node ID, [annictId] the numeric ID. */
@Serializable
data class WorkSummary(
    val id: String,
    val annictId: Int,
    val title: String,
    val seasonName: String? = null,
    val seasonYear: Int? = null,
    val media: String,
    val episodesCount: Int,
    val watchersCount: Int,
    /** Average of the episodes' satisfaction, 0-100 (null when nobody rated). */
    val satisfactionRate: Double? = null,
    val viewerStatusState: StatusState? = null,
    val image: WorkImage? = null,
) {
    val imageUrl: String? get() = image?.recommendedImageUrl?.takeIf { it.isNotBlank() }
}

@Serializable
data class WorkImage(
    val recommendedImageUrl: String? = null,
    val copyright: String? = null,
)

@Serializable
data class EpisodeItem(
    val id: String,
    val annictId: Int,
    val numberText: String? = null,
    val title: String? = null,
    val viewerDidTrack: Boolean = false,
    val viewerRecordsCount: Int = 0,
) {
    val label: String get() = listOfNotNull(numberText, title).joinToString(" ").ifBlank { "Episode $annictId" }
}

@Serializable
data class CastItem(val name: String, val character: NamedItem)

@Serializable
data class StaffItem(val name: String, val roleText: String)

@Serializable
data class NamedItem(val name: String)

/** Everything the detail screen shows from the GraphQL API (the synopsis comes from the web page). */
@Serializable
data class WorkDetail(
    val id: String,
    val annictId: Int,
    val title: String,
    val titleKana: String? = null,
    /** Romaji title. Often empty (none of the 150 works of 2026-autumn had one on 2026-12-31). */
    val titleRo: String? = null,
    /** MyAnimeList ID, used to look up the English and romaji titles on AniList. */
    val malAnimeId: String? = null,
    val seasonName: String? = null,
    val seasonYear: Int? = null,
    val media: String,
    val episodesCount: Int,
    val watchersCount: Int,
    val reviewsCount: Int,
    val satisfactionRate: Double? = null,
    val viewerStatusState: StatusState? = null,
    val noEpisodes: Boolean = false,
    val officialSiteUrl: String? = null,
    val wikipediaUrl: String? = null,
    val twitterUsername: String? = null,
    val image: WorkImage? = null,
    val episodes: Nodes<EpisodeItem> = Nodes(),
    val casts: Nodes<CastItem> = Nodes(),
    val staffs: Nodes<StaffItem> = Nodes(),
) {
    val imageUrl: String? get() = image?.recommendedImageUrl?.takeIf { it.isNotBlank() }
}

@Serializable
data class Nodes<T>(val nodes: List<T> = emptyList(), val pageInfo: PageInfo? = null)

@Serializable
data class PageInfo(val hasNextPage: Boolean = false, val endCursor: String? = null)

@Serializable
data class LibraryItem(val work: WorkSummary, val nextEpisode: EpisodeItem? = null)

@Serializable
data class Viewer(val username: String, val name: String, val avatarUrl: String? = null)

/** A page of results with the cursor for the next one. */
data class Page<T>(val items: List<T>, val nextCursor: String?)

/** The synopsis from the work page and the source line Annict shows under it. */
data class Synopsis(val text: String, val source: String?)

/** Errors the UI shows. */
sealed class AnnictException(message: String) : Exception(message) {
    /** 401: the token was revoked or deleted. */
    class Unauthorized : AnnictException("Annict rejected the access token. Sign in again.")
    /** 429 even after waiting Retry-After once. */
    class RateLimited(retryAfterSeconds: Long?) :
        AnnictException("Annict's rate limit was reached." + (retryAfterSeconds?.let { " Try again in $it s." } ?: ""))
    class Http(status: Int) : AnnictException("Annict returned HTTP $status.")
    class GraphQl(message: String) : AnnictException(message)
}
