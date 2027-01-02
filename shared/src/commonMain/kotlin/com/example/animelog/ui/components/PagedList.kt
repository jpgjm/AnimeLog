package com.example.animelog.ui.components

import com.example.animelog.data.annict.Page
import com.example.animelog.log.AppLog
import com.example.animelog.ui.toUserText
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** A list loaded page by page with a cursor (GraphQL connections). */
data class PagedListState<T>(
    val items: List<T> = emptyList(),
    val loading: Boolean = false,
    val loadingMore: Boolean = false,
    val error: String? = null,
    val nextCursor: String? = null,
    /** True after the first page arrived (an empty list then means "no results"). */
    val loaded: Boolean = false,
) {
    val canLoadMore: Boolean get() = nextCursor != null && !loading && !loadingMore
}

/**
 * Loads pages of [T] in [scope]. [reload] replaces the list (cancels a running load), [loadMore] appends.
 * Shared by the search, season and library ViewModels.
 */
class PagedLoader<T>(
    private val scope: CoroutineScope,
    private val tag: String,
    private val fetch: suspend (cursor: String?) -> Page<T>,
) {
    private val _state = MutableStateFlow(PagedListState<T>())
    val state: StateFlow<PagedListState<T>> = _state.asStateFlow()
    private var job: Job? = null

    fun reload() {
        job?.cancel()
        _state.value = PagedListState(loading = true)
        job = scope.launch { load(null) }
    }

    fun loadMore() {
        val s = _state.value
        if (!s.canLoadMore) return
        _state.update { it.copy(loadingMore = true, error = null) }
        job = scope.launch { load(s.nextCursor) }
    }

    /** Replaces one item (after a status change) without reloading. */
    fun updateItems(transform: (List<T>) -> List<T>) = _state.update { it.copy(items = transform(it.items)) }

    fun clear() {
        job?.cancel()
        _state.value = PagedListState()
    }

    private suspend fun load(cursor: String?) {
        try {
            val page = fetch(cursor)
            AppLog.d(tag, "page: ${page.items.size} items, more=${page.nextCursor != null}")
            _state.update {
                it.copy(
                    items = if (cursor == null) page.items else it.items + page.items,
                    nextCursor = page.nextCursor,
                    loading = false, loadingMore = false, loaded = true, error = null,
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            AppLog.w(tag, "load failed: ${e::class.simpleName}: ${e.message}")
            _state.update { it.copy(loading = false, loadingMore = false, error = e.toUserText()) }
        }
    }
}
