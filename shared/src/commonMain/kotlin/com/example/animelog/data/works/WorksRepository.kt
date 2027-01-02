package com.example.animelog.data.works

import com.example.animelog.data.annict.AnnictException
import com.example.animelog.data.annict.AnnictGraphQlClient
import com.example.animelog.data.annict.AnnictQueries
import com.example.animelog.data.annict.LibraryItem
import com.example.animelog.data.annict.Nodes
import com.example.animelog.data.annict.Page
import com.example.animelog.data.annict.RatingState
import com.example.animelog.data.annict.StatusState
import com.example.animelog.data.annict.WorkDetail
import com.example.animelog.data.annict.WorkSummary
import com.example.animelog.data.annict.annictJson
import com.example.animelog.data.annict.firstNode
import com.example.animelog.data.annict.path
import com.example.animelog.data.season.Season
import com.example.animelog.log.AppLog
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray

private const val TAG = "Works"

/** Annict works through the GraphQL API. [onUnauthorized] signs the user out on 401. */
class WorksRepository(
    private val graphQl: AnnictGraphQlClient,
    private val onUnauthorized: () -> Unit,
) {
    companion object {
        const val PAGE_SIZE = 30
    }

    private suspend fun run(document: String, variables: JsonObject): JsonObject = try {
        graphQl.execute(document, variables)
    } catch (e: AnnictException.Unauthorized) {
        onUnauthorized()
        throw e
    }

    suspend fun searchWorks(title: String, after: String? = null): Page<WorkSummary> {
        AppLog.d(TAG, "searchWorks title=\"$title\" after=$after")
        val data = run(AnnictQueries.SEARCH_WORKS, buildJsonObject {
            putJsonArray("titles") { add(kotlinx.serialization.json.JsonPrimitive(title)) }
            put("first", PAGE_SIZE)
            after?.let { put("after", it) }
        })
        return toPage(data, "searchWorks")
    }

    suspend fun seasonWorks(season: Season, after: String? = null): Page<WorkSummary> {
        AppLog.d(TAG, "searchWorks seasons=${season.apiValue} after=$after")
        val data = run(AnnictQueries.SEASON_WORKS, buildJsonObject {
            putJsonArray("seasons") { add(kotlinx.serialization.json.JsonPrimitive(season.apiValue)) }
            put("first", PAGE_SIZE)
            after?.let { put("after", it) }
        })
        return toPage(data, "searchWorks")
    }

    suspend fun workDetail(annictId: Int): WorkDetail? {
        AppLog.d(TAG, "workDetail annictId=$annictId")
        val data = run(AnnictQueries.WORK_DETAIL, buildJsonObject {
            putJsonArray("annictIds") { add(kotlinx.serialization.json.JsonPrimitive(annictId)) }
        })
        val node = data.path("searchWorks")?.firstNode() ?: return null
        return annictJson.decodeFromJsonElement<WorkDetail>(node)
    }

    suspend fun library(state: StatusState, after: String? = null): Page<LibraryItem> {
        AppLog.d(TAG, "libraryEntries states=${state.name} after=$after")
        val data = run(AnnictQueries.LIBRARY, buildJsonObject {
            putJsonArray("states") { add(kotlinx.serialization.json.JsonPrimitive(state.name)) }
            put("first", PAGE_SIZE)
            after?.let { put("after", it) }
        })
        val conn = data.path("viewer", "libraryEntries") ?: return Page(emptyList(), null)
        val nodes = annictJson.decodeFromJsonElement<Nodes<LibraryItem>>(conn)
        return Page(nodes.nodes, nodes.pageInfo?.takeIf { it.hasNextPage }?.endCursor)
    }

    /** updateStatus. [workId] is the GraphQL node ID (WorkSummary.id). Returns the state Annict reports. */
    suspend fun updateStatus(workId: String, state: StatusState): StatusState? {
        AppLog.i(TAG, "updateStatus state=${state.name}")
        val data = run(AnnictQueries.UPDATE_STATUS, buildJsonObject {
            put("workId", workId)
            put("state", state.name)
        })
        val value = data.path("updateStatus", "work", "viewerStatusState")
        return value?.let { annictJson.decodeFromJsonElement<StatusState?>(it) }
    }

    /** createRecord: marks an episode as watched, with an optional rating and comment. */
    suspend fun createRecord(episodeId: String, ratingState: RatingState?, comment: String?) {
        AppLog.i(TAG, "createRecord ratingState=${ratingState?.name} comment=${comment?.length ?: 0} chars")
        run(AnnictQueries.CREATE_RECORD, buildJsonObject {
            put("episodeId", episodeId)
            ratingState?.let { put("ratingState", it.name) }
            comment?.takeIf { it.isNotBlank() }?.let { put("comment", it) }
        })
    }

    private fun toPage(data: JsonObject, field: String): Page<WorkSummary> {
        val conn = data.path(field) ?: return Page(emptyList(), null)
        val nodes = annictJson.decodeFromJsonElement<Nodes<WorkSummary>>(conn)
        return Page(nodes.nodes, nodes.pageInfo?.takeIf { it.hasNextPage }?.endCursor)
    }
}
