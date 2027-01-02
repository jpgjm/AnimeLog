package com.example.animelog.data.auth

import com.example.animelog.data.annict.AnnictException
import com.example.animelog.data.annict.AnnictGraphQlClient
import com.example.animelog.data.annict.AnnictQueries
import com.example.animelog.data.annict.Viewer
import com.example.animelog.data.annict.annictJson
import com.example.animelog.data.annict.path
import com.example.animelog.log.AppLog
import com.example.animelog.platform.SecureStore
import io.ktor.client.HttpClient
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.json.decodeFromJsonElement

private const val TAG = "Auth"

/** [viewer] is null when the token is stored but the viewer query could not run (offline). */
data class Session(val viewer: Viewer?)

sealed interface AuthState {
    data object Loading : AuthState
    data object SignedOut : AuthState
    data class SignedIn(val session: Session) : AuthState
}

/**
 * Signs in with a personal access token (annict.com/settings/apps) and keeps it in [store].
 * Annict tokens don't expire (doorkeeper.rb `access_token_expires_in nil`), so there is no refresh
 * logic: a 401 means the token was deleted on Annict and the user enters a new one.
 */
class AuthRepository(
    http: HttpClient,
    private val store: SecureStore,
) {
    companion object {
        internal const val KEY_TOKEN = "access_token"
    }

    private val _state = MutableStateFlow<AuthState>(AuthState.Loading)
    val state: StateFlow<AuthState> = _state

    /**
     * The token for API calls. Kept in memory after the first read so each call doesn't decrypt it
     * (Android Keystore) on the main thread; every write and removal goes through [saveToken] / [clearToken].
     */
    private var cachedToken: String? = null
    private var tokenLoaded = false

    fun accessToken(): String? {
        if (!tokenLoaded) {
            cachedToken = store.read(KEY_TOKEN)
            tokenLoaded = true
        }
        return cachedToken
    }

    private fun saveToken(token: String) {
        store.write(KEY_TOKEN, token)
        cachedToken = token
        tokenLoaded = true
    }

    private val graphQl = AnnictGraphQlClient(http) { accessToken() }

    /** Reads the stored token and checks it once with the viewer query. */
    suspend fun restore() {
        if (_state.value != AuthState.Loading) return // once per process (App's LaunchedEffect runs again after recreation)
        if (accessToken() == null) {
            AppLog.i(TAG, "restore: signed out")
            _state.value = AuthState.SignedOut
            return
        }
        try {
            val viewer = fetchViewer()
            AppLog.i(TAG, "restore: signed in as ${viewer.username}")
            _state.value = AuthState.SignedIn(Session(viewer))
        } catch (e: AnnictException.Unauthorized) {
            AppLog.w(TAG, "restore: token rejected, signing out")
            clearToken()
            _state.value = AuthState.SignedOut
        } catch (e: Exception) {
            // Offline etc.: keep the session, the screens show their own errors
            AppLog.w(TAG, "restore: viewer check failed (${e.message}), keeping the session")
            _state.value = AuthState.SignedIn(Session(null))
        }
    }

    /** Stores [token] after Annict accepted it for the viewer query. */
    suspend fun signInWithPersonalAccessToken(token: String) {
        val trimmed = token.trim()
        require(trimmed.isNotEmpty()) { "Enter a token." }
        saveToken(trimmed)
        val viewer = try {
            fetchViewer()
        } catch (e: AnnictException.Unauthorized) {
            clearToken()
            throw SignInFailed("Annict rejected the token.")
        }
        AppLog.i(TAG, "signed in as ${viewer.username}")
        _state.value = AuthState.SignedIn(Session(viewer))
    }

    private suspend fun fetchViewer(): Viewer {
        val data = graphQl.execute(AnnictQueries.VIEWER)
        val v = data.path("viewer") ?: throw AnnictException.Unauthorized()
        return annictJson.decodeFromJsonElement<Viewer>(v)
    }

    /**
     * Removes the token from this device. A personal access token stays valid on Annict until the
     * user deletes it at annict.com/settings/apps.
     */
    fun signOut() {
        clearToken()
        AppLog.i(TAG, "signed out")
        _state.value = AuthState.SignedOut
    }

    /** Called when an API call gets 401 with the stored token. */
    fun onUnauthorized() {
        if (state.value is AuthState.SignedIn) {
            AppLog.w(TAG, "401 from the API: signing out")
            clearToken()
            _state.value = AuthState.SignedOut
        }
    }

    private fun clearToken() {
        store.remove(KEY_TOKEN)
        cachedToken = null
        tokenLoaded = true
    }
}

class SignInFailed(message: String) : Exception(message)
