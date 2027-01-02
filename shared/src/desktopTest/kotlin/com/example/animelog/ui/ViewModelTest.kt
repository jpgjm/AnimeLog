package com.example.animelog.ui

import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import com.example.animelog.FakeAnnict
import com.example.animelog.VIEWER_OK
import com.example.animelog.awaitUntil
import com.example.animelog.data.annict.AnnictGraphQlClient
import com.example.animelog.data.annict.Page
import com.example.animelog.data.annict.RatingState
import com.example.animelog.data.annict.StatusState
import com.example.animelog.data.annict.WorkImageRepository
import com.example.animelog.data.annict.WorkPageRepository
import com.example.animelog.data.auth.AuthRepository
import com.example.animelog.data.auth.AuthState
import com.example.animelog.data.works.WorksRepository
import com.example.animelog.json
import com.example.animelog.platform.InMemorySecureStore
import com.example.animelog.ui.components.PagedLoader
import com.example.animelog.ui.signin.SignInViewModel
import com.example.animelog.ui.work.SynopsisUiState
import com.example.animelog.ui.work.WorkViewModel
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import java.util.Collections
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

private const val DETAIL = """{"data":{"searchWorks":{"nodes":[{"id":"W1","annictId":1,"title":"Work 1","media":"TV","episodesCount":2,
  "watchersCount":5,"reviewsCount":0,"viewerStatusState":"NO_STATE",
  "episodes":{"nodes":[{"id":"E1","annictId":11,"numberText":"#1","title":"Start","viewerDidTrack":false,"viewerRecordsCount":0}]},
  "casts":{"nodes":[]},"staffs":{"nodes":[]}}]}}}"""

