package com.example.animelog.ui.work

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.animelog.data.anilist.AniListRepository
import com.example.animelog.data.annict.EpisodeItem
import com.example.animelog.data.annict.RatingState
import com.example.animelog.data.annict.StatusState
import com.example.animelog.data.annict.WorkImageRepository
import com.example.animelog.data.annict.WorkPageRepository
import com.example.animelog.data.annict.SynopsisResult
import com.example.animelog.data.annict.WorkDetail
import com.example.animelog.data.works.WorksRepository
import com.example.animelog.log.AppLog
import com.example.animelog.ui.UserMessage
import com.example.animelog.ui.toUserText
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val TAG = "WorkVM"

sealed interface SynopsisUiState {
    data object Loading : SynopsisUiState
    data class Loaded(val result: SynopsisResult) : SynopsisUiState
    data class Failed(val error: String) : SynopsisUiState
}

/** The record dialog for one episode. */
data class RecordDraft(val episode: EpisodeItem, val ratingState: RatingState? = null, val sending: Boolean = false)

data class WorkUiState(
    val loading: Boolean = true,
    val detail: WorkDetail? = null,
    val error: String? = null,
    val synopsis: SynopsisUiState = SynopsisUiState.Loading,
    /** Annict's own image (image.annict.com) from the work page; null until loaded or when there is none. */
    val pageImageUrl: String? = null,
    /** Romaji: Annict's titleRo, else AniList's romaji (null while loading or when neither has one). */
    val titleRomaji: String? = null,
    /** English: AniList's english title; null hides the line (no official English title, or no AniList entry). */
    val titleEnglish: String? = null,
    val updatingStatus: Boolean = false,
    val record: RecordDraft? = null,
    val message: UserMessage? = null,
)

/**
 * The detail screen: GraphQL (searchWorks(annictIds:)) and the work page (synopsis and image) are fetched in parallel.
 * Status changes use updateStatus, episode records createRecord.
 */
class WorkViewModel(
    private val annictId: Int,
    private val works: WorksRepository,
    private val workPages: WorkPageRepository,
    private val workImages: WorkImageRepository,
    private val aniList: AniListRepository,
) : ViewModel() {
    private val _uiState = MutableStateFlow(WorkUiState())
    val uiState: StateFlow<WorkUiState> = _uiState.asStateFlow()
    val commentField = TextFieldState()
    private var nextMessageId = 1L

    init { load() }

    fun load() {
        _uiState.update { it.copy(loading = true, error = null) }
        viewModelScope.launch {
            try {
                val detail = works.workDetail(annictId)
                _uiState.update {
                    if (detail == null) it.copy(loading = false, error = "Annict has no work with ID $annictId.")
                    else it.copy(loading = false, detail = detail, titleRomaji = detail.titleRo?.takeIf { r -> r.isNotBlank() })
                }
                if (detail != null) loadAniListTitles(detail)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                AppLog.w(TAG, "detail $annictId: ${e.message}")
                _uiState.update { it.copy(loading = false, error = e.toUserText()) }
            }
        }
        loadSynopsis()
    }

    /** English (and romaji when Annict has none) from AniList by malAnimeId. A failure only hides the lines. */
    private fun loadAniListTitles(detail: com.example.animelog.data.annict.WorkDetail) {
        val malId = detail.malAnimeId?.trim()?.toIntOrNull() ?: run {
            AppLog.d(TAG, "work $annictId: no malAnimeId, no AniList titles")
            return
        }
        viewModelScope.launch {
            try {
                val t = aniList.titles(malId)
                AppLog.d(TAG, "work $annictId: AniList romaji=${t?.romaji != null} english=${t?.english != null}")
                _uiState.update { s -> s.copy(titleRomaji = s.titleRomaji ?: t?.romaji, titleEnglish = t?.english) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                AppLog.w(TAG, "AniList idMal=$malId: ${e::class.simpleName}: ${e.message}")
            }
        }
    }

    fun loadSynopsis() {
        _uiState.update { it.copy(synopsis = SynopsisUiState.Loading) }
        viewModelScope.launch {
            try {
                val page = workPages.getPage(annictId)
                workImages.put(annictId, page.imageUrl) // the list row shows it too
                _uiState.update { it.copy(synopsis = SynopsisUiState.Loaded(page.synopsis), pageImageUrl = page.imageUrl) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                AppLog.w(TAG, "work page $annictId: ${e.message}")
                _uiState.update { it.copy(synopsis = SynopsisUiState.Failed(e.toUserText())) }
            }
        }
    }

    fun setStatus(state: StatusState) {
        val detail = _uiState.value.detail ?: return
        if (_uiState.value.updatingStatus || detail.viewerStatusState == state) return
        _uiState.update { it.copy(updatingStatus = true) }
        viewModelScope.launch {
            try {
                val now = works.updateStatus(detail.id, state) ?: state
                _uiState.update { s -> s.copy(updatingStatus = false, detail = s.detail?.copy(viewerStatusState = now)) }
                message("Status: ${now.label}")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(updatingStatus = false) }
                message(e.toUserText())
            }
        }
    }

    fun openRecord(episode: EpisodeItem) = _uiState.update { it.copy(record = RecordDraft(episode)) }

    fun setRating(rating: RatingState?) = _uiState.update { s -> s.copy(record = s.record?.copy(ratingState = rating)) }

    fun dismissRecord() {
        if (_uiState.value.record?.sending == true) return
        _uiState.update { it.copy(record = null) }
        commentField.clearText()
    }

    fun sendRecord() {
        val draft = _uiState.value.record ?: return
        if (draft.sending) return
        _uiState.update { it.copy(record = draft.copy(sending = true)) }
        viewModelScope.launch {
            try {
                works.createRecord(draft.episode.id, draft.ratingState, commentField.text.toString())
                _uiState.update { s ->
                    s.copy(
                        record = null,
                        detail = s.detail?.let { d ->
                            d.copy(episodes = d.episodes.copy(nodes = d.episodes.nodes.map { e ->
                                if (e.id == draft.episode.id) e.copy(viewerDidTrack = true, viewerRecordsCount = e.viewerRecordsCount + 1) else e
                            }))
                        },
                    )
                }
                commentField.clearText()
                message("Recorded ${draft.episode.label}")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { s -> s.copy(record = s.record?.copy(sending = false)) }
                message(e.toUserText())
            }
        }
    }

    /** The screen put [text] (one of the title rows) on the clipboard. */
    fun titleCopied(text: String) {
        AppLog.d(TAG, "title copied (${text.length} chars)")
        message("Copied: $text")
    }

    fun messageShown(messageId: Long) = _uiState.update { s -> if (s.message?.id == messageId) s.copy(message = null) else s }

    private fun message(text: String) = _uiState.update { it.copy(message = UserMessage(nextMessageId++, text)) }
}
