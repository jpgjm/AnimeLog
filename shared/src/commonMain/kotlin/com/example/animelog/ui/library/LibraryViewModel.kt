package com.example.animelog.ui.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.animelog.data.annict.LibraryItem
import com.example.animelog.data.annict.StatusState
import com.example.animelog.data.annict.WorkImageRepository
import com.example.animelog.data.works.WorksRepository
import com.example.animelog.ui.components.PagedListState
import com.example.animelog.ui.components.PagedLoader
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class LibraryUiState(val state: StatusState = StatusState.WATCHING, val list: PagedListState<LibraryItem> = PagedListState())

/** viewer.libraryEntries(states:) for one StatusState, most recently tracked first. */
class LibraryViewModel(private val works: WorksRepository, private val workImages: WorkImageRepository) : ViewModel() {
    companion object {
        /** The states the filter offers (NO_STATE has no library entries). */
        val filters = StatusState.entries.filter { it != StatusState.NO_STATE }
    }

    private val selected = MutableStateFlow(StatusState.WATCHING)
    private val loader = PagedLoader(viewModelScope, "LibraryVM") { cursor -> works.library(selected.value, cursor) }

    val uiState: StateFlow<LibraryUiState> = combine(selected, loader.state, ::LibraryUiState)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LibraryUiState())

    init { loader.reload() }

    fun select(state: StatusState) {
        if (state == selected.value) return
        selected.value = state
        loader.reload()
    }

    private var resumedOnce = false

    /** Called each time the tab is shown; reloads from the second time on (init already loaded). */
    fun onResumed() {
        if (resumedOnce) loader.reload() else resumedOnce = true
    }
    fun loadMore() = loader.loadMore()
    fun retry() = if (loader.state.value.items.isEmpty()) loader.reload() else loader.loadMore()

    /** annictId -> Annict-hosted image (null: Annict has none, use recommendedImageUrl). */
    val images: StateFlow<Map<Int, String?>> = workImages.images

    /** Called when a row is shown. */
    fun requestImage(annictId: Int) = workImages.request(annictId)
}
