package com.example.animelog

import com.example.animelog.data.anilist.AniListRepository
import com.example.animelog.data.annict.AnnictGraphQlClient
import com.example.animelog.data.annict.WorkImageRepository
import com.example.animelog.data.annict.WorkPageRepository
import com.example.animelog.data.annict.createAnnictHttpClient
import com.example.animelog.data.auth.AuthRepository
import com.example.animelog.data.works.WorksRepository
import com.example.animelog.platform.SecureStore
import io.ktor.client.HttpClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/**
 * The data layer, built once per platform entry point and passed to the UI (manual DI).
 * Screens never read it directly; their ViewModels do.
 */
class AppGraph internal constructor(
    secureStore: SecureStore,
    val http: HttpClient,
) {
    /** The platforms' constructor (the HTTP client type stays internal to :shared). */
    constructor(secureStore: SecureStore) : this(secureStore, createAnnictHttpClient())

    val auth = AuthRepository(http, secureStore)
    val works = WorksRepository(AnnictGraphQlClient(http) { auth.accessToken() }, auth::onUnauthorized)
    val workPages = WorkPageRepository(http)
    val aniList = AniListRepository(http)

    /** For work that outlives a screen (image fetches for list rows). */
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val workImages = WorkImageRepository(http, workPages, appScope)
}
