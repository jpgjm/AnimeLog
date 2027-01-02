package com.example.animelog.data

import com.example.animelog.FakeAnnict
import com.example.animelog.VIEWER_OK
import com.example.animelog.data.auth.AuthRepository
import com.example.animelog.data.auth.AuthState
import com.example.animelog.data.auth.SignInFailed
import com.example.animelog.json
import com.example.animelog.platform.InMemorySecureStore
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AuthRepositoryTest {
    private val store = InMemorySecureStore()
    private var viewerStatus = HttpStatusCode.OK
    private val api = FakeAnnict { req, _ ->
        when (req.url.encodedPath) {
            "/graphql" -> if (viewerStatus == HttpStatusCode.OK) json(VIEWER_OK) else json("{}", viewerStatus)
            else -> json("{}", HttpStatusCode.NotFound)
        }
    }
    private fun repo() = AuthRepository(api.client, store)

    @Test
    fun personalTokenSignsInAndIsSentAsBearer() = runBlocking {
        val r = repo()
        r.signInWithPersonalAccessToken("  pat-1  ")
        val s = assertIs<AuthState.SignedIn>(r.state.value)
        assertEquals("robin", s.session.viewer?.username)
        assertEquals("Bearer pat-1", api.sent.single().authorization)
        assertEquals("pat-1", store.read(AuthRepository.KEY_TOKEN))
    }

    @Test
    fun rejectedPersonalTokenIsNotKept() = runBlocking {
        viewerStatus = HttpStatusCode.Unauthorized
        val r = repo()
        assertFailsWith<SignInFailed> { r.signInWithPersonalAccessToken("bad") }
        assertNull(store.read(AuthRepository.KEY_TOKEN), "a rejected token must not stay stored")
        assertTrue(r.state.value !is AuthState.SignedIn)
    }

    @Test
    fun blankTokenIsNotSent() = runBlocking {
        val r = repo()
        assertFailsWith<IllegalArgumentException> { r.signInWithPersonalAccessToken("   ") }
        assertEquals(0, api.sent.size)
        assertNull(store.read(AuthRepository.KEY_TOKEN))
    }

    @Test
    fun restoreSignsInWithTheStoredToken() = runBlocking {
        store.write(AuthRepository.KEY_TOKEN, "tok")
        val r = repo()
        r.restore()
        val s = assertIs<AuthState.SignedIn>(r.state.value)
        assertEquals("robin", s.session.viewer?.username)
        assertEquals("Bearer tok", api.sent.single().authorization)
    }

    @Test
    fun restoreSignsOutWhenTheTokenWasDeletedOnAnnict() = runBlocking {
        store.write(AuthRepository.KEY_TOKEN, "old")
        viewerStatus = HttpStatusCode.Unauthorized
        val r = repo()
        r.restore()
        assertEquals(AuthState.SignedOut, r.state.value)
        assertNull(store.read(AuthRepository.KEY_TOKEN))
    }

    @Test
    fun restoreKeepsTheSessionWhenOffline() = runBlocking {
        store.write(AuthRepository.KEY_TOKEN, "tok")
        viewerStatus = HttpStatusCode.ServiceUnavailable
        val r = repo()
        r.restore()
        val s = assertIs<AuthState.SignedIn>(r.state.value)
        assertNull(s.session.viewer)
        assertEquals("tok", store.read(AuthRepository.KEY_TOKEN))
    }

    @Test
    fun restoreRunsOnce() = runBlocking {
        val r = repo()
        r.restore()
        store.write(AuthRepository.KEY_TOKEN, "tok")
        r.restore() // App's LaunchedEffect again after an activity recreation
        assertEquals(AuthState.SignedOut, r.state.value)
    }

    @Test
    fun signOutRemovesTheTokenWithoutCallingAnnict() = runBlocking {
        val r = repo()
        r.signInWithPersonalAccessToken("pat")
        val sentBefore = api.sent.size
        r.signOut()
        assertEquals(AuthState.SignedOut, r.state.value)
        assertNull(store.read(AuthRepository.KEY_TOKEN))
        assertNull(r.accessToken())
        assertEquals(sentBefore, api.sent.size, "a personal access token can't be revoked through the API")
    }

    @Test
    fun unauthorizedFromTheApiSignsOut() = runBlocking {
        val r = repo()
        r.signInWithPersonalAccessToken("pat")
        r.onUnauthorized()
        assertEquals(AuthState.SignedOut, r.state.value)
        assertNull(r.accessToken())
    }
}
