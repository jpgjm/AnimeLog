package com.example.animelog.ui.seasons

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.animelog.resources.Res
import com.example.animelog.resources.ic_chevron_left
import com.example.animelog.resources.ic_chevron_right
import com.example.animelog.ui.components.PagedListContent
import com.example.animelog.ui.components.WorkRow
import org.jetbrains.compose.resources.vectorResource

@Composable
fun SeasonTab(viewModel: SeasonViewModel, onOpenWork: (Int) -> Unit, modifier: Modifier = Modifier) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val images by viewModel.images.collectAsStateWithLifecycle()
    Column(modifier) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = viewModel::previous) { Icon(vectorResource(Res.drawable.ic_chevron_left), contentDescription = "Previous season") }
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(state.season.label, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
                val relation = when (state.season) {
                    state.current -> "This season"
                    state.current.next() -> "Next season"
                    state.current.previous() -> "Last season"
                    else -> null
                }
                if (relation != null) {
                    Text(relation, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    TextButton(onClick = { viewModel.select(state.current) }) { Text("Back to this season") }
                }
            }
            IconButton(onClick = viewModel::next) { Icon(vectorResource(Res.drawable.ic_chevron_right), contentDescription = "Next season") }
        }
        PagedListContent(
            state = state.list,
            emptyText = "Annict has no works for ${state.season.label} yet.",
            onLoadMore = viewModel::loadMore,
            onRetry = viewModel::retry,
            key = { it.annictId },
        ) { work ->
            WorkRow(
                work,
                imageUrl = images[work.annictId] ?: work.imageUrl,
                onShown = { viewModel.requestImage(work.annictId) },
                onClick = { onOpenWork(work.annictId) },
            )
        }
    }
}
