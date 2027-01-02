package com.example.animelog.ui.seasons

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.animelog.data.annict.WorkSummary
import com.example.animelog.data.season.Season
import com.example.animelog.data.annict.WorkImageRepository
import com.example.animelog.data.works.WorksRepository
import com.example.animelog.ui.components.PagedListState
import com.example.animelog.ui.components.PagedLoader
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.datetime.TimeZoneContext
import kotlinx.datetime.todayIn
import kotlin.time.Clock

data class SeasonUiState(
    val season: Season,
    val current: Season,
    val list: PagedListState<WorkSummary> = PagedListState(),
)

/** searchWorks(seasons:) for one season, most-watched first. Starts at the current season. */
class SeasonViewModel(private val works: WorksRepository, private val workImages: WorkImageRepository, today: kotlinx.datetime.LocalDate = Clock.System.todayIn(TimeZoneContext.System.currentTimeZone())) : ViewModel() {
    private val current = Season.of(today)
    private val season = MutableStateFlow(current)
    private var pagesLoaded = 0
    private val loader = PagedLoader(viewModelScope, "SeasonVM") { cursor ->
        val s = season.value
        val page = if (cursor == null) 1 else pagesLoaded + 1
        // the season page on annict.com has the images of 30 works (API page n ~ website page n)
        workImages.loadSeasonPage(s, page)
        works.seasonWorks(s, cursor).also { pagesLoaded = page }
    }

    val uiState: StateFlow<SeasonUiState> = combine(season, loader.state) { s, list -> SeasonUiState(s, current, list) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SeasonUiState(current, current))

    init { loader.reload() }

    fun previous() = select(season.value.previous())
    fun next() = select(season.value.next())
    fun select(s: Season) {
        if (s == season.value) return
        season.value = s
        loader.reload()
    }
    fun loadMore() = loader.loadMore()
    fun retry() = if (loader.state.value.items.isEmpty()) loader.reload() else loader.loadMore()

    /** annictId -> Annict-hosted image (null: Annict has none, use recommendedImageUrl). */
    val images: StateFlow<Map<Int, String?>> = workImages.images

    /** Called when a row is shown. */
    fun requestImage(annictId: Int) = workImages.request(annictId)
}