@OptIn(ExperimentalCoroutinesApi::class)
class ViewModelTest {
    // viewModelScope runs on Main.immediate; UnconfinedTestDispatcher keeps that "runs at once" order (bug-hunting-tests 5)
    @BeforeTest fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())
    @AfterTest fun tearDown() = Dispatchers.resetMain()

    // ---- sign-in: waiting x (second tap, Cancel, failure)

    @Test
    fun secondTapWhileWaitingSendsTheTokenOnce() = runBlocking {
        val gate = CompletableDeferred<Unit>()
        val api = FakeAnnict { _, _ -> runBlocking { gate.await() }; json(VIEWER_OK) }
        val auth = AuthRepository(api.client, InMemorySecureStore())
        val vm = SignInViewModel(auth)
        vm.tokenField.setTextAndPlaceCursorAtEnd("pat")
        vm.signInWithPersonalAccessToken()
        vm.signInWithPersonalAccessToken()
        assertTrue(vm.uiState.value.inProgress)
        gate.complete(Unit)
        awaitUntil(message = { auth.state.value.toString() }) { auth.state.value is AuthState.SignedIn && !vm.uiState.value.inProgress }
        assertEquals(1, api.sent.size)
    }

    @Test
    fun cancelWhileWaitingShowsNoErrorAndANewAttemptWorks() = runBlocking {
        val gate = CompletableDeferred<Unit>()
        var calls = 0
        val api = FakeAnnict { _, _ -> if (calls++ == 0) runBlocking { gate.await() }; json(VIEWER_OK) }
        val auth = AuthRepository(api.client, InMemorySecureStore())
        val vm = SignInViewModel(auth)
        vm.tokenField.setTextAndPlaceCursorAtEnd("pat")
        vm.signInWithPersonalAccessToken()
        awaitUntil { calls == 1 }
        vm.cancel()
        assertTrue(!vm.uiState.value.inProgress)
        assertNull(vm.uiState.value.message, "a cancel is not an error")
        gate.complete(Unit)
        delay(200)
        assertTrue(auth.state.value !is AuthState.SignedIn, "a cancelled attempt must not sign in")
        // and a new attempt still works
        vm.signInWithPersonalAccessToken()
        awaitUntil(message = { auth.state.value.toString() }) { auth.state.value is AuthState.SignedIn }
    }

    @Test
    fun failedTokenShowsOneMessageAndEndsProgress() = runBlocking {
        val api = FakeAnnict { _, _ -> json("{}", HttpStatusCode.Unauthorized) }
        val vm = SignInViewModel(AuthRepository(api.client, InMemorySecureStore()))
        vm.tokenField.setTextAndPlaceCursorAtEnd("bad")
        vm.signInWithPersonalAccessToken()
        awaitUntil(message = { vm.uiState.value.toString() }) { vm.uiState.value.message != null && !vm.uiState.value.inProgress }
        val id = vm.uiState.value.message!!.id
        vm.messageShown(id)
        assertNull(vm.uiState.value.message)
    }

    @Test
    fun emptyTokenShowsAMessageAndSendsNothing() = runBlocking {
        val api = FakeAnnict { _, _ -> json(VIEWER_OK) }
        val vm = SignInViewModel(AuthRepository(api.client, InMemorySecureStore()))
        vm.signInWithPersonalAccessToken()
        awaitUntil { vm.uiState.value.message != null }
        assertEquals("Enter a token.", vm.uiState.value.message!!.text)
        assertEquals(0, api.sent.size)
    }

    // ---- work detail: synopsis failure, record (double tap, failure), status

    private fun workVm(handler: (path: String, body: String) -> Pair<HttpStatusCode, String>): Pair<WorkViewModel, FakeAnnict> {
        val api = FakeAnnict { req, body -> val (st, text) = handler(req.url.encodedPath, body); json(text, st) }
        val works = WorksRepository(AnnictGraphQlClient(api.client) { "tok" }) {}
        val pages = WorkPageRepository(api.client)
        val images = WorkImageRepository(api.client, pages, CoroutineScope(SupervisorJob() + Dispatchers.Default))
        return WorkViewModel(1, works, pages, images, com.example.animelog.data.anilist.AniListRepository(api.client)) to api
    }

    @Test
    fun synopsisFailureDoesNotHideTheDetail() = runBlocking {
        val (vm, _) = workVm { path, _ -> if (path == "/graphql") HttpStatusCode.OK to DETAIL else HttpStatusCode.InternalServerError to "" }
        awaitUntil(message = { vm.uiState.value.toString() }) { vm.uiState.value.detail != null && vm.uiState.value.synopsis is SynopsisUiState.Failed }
        assertNull(vm.uiState.value.error)
    }

    @Test
    fun doubleTapOnRecordSendsOneRecord() = runBlocking {
        val gate = CompletableDeferred<Unit>()
        val (vm, api) = workVm { path, body ->
            when {
                path != "/graphql" -> HttpStatusCode.NotFound to ""
                "CreateRecord" in body -> { runBlocking { gate.await() }; HttpStatusCode.OK to """{"data":{"createRecord":{"record":{"id":"R1"}}}}""" }
                else -> HttpStatusCode.OK to DETAIL
            }
        }
        awaitUntil { vm.uiState.value.detail != null }
        val ep = vm.uiState.value.detail!!.episodes.nodes.single()
        vm.openRecord(ep)
        vm.setRating(RatingState.GOOD)
        vm.sendRecord()
        vm.sendRecord()
        vm.dismissRecord() // ignored while sending
        assertNotNull(vm.uiState.value.record)
        gate.complete(Unit)
        awaitUntil(message = { vm.uiState.value.toString() }) { vm.uiState.value.record == null }
        assertEquals(1, api.graphQlOps().count { it == "CreateRecord" })
        val after = vm.uiState.value.detail!!.episodes.nodes.single()
        assertTrue(after.viewerDidTrack && after.viewerRecordsCount == 1, after.toString())
        assertTrue(vm.uiState.value.message!!.text.startsWith("Recorded"))
    }

    @Test
    fun failedRecordKeepsTheDialogAndTheComment() = runBlocking {
        val (vm, _) = workVm { path, body ->
            when {
                path != "/graphql" -> HttpStatusCode.NotFound to ""
                "CreateRecord" in body -> HttpStatusCode.OK to """{"data":null,"errors":[{"message":"Episode not found"}]}"""
                else -> HttpStatusCode.OK to DETAIL
            }
        }
        awaitUntil { vm.uiState.value.detail != null }
        vm.openRecord(vm.uiState.value.detail!!.episodes.nodes.single())
        vm.commentField.setTextAndPlaceCursorAtEnd("Canci\u00f3n")
        vm.sendRecord()
        awaitUntil(message = { vm.uiState.value.toString() }) { vm.uiState.value.message != null }
        val draft = assertNotNull(vm.uiState.value.record)
        assertTrue(!draft.sending)
        assertEquals("Canci\u00f3n", vm.commentField.text.toString())
        assertTrue(!vm.uiState.value.detail!!.episodes.nodes.single().viewerDidTrack)
    }

    @Test
    fun statusChangeUsesTheNodeIdAndIgnoresTheSameStatus() = runBlocking {
        val (vm, api) = workVm { path, body ->
            when {
                path != "/graphql" -> HttpStatusCode.NotFound to ""
                "UpdateStatus" in body -> HttpStatusCode.OK to """{"data":{"updateStatus":{"work":{"id":"W1","viewerStatusState":"WATCHING"}}}}"""
                else -> HttpStatusCode.OK to DETAIL
            }
        }
        awaitUntil { vm.uiState.value.detail != null }
        vm.setStatus(StatusState.NO_STATE) // already the status
        vm.setStatus(StatusState.WATCHING)
        awaitUntil(message = { vm.uiState.value.toString() }) { vm.uiState.value.detail?.viewerStatusState == StatusState.WATCHING && !vm.uiState.value.updatingStatus }
        assertEquals(1, api.graphQlOps().count { it == "UpdateStatus" })
        assertTrue("\"workId\":\"W1\"" in api.sent.first { "UpdateStatus" in it.body }.body)
    }

    @Test
    fun copiedTitleShowsAMessageForEachTap() = runBlocking {
        val (vm, _) = workVm { path, _ -> if (path == "/graphql") HttpStatusCode.OK to DETAIL else HttpStatusCode.NotFound to "" }
        awaitUntil { vm.uiState.value.detail != null }
        vm.titleCopied("R\u00f6bin")
        val first = assertNotNull(vm.uiState.value.message)
        assertEquals("Copied: R\u00f6bin", first.text)
        vm.titleCopied("R\u00f6bin") // the same row again: a new id, so the snackbar shows again
        val second = assertNotNull(vm.uiState.value.message)
        assertTrue(second.id != first.id)
        vm.messageShown(first.id) // the replaced snackbar's late callback must not clear the new one
        assertEquals(second.id, vm.uiState.value.message?.id)
    }

    // ---- paged lists: loading more x (reload, second loadMore, failure)

    @Test
    fun reloadDuringLoadMoreDropsTheOldPage() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
        val slow = CompletableDeferred<Unit>()
        val calls = Collections.synchronizedList(mutableListOf<String?>())
        var generation = 0
        val loader = PagedLoader<String>(scope, "test") { cursor ->
            calls += cursor
            if (cursor == "c1") slow.await()
            Page(listOf("g$generation-${cursor ?: "first"}"), if (cursor == null) "c1" else null)
        }
        loader.reload()
        awaitUntil { loader.state.value.items.isNotEmpty() }
        loader.loadMore()
        loader.loadMore() // ignored while loading more
        generation = 1
        loader.reload()
        slow.complete(Unit)
        delay(100)
        assertEquals(listOf("g1-first"), loader.state.value.items, loader.state.value.toString())
        assertEquals(listOf<String?>(null, "c1", null), calls.toList())
        scope.cancel()
    }

    @Test
    fun failedLoadMoreKeepsTheItems() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
        val loader = PagedLoader<String>(scope, "test") { cursor ->
            if (cursor != null) error("offline")
            Page(listOf("a"), "c1")
        }
        loader.reload()
        awaitUntil { loader.state.value.loaded }
        loader.loadMore()
        awaitUntil { loader.state.value.error != null }
        val s = loader.state.value
        assertEquals(listOf("a"), s.items)
        assertTrue(!s.loadingMore && s.canLoadMore, s.toString())
        scope.cancel()
    }

    // ---- season list: each API page asks for the matching website page

    @Test
    fun seasonListAsksForSeasonPagesOneAndTwo() = runBlocking {
        val page = { cursor: String? -> if (cursor == null) """{"data":{"searchWorks":{"nodes":[],"pageInfo":{"hasNextPage":true,"endCursor":"c1"}}}}"""
            else """{"data":{"searchWorks":{"nodes":[],"pageInfo":{"hasNextPage":false,"endCursor":null}}}}""" }
        val api = FakeAnnict { req, body ->
            if (req.url.encodedPath == "/graphql") json(page(if ("\"after\":\"c1\"" in body) "c1" else null)) else json("<html></html>")
        }
        val works = WorksRepository(AnnictGraphQlClient(api.client) { "tok" }) {}
        val images = WorkImageRepository(api.client, WorkPageRepository(api.client), CoroutineScope(SupervisorJob() + Dispatchers.Default))
        val vm = com.example.animelog.ui.seasons.SeasonViewModel(works, images, kotlinx.datetime.LocalDate(2026, 12, 31))
        val collector = launch { vm.uiState.collect { } } // WhileSubscribed: updates only while collected
        awaitUntil { vm.uiState.value.list.loaded }
        vm.loadMore()
        val pages = { api.sent.filter { it.path.startsWith("/works/20") }.map { "${it.path}?${it.query}" } }
        awaitUntil(message = { pages().toString() }) { pages().size == 2 }
        assertEquals(setOf("/works/2026-autumn?page=1", "/works/2026-autumn?page=2"), pages().toSet())
        vm.next()
        awaitUntil(message = { pages().toString() }) { "/works/2027-winter?page=1" in pages() }
        collector.cancel()
    }

    // ---- detail titles: titleRo x AniList (found / no english / failure / no malAnimeId)

    private fun detailWith(titleRo: String?, malAnimeId: String?) = DETAIL
        .replace("\"title\":\"Work 1\"", "\"title\":\"Work 1\"" + (titleRo?.let { ",\"titleRo\":\"$it\"" } ?: "") + (malAnimeId?.let { ",\"malAnimeId\":\"$it\"" } ?: ""))

    private fun titlesVm(titleRo: String?, malAnimeId: String?, aniList: () -> Pair<HttpStatusCode, String>): Pair<WorkViewModel, FakeAnnict> =
        workVm { path, _ ->
            when (path) {
                "/graphql" -> HttpStatusCode.OK to detailWith(titleRo, malAnimeId)
                "", "/" -> aniList() // https://graphql.anilist.co has an empty path
                else -> HttpStatusCode.NotFound to ""
            }
        }

    private fun aniListCalls(api: FakeAnnict) = api.sent.count { it.path.isEmpty() || it.path == "/" }

    private val gundam = """{"data":{"Media":{"idMal":49828,"title":{"romaji":"Kidou Senshi Gundam: Suisei no Majo","english":"Mobile Suit Gundam: The Witch from Mercury"}}}}"""

    @Test
    fun romajiAndEnglishFromAniListWhenAnnictHasNoTitleRo() = runBlocking {
        val (vm, _) = titlesVm(null, "49828") { HttpStatusCode.OK to gundam }
        awaitUntil(message = { vm.uiState.value.toString() }) { vm.uiState.value.titleEnglish != null }
        assertEquals("Kidou Senshi Gundam: Suisei no Majo", vm.uiState.value.titleRomaji)
        assertEquals("Mobile Suit Gundam: The Witch from Mercury", vm.uiState.value.titleEnglish)
    }

    @Test
    fun annictsTitleRoWinsOverAniListRomaji() = runBlocking {
        val (vm, _) = titlesVm("Kidou Senshi Gundam Suisei no Majo (Annict)", "49828") { HttpStatusCode.OK to gundam }
        awaitUntil(message = { vm.uiState.value.toString() }) { vm.uiState.value.titleEnglish != null }
        assertEquals("Kidou Senshi Gundam Suisei no Majo (Annict)", vm.uiState.value.titleRomaji)
        assertEquals("Mobile Suit Gundam: The Witch from Mercury", vm.uiState.value.titleEnglish)
    }

    @Test
    fun noEnglishTitleHidesTheLine() = runBlocking {
        val (vm, api) = titlesVm(null, "1") { HttpStatusCode.OK to """{"data":{"Media":{"title":{"romaji":"Romaji Only","english":null}}}}""" }
        awaitUntil(message = { vm.uiState.value.toString() }) { vm.uiState.value.titleRomaji != null }
        delay(50)
        assertNull(vm.uiState.value.titleEnglish)
        assertEquals(1, aniListCalls(api))
    }

    @Test
    fun aniListFailureLeavesTheDetailAndShowsNoMessage() = runBlocking {
        val (vm, api) = titlesVm(null, "49828") { HttpStatusCode.InternalServerError to "" }
        awaitUntil { vm.uiState.value.detail != null && aniListCalls(api) == 1 }
        delay(100)
        val s = vm.uiState.value
        assertTrue(s.titleRomaji == null && s.titleEnglish == null && s.error == null && s.message == null, s.toString())
    }

    @Test
    fun noMalAnimeIdAsksAniListNothing() = runBlocking {
        val (vm, api) = titlesVm(null, null) { HttpStatusCode.OK to gundam }
        awaitUntil { vm.uiState.value.detail != null }
        delay(100)
        assertEquals(0, aniListCalls(api))
        assertNull(vm.uiState.value.titleEnglish)
    }
}
