package com.example.animelog.ui.search

import androidx.compose.foundation.text.input.TextFieldState
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.animelog.data.annict.WorkSummary
import com.example.animelog.data.annict.WorkImageRepository
import com.example.animelog.data.works.WorksRepository
import com.example.animelog.ui.components.PagedListState
import com.example.animelog.ui.components.PagedLoader
import kotlinx.coroutines.flow.StateFlow

/** searchWorks(titles:) by the text the user submitted. */
class SearchViewModel(private val works: WorksRepository, private val workImages: WorkImageRepository) : ViewModel() {
    val queryField = TextFieldState()
    private var submitted = ""

    private val loader = PagedLoader(viewModelScope, "SearchVM") { cursor -> works.searchWorks(submitted, cursor) }
    val uiState: StateFlow<PagedListState<WorkSummary>> = loader.state

    fun search() {
        val q = queryField.text.toString().trim()
        if (q.isEmpty()) { loader.clear(); return }
        submitted = q
        loader.reload()
    }

    fun loadMore() = loader.loadMore()
    fun retry() = if (uiState.value.items.isEmpty()) search() else loader.loadMore()

    /** annictId -> Annict-hosted image (null: Annict has none, use recommendedImageUrl). */
    val images: StateFlow<Map<Int, String?>> = workImages.images

    /** Called when a row is shown. */
    fun requestImage(annictId: Int) = workImages.request(annictId)
}
