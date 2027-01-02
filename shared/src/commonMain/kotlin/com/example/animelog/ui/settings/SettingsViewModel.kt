package com.example.animelog.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.animelog.config.BuildConfig
import com.example.animelog.data.auth.AuthRepository
import com.example.animelog.data.auth.AuthState
import com.example.animelog.data.auth.Session
import com.example.animelog.data.device.DeviceBuildInfo
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

data class SettingsUiState(
    val session: Session? = null,
    val appVersion: String = BuildConfig.APP_VERSION,
    val deviceInfo: String = DeviceBuildInfo.deviceInfo,
)

class SettingsViewModel(private val auth: AuthRepository) : ViewModel() {
    val uiState: StateFlow<SettingsUiState> = auth.state
        .map { SettingsUiState(session = (it as? AuthState.SignedIn)?.session) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SettingsUiState())

    fun signOut() = auth.signOut()
}
