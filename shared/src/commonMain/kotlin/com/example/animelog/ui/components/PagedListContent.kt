package com.example.animelog.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

/** Centered message with an optional retry button (empty and error states). */
@Composable
fun MessageState(text: String, modifier: Modifier = Modifier, onRetry: (() -> Unit)? = null) {
    Column(
        modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(text, textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (onRetry != null) OutlinedButton(onClick = onRetry, modifier = Modifier.padding(top = 16.dp)) { Text("Retry") }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun LoadingState(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) { LoadingIndicator() }
}

/**
 * A paged list: loading / error / empty states, items with dividers, and the next page loaded when the
 * last rows come into view. [header] scrolls with the list.
 */
@Composable
fun <T> PagedListContent(
    state: PagedListState<T>,
    emptyText: String,
    onLoadMore: () -> Unit,
    onRetry: () -> Unit,
    key: (T) -> Any,
    modifier: Modifier = Modifier,
    header: (LazyListScope.() -> Unit)? = null,
    item: @Composable (T) -> Unit,
) {
    when {
        state.loading && state.items.isEmpty() -> Column(modifier) { LazyColumn { header?.invoke(this) }; LoadingState() }
        state.error != null && state.items.isEmpty() ->
            Column(modifier) { LazyColumn { header?.invoke(this) }; MessageState(state.error, onRetry = onRetry) }
        state.loaded && state.items.isEmpty() -> Column(modifier) { LazyColumn { header?.invoke(this) }; MessageState(emptyText) }
        else -> {
            val listState = rememberLazyListState()
            val nearEnd by remember {
                derivedStateOf {
                    val last = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
                    last >= listState.layoutInfo.totalItemsCount - 5
                }
            }
            LaunchedEffect(nearEnd, state.canLoadMore) { if (nearEnd && state.canLoadMore) onLoadMore() }
            LazyColumn(modifier.fillMaxSize(), state = listState) {
                header?.invoke(this)
                itemsIndexed(state.items, key = { _, it -> key(it) }) { i, it ->
                    if (i > 0) HorizontalDivider(Modifier.padding(start = 96.dp))
                    item(it)
                }
                if (state.loadingMore) {
                    item { Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() } }
                }
                if (state.error != null && state.items.isNotEmpty()) {
                    item { MessageState(state.error, Modifier.padding(8.dp), onRetry = onRetry) }
                }
            }
        }
    }
}
