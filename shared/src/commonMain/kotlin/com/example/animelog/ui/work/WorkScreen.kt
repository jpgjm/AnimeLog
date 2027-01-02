package com.example.animelog.ui.work

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.animelog.data.annict.AnnictHosts
import com.example.animelog.data.annict.RatingState
import com.example.animelog.data.annict.StatusState
import com.example.animelog.data.annict.SynopsisResult
import com.example.animelog.data.annict.WorkDetail
import com.example.animelog.resources.Res
import com.example.animelog.resources.ic_arrow_back
import com.example.animelog.resources.ic_check_circle
import com.example.animelog.resources.ic_edit_note
import com.example.animelog.resources.ic_open_in_new
import com.example.animelog.ui.components.LoadingState
import com.example.animelog.ui.components.MessageState
import com.example.animelog.ui.components.WorkImage
import com.example.animelog.ui.components.satisfactionText
import com.example.animelog.ui.components.workMeta
import com.example.animelog.ui.writePlainText
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.vectorResource

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WorkScreen(viewModel: WorkViewModel, annictId: Int, onBack: () -> Unit) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val uri = LocalUriHandler.current
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    val copyTitle: (String) -> Unit = { text ->
        scope.launch {
            clipboard.writePlainText(text)
            viewModel.titleCopied(text)
        }
    }

    state.message?.let { msg ->
        LaunchedEffect(msg.id) {
            snackbar.showSnackbar(msg.text)
            viewModel.messageShown(msg.id)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(state.detail?.title ?: "", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(vectorResource(Res.drawable.ic_arrow_back), contentDescription = "Back") } },
                actions = {
                    IconButton(onClick = { uri.openUri("${AnnictHosts.WEB}/works/$annictId") }) {
                        Icon(vectorResource(Res.drawable.ic_open_in_new), contentDescription = "Open on Annict")
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { pad ->
        val detail = state.detail
        when {
            detail != null -> LazyColumn(Modifier.padding(pad).fillMaxSize()) {
                header(detail, state, viewModel, copyTitle)
                links(detail, annictId) { uri.openUri(it) }
                synopsis(state.synopsis, viewModel::loadSynopsis)
                episodes(detail, viewModel)
                people(detail)
            }
            state.loading -> LoadingState(Modifier.padding(pad))
            else -> MessageState(state.error ?: "", Modifier.padding(pad), onRetry = viewModel::load)
        }
    }

    state.record?.let { draft ->
        AlertDialog(
            onDismissRequest = viewModel::dismissRecord,
            title = { Text("Record ${draft.episode.label}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("ratingState", style = MaterialTheme.typography.labelLarge)
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        RatingState.entries.forEach { r ->
                            FilterChip(
                                selected = draft.ratingState == r,
                                onClick = { viewModel.setRating(if (draft.ratingState == r) null else r) },
                                label = { Text(r.label) },
                            )
                        }
                    }
                    OutlinedTextField(
                        state = viewModel.commentField,
                        label = { Text("Comment (optional)") },
                        lineLimits = TextFieldLineLimits.MultiLine(minHeightInLines = 2, maxHeightInLines = 6),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                if (draft.sending) CircularProgressIndicator(Modifier.size(24.dp))
                else TextButton(onClick = viewModel::sendRecord) { Text("Record") }
            },
            dismissButton = { TextButton(onClick = viewModel::dismissRecord, enabled = !draft.sending) { Text("Cancel") } },
        )
    }
}

private fun LazyListScope.header(detail: WorkDetail, state: WorkUiState, viewModel: WorkViewModel, onCopyTitle: (String) -> Unit) {
    item(key = "header") {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                WorkImage(state.pageImageUrl ?: detail.imageUrl, Modifier.size(width = 120.dp, height = 168.dp))
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    // Japanese (Annict title), kana, romaji (titleRo or AniList), English (AniList; hidden when none).
                    // A tap on any of them copies that text.
                    CopyableTitle(detail.title, MaterialTheme.typography.titleLarge, MaterialTheme.colorScheme.onSurface, onCopyTitle)
                    detail.titleKana?.takeIf { it.isNotBlank() }?.let {
                        CopyableTitle(it, MaterialTheme.typography.bodySmall, MaterialTheme.colorScheme.onSurfaceVariant, onCopyTitle)
                    }
                    state.titleRomaji?.let { CopyableTitle(it, MaterialTheme.typography.bodyMedium, MaterialTheme.colorScheme.onSurface, onCopyTitle) }
                    state.titleEnglish?.let { CopyableTitle(it, MaterialTheme.typography.bodyMedium, MaterialTheme.colorScheme.onSurface, onCopyTitle) }
                    Text(workMeta(detail.media, detail.seasonName, detail.seasonYear, detail.episodesCount), style = MaterialTheme.typography.bodyMedium)
                    satisfactionText(detail.satisfactionRate)?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
                    Text(
                        "${detail.watchersCount} watchers \u00b7 ${detail.reviewsCount} reviews",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Text("viewerStatusState", style = MaterialTheme.typography.labelLarge)
            Row(
                Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                StatusState.entries.forEach { s ->
                    FilterChip(
                        selected = (detail.viewerStatusState ?: StatusState.NO_STATE) == s,
                        enabled = !state.updatingStatus,
                        onClick = { viewModel.setStatus(s) },
                        label = { Text(s.label) },
                    )
                }
                if (state.updatingStatus) CircularProgressIndicator(Modifier.size(20.dp))
            }
            detail.image?.copyright?.takeIf { it.isNotBlank() }?.let {
                Text("Image: $it", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** One title row of the header. A tap copies [text]; the ripple follows the text's own bounds. */
@Composable
private fun CopyableTitle(text: String, style: TextStyle, color: Color, onCopy: (String) -> Unit) {
    Text(
        text,
        style = style,
        color = color,
        modifier = Modifier
            .clip(MaterialTheme.shapes.extraSmall)
            .clickable(onClickLabel = "Copy", role = Role.Button) { onCopy(text) },
    )
}

private fun LazyListScope.links(detail: WorkDetail, annictId: Int, open: (String) -> Unit) {
    val links = listOfNotNull(
        detail.officialSiteUrl?.takeIf { it.isNotBlank() }?.let { "Official site" to it },
        detail.wikipediaUrl?.takeIf { it.isNotBlank() }?.let { "Wikipedia" to it },
        "Annict" to "${AnnictHosts.WEB}/works/$annictId",
    )
    item(key = "links") {
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp)) {
            links.forEach { (label, url) ->
                TextButton(onClick = { open(url) }) {
                    Icon(vectorResource(Res.drawable.ic_open_in_new), contentDescription = null, Modifier.size(18.dp))
                    Text(label, Modifier.padding(start = 6.dp))
                }
            }
        }
    }
}

private fun LazyListScope.synopsis(state: SynopsisUiState, onRetry: () -> Unit) {
    item(key = "synopsis") {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Synopsis", style = MaterialTheme.typography.titleMedium)
            when (state) {
                SynopsisUiState.Loading -> CircularProgressIndicator(Modifier.size(24.dp))
                is SynopsisUiState.Failed -> Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(state.error, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                    OutlinedButton(onClick = onRetry) { Text("Retry") }
                }
                is SynopsisUiState.Loaded -> when (val r = state.result) {
                    SynopsisResult.None -> Text(
                        "Annict has no synopsis for this work.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    is SynopsisResult.Found -> {
                        Text(r.synopsis.text, style = MaterialTheme.typography.bodyMedium)
                        r.synopsis.source?.let {
                            Text("Source: $it", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}

private fun LazyListScope.episodes(detail: WorkDetail, viewModel: WorkViewModel) {
    val eps = detail.episodes.nodes
    if (eps.isEmpty()) return
    item(key = "episodes-title") { SectionTitle("Episodes") }
    items(eps, key = { "ep-${it.id}" }) { ep ->
        ListItem(
            supportingContent = if (ep.viewerRecordsCount > 0) {
                { Text(if (ep.viewerRecordsCount == 1) "Recorded once" else "Recorded ${ep.viewerRecordsCount} times") }
            } else null,
            leadingContent = if (ep.viewerDidTrack) {
                { Icon(vectorResource(Res.drawable.ic_check_circle), contentDescription = "Watched", tint = MaterialTheme.colorScheme.primary) }
            } else null,
            trailingContent = {
                IconButton(onClick = { viewModel.openRecord(ep) }) {
                    Icon(vectorResource(Res.drawable.ic_edit_note), contentDescription = "Record ${ep.label}")
                }
            },
        ) { Text(ep.label, maxLines = 2, overflow = TextOverflow.Ellipsis) }
    }
}

private fun LazyListScope.people(detail: WorkDetail) {
    val casts = detail.casts.nodes
    val staffs = detail.staffs.nodes
    if (casts.isNotEmpty()) {
        item(key = "casts-title") { HorizontalDivider(); SectionTitle("Cast") }
        items(casts.withIndex().toList(), key = { "cast-${it.index}" }) { (_, c) ->
            ListItem(supportingContent = { Text(c.name) }) { Text(c.character.name) }
        }
    }
    if (staffs.isNotEmpty()) {
        item(key = "staffs-title") { HorizontalDivider(); SectionTitle("Staff") }
        items(staffs.withIndex().toList(), key = { "staff-${it.index}" }) { (_, s) ->
            ListItem(supportingContent = { Text(s.roleText) }) { Text(s.name) }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(start = 16.dp, top = 16.dp, bottom = 4.dp))
}
