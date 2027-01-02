package com.example.animelog

import com.example.animelog.data.annict.createAnnictHttpClient
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.HttpRequestData
import io.ktor.client.request.HttpResponseData
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import io.ktor.http.content.OutgoingContent
import io.ktor.http.content.TextContent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.util.Collections

/** A recorded request: path and body text. */
data class Sent(val method: String, val path: String, val body: String, val authorization: String?, val query: String = "")

/** An HTTP client on MockEngine that records every request. */
class FakeAnnict(private val handler: suspend MockRequestHandleScope.(HttpRequestData, String) -> HttpResponseData) {
    val sent: MutableList<Sent> = Collections.synchronizedList(mutableListOf())
    val client: HttpClient = createAnnictHttpClient(
        HttpClient(MockEngine { req ->
            val body = when (val c = req.body) {
                is TextContent -> c.text
                is OutgoingContent.ByteArrayContent -> c.bytes().decodeToString()
                else -> ""
            }
            sent += Sent(req.method.value, req.url.encodedPath, body, req.headers[HttpHeaders.Authorization], req.url.encodedQuery)
            handler(req, body)
        }),
    )
    fun count(path: String) = sent.count { it.path == path }
    fun graphQlOps(): List<String> = sent.filter { it.path == "/graphql" }
        .map { Regex("""(query|mutation) (\w+)""").find(it.body)?.groupValues?.get(2) ?: "?" }
}

fun MockRequestHandleScope.json(text: String, status: HttpStatusCode = HttpStatusCode.OK, headers: Map<String, String> = emptyMap()) =
    respond(text, status, headersOf(*(headers + mapOf(HttpHeaders.ContentType to "application/json")).map { it.key to listOf(it.value) }.toTypedArray()))

const val VIEWER_OK = """{"data":{"viewer":{"username":"robin","name":"R\u00f6bin","avatarUrl":null}}}"""

/** Waits in real time (MockEngine answers on its own threads, so virtual time can't be used). */
suspend fun awaitUntil(timeoutMs: Long = 5_000, message: () -> String = { "condition" }, condition: () -> Boolean) =
    withContext(Dispatchers.Default) {
        try {
            withTimeout(timeoutMs) { while (!condition()) delay(10) }
        } catch (e: Exception) {
            throw AssertionError("timed out waiting for ${message()}", e)
        }
    }
