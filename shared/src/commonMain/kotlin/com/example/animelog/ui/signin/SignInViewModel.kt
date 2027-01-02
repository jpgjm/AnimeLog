package com.example.animelog.ui.signin

import androidx.compose.foundation.text.input.TextFieldState
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.animelog.data.auth.AuthRepository
import com.example.animelog.log.AppLog
import com.example.animelog.ui.UserMessage
import com.example.animelog.ui.toUserText
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val TAG = "SignInVM"

data class SignInUiState(
    /** The token is being checked with Annict (shows progress and the Cancel button). */
    val inProgress: Boolean = false,
    val message: UserMessage? = null,
)

class SignInViewModel(private val auth: AuthRepository) : ViewModel() {
    val tokenField = TextFieldState()

    private val _uiState = MutableStateFlow(SignInUiState())
    val uiState: StateFlow<SignInUiState> = _uiState.asStateFlow()

    private var job: Job? = null
    private var nextMessageId = 1L

    fun signInWithPersonalAccessToken() {
        if (_uiState.value.inProgress) return
        _uiState.update { it.copy(inProgress = true) }
        job = viewModelScope.launch {
            try {
                auth.signInWithPersonalAccessToken(tokenField.text.toString())
                // AuthRepository.state becomes SignedIn and the navigation leaves this screen
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                AppLog.w(TAG, "sign-in: ${e::class.simpleName}: ${e.message}")
                _uiState.update { it.copy(message = UserMessage(nextMessageId++, e.toUserText())) }
            } finally {
                _uiState.update { it.copy(inProgress = false) }
            }
        }
    }

    /** Stops waiting for Annict's answer. */
    fun cancel() {
        AppLog.i(TAG, "cancel")
        job?.cancel()
        job = null
        _uiState.update { it.copy(inProgress = false) }
    }

    fun messageShown(messageId: Long) = _uiState.update { s -> if (s.message?.id == messageId) s.copy(message = null) else s }
}
