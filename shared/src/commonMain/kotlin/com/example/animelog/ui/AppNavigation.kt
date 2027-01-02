package com.example.animelog.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import androidx.savedstate.serialization.SavedStateConfiguration
import com.example.animelog.AppGraph
import com.example.animelog.data.auth.AuthState
import com.example.animelog.log.AppLog
import com.example.animelog.ui.components.LoadingState
import com.example.animelog.ui.logs.LogScreen
import com.example.animelog.ui.logs.LogViewModel
import com.example.animelog.ui.main.MainScreen
import com.example.animelog.ui.signin.SignInScreen
import com.example.animelog.ui.signin.SignInViewModel
import com.example.animelog.ui.work.WorkScreen
import com.example.animelog.ui.work.WorkViewModel
import kotlinx.serialization.Serializable
import kotlinx.serialization.modules.SerializersModule
import kotlinx.serialization.modules.polymorphic
import kotlinx.serialization.modules.subclass

private const val TAG = "Nav"

@Serializable
data object SignInKey : NavKey

@Serializable
data object MainKey : NavKey

@Serializable
data class WorkKey(val annictId: Int) : NavKey

@Serializable
data object LogsKey : NavKey

/** Saving the back stack outside the JVM needs every key's serializer here (no reflection on iOS). */
private val navConfig = SavedStateConfiguration {
    serializersModule = SerializersModule {
        polymorphic(NavKey::class) {
            subclass(SignInKey::class)
            subclass(MainKey::class)
            subclass(WorkKey::class)
            subclass(LogsKey::class)
        }
    }
}

fun NavBackStack<NavKey>.open(key: NavKey) {
    if (lastOrNull() == key) return
    AppLog.d(TAG, "open $key")
    add(key)
}

/**
 * The root is the sign-in screen or the tabs, following AuthRepository.state: signing in or out
 * (or a 401 from the API) replaces the whole back stack. Back (Android back, iOS edge swipe) reaches onBack.
 */
@Composable
fun AppNavigation(graph: AppGraph) {
    val auth by graph.auth.state.collectAsStateWithLifecycle()
    if (auth is AuthState.Loading) {
        LoadingState()
        return
    }
    val root: NavKey = if (auth is AuthState.SignedIn) MainKey else SignInKey
    val backStack = rememberNavBackStack(navConfig, root)
    LaunchedEffect(root) {
        if (backStack.firstOrNull() != root) {
            AppLog.i(TAG, "root -> $root")
            backStack.clear()
            backStack.add(root)
        }
    }
    val back: () -> Unit = {
        if (backStack.size > 1) {
            AppLog.d(TAG, "back from ${backStack.last()}")
            backStack.removeAt(backStack.lastIndex)
        }
    }
    NavDisplay(
        backStack = backStack,
        onBack = back,
        entryDecorators = listOf(
            rememberSaveableStateHolderNavEntryDecorator(),
            rememberViewModelStoreNavEntryDecorator(),
        ),
        entryProvider = entryProvider {
            entry<SignInKey> {
                SignInScreen(viewModel { SignInViewModel(graph.auth) }, onOpenLogs = { backStack.open(LogsKey) })
            }
            entry<MainKey> {
                MainScreen(graph, onOpenWork = { backStack.open(WorkKey(it)) }, onOpenLogs = { backStack.open(LogsKey) })
            }
            entry<WorkKey> { key ->
                WorkScreen(viewModel { WorkViewModel(key.annictId, graph.works, graph.workPages, graph.workImages, graph.aniList) }, key.annictId, onBack = back)
            }
            entry<LogsKey> {
                LogScreen(viewModel { LogViewModel() }, onBack = back)
            }
        },
    )
}
