package com.example.animelog.ui.main

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.animelog.AppGraph
import com.example.animelog.resources.Res
import com.example.animelog.resources.ic_date_range
import com.example.animelog.resources.ic_search
import com.example.animelog.resources.ic_settings
import com.example.animelog.resources.ic_video_library
import com.example.animelog.ui.library.LibraryTab
import com.example.animelog.ui.library.LibraryViewModel
import com.example.animelog.ui.search.SearchTab
import com.example.animelog.ui.search.SearchViewModel
import com.example.animelog.ui.seasons.SeasonTab
import com.example.animelog.ui.seasons.SeasonViewModel
import com.example.animelog.ui.settings.SettingsTab
import com.example.animelog.ui.settings.SettingsViewModel
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.vectorResource

enum class MainTab(val label: String, val icon: DrawableResource) {
    SEASONS("Seasons", Res.drawable.ic_date_range),
    SEARCH("Search", Res.drawable.ic_search),
    LIBRARY("Library", Res.drawable.ic_video_library),
    SETTINGS("Settings", Res.drawable.ic_settings),
}

/** The signed-in home: four tabs. Each tab's ViewModel lives as long as this screen's back stack entry. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(graph: AppGraph, onOpenWork: (Int) -> Unit, onOpenLogs: () -> Unit) {
    var tab by rememberSaveable { mutableTabState() }
    Scaffold(
        topBar = { TopAppBar(title = { Text(if (tab == MainTab.SEASONS) "AnimeLog" else tab.label) }) },
        bottomBar = {
            NavigationBar {
                MainTab.entries.forEach { t ->
                    NavigationBarItem(
                        selected = tab == t,
                        onClick = { tab = t },
                        icon = { Icon(vectorResource(t.icon), contentDescription = null) },
                        label = { Text(t.label) },
                    )
                }
            }
        },
    ) { pad ->
        val m = Modifier.padding(pad)
        when (tab) {
            MainTab.SEASONS -> SeasonTab(viewModel(key = "seasons") { SeasonViewModel(graph.works, graph.workImages) }, onOpenWork, m)
            MainTab.SEARCH -> SearchTab(viewModel(key = "search") { SearchViewModel(graph.works, graph.workImages) }, onOpenWork, m)
            MainTab.LIBRARY -> LibraryTab(viewModel(key = "library") { LibraryViewModel(graph.works, graph.workImages) }, onOpenWork, m)
            MainTab.SETTINGS -> SettingsTab(viewModel(key = "settings") { SettingsViewModel(graph.auth) }, onOpenLogs, m)
        }
    }
}

private fun mutableTabState() = androidx.compose.runtime.mutableStateOf(MainTab.SEASONS)
