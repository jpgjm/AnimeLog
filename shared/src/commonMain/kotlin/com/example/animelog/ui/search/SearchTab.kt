package com.example.animelog.ui.search

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.animelog.resources.Res
import com.example.animelog.resources.ic_search
import com.example.animelog.ui.components.MessageState
import com.example.animelog.ui.components.PagedListContent
import com.example.animelog.ui.components.WorkRow
import org.jetbrains.compose.resources.vectorResource

@Composable
fun SearchTab(viewModel: SearchViewModel, onOpenWork: (Int) -> Unit, modifier: Modifier = Modifier) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val images by viewModel.images.collectAsStateWithLifecycle()
    val keyboard = LocalSoftwareKeyboardController.current
    Column(modifier) {
        OutlinedTextField(
            state = viewModel.queryField,
            placeholder = { Text("Search titles") },
            leadingIcon = { Icon(vectorResource(Res.drawable.ic_search), contentDescription = null) },
            lineLimits = TextFieldLineLimits.SingleLine,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            onKeyboardAction = { keyboard?.hide(); viewModel.search() },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        )
        if (!state.loaded && !state.loading && state.error == null) {
            MessageState("Enter a title and press Search.")
        } else {
            PagedListContent(
                state = state,
                emptyText = "No works match this title.",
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
}
