package com.example.animelog.ui.library

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.animelog.ui.components.PagedListContent
import com.example.animelog.ui.components.WorkRow

@Composable
fun LibraryTab(viewModel: LibraryViewModel, onOpenWork: (Int) -> Unit, modifier: Modifier = Modifier) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val images by viewModel.images.collectAsStateWithLifecycle()
    // Coming back from a detail screen or another tab: statuses and next episodes may have changed
    LifecycleResumeEffect(Unit) {
        viewModel.onResumed()
        onPauseOrDispose { }
    }
    Column(modifier) {
        Row(
            Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            LibraryViewModel.filters.forEach { s ->
                FilterChip(selected = state.state == s, onClick = { viewModel.select(s) }, label = { Text(s.label) })
            }
        }
        PagedListContent(
            state = state.list,
            emptyText = "No works with the status \"${state.state.label}\".",
            onLoadMore = viewModel::loadMore,
            onRetry = viewModel::retry,
            key = { it.work.annictId },
        ) { item ->
            WorkRow(
                item.work,
                imageUrl = images[item.work.annictId] ?: item.work.imageUrl,
                onShown = { viewModel.requestImage(item.work.annictId) },
                onClick = { onOpenWork(item.work.annictId) },
                supporting = item.nextEpisode?.let { "Next: ${it.label}" },
            )
        }
    }
}
