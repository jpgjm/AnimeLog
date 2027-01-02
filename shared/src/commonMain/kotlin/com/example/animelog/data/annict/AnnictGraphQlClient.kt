package com.example.animelog.data.annict

import com.example.animelog.log.AppLog
import io.ktor.client.HttpClient
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

private const val TAG = "AnnictGraphQl"

val annictJson = Json {
    ignoreUnknownKeys = true
    coerceInputValues = true // unknown enum values (a new StatusState) become the default (null)
    explicitNulls = false
}

/** POSTs a GraphQL document with the access token from [token] and returns `data`. */
class AnnictGraphQlClient(
    private val http: HttpClient,
    private val token: () -> String?,
) {
    suspend fun execute(document: String, variables: JsonObject = JsonObject(emptyMap())): JsonObject {
        val accessToken = token() ?: throw AnnictException.Unauthorized()
        val operation = Regex("""(query|mutation)\s+(\w+)""").find(document)?.groupValues?.get(2) ?: "?"
        val body = buildJsonObject {
            put("query", document)
            put("variables", variables)
        }
        val response = withRateLimitRetry {
            http.post("${AnnictHosts.API}/graphql") {
                bearerAuth(accessToken)
                contentType(ContentType.Application.Json)
                setBody(body.toString())
            }
        }
        val remaining = response.headers["RateLimit-Remaining"]
        AppLog.d(TAG, "$operation: HTTP ${response.status.value} RateLimit-Remaining=$remaining")
        when (response.status) {
            HttpStatusCode.OK -> Unit
            HttpStatusCode.Unauthorized -> throw AnnictException.Unauthorized()
            else -> throw AnnictException.Http(response.status.value)
        }
        val root = annictJson.parseToJsonElement(response.bodyAsText()).jsonObject
        val errors = root["errors"]
        if (errors is JsonArray && errors.isNotEmpty()) {
            val message = errors.joinToString("; ") { it.jsonObject["message"]?.jsonPrimitive?.content ?: "?" }
            AppLog.w(TAG, "$operation: errors=$message")
            throw AnnictException.GraphQl(message)
        }
        return root["data"]?.takeIf { it !is JsonNull }?.jsonObject ?: throw AnnictException.GraphQl("No data")
    }
}

/** Walks `a.b.c` in a JSON object (null when any step is missing). */
internal fun JsonObject.path(vararg keys: String): JsonElement? {
    var cur: JsonElement = this
    for (k in keys) {
        cur = (cur as? JsonObject)?.get(k) ?: return null
        if (cur is JsonNull) return null
    }
    return cur
}

internal fun JsonElement.firstNode(): JsonElement? = (this as? JsonObject)?.get("nodes")?.jsonArray?.firstOrNull()
