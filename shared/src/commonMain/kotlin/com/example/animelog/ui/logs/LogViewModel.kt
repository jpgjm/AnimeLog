package com.example.animelog.ui.logs

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.animelog.log.AppLog
import com.example.animelog.log.LogEntry
import com.example.animelog.log.LogLevel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class LogUiState(val minLevel: LogLevel = LogLevel.DEBUG, val entries: List<LogEntry> = emptyList())

class LogViewModel : ViewModel() {
    private val minLevel = MutableStateFlow(LogLevel.DEBUG)

    val uiState: StateFlow<LogUiState> = combine(minLevel, AppLog.entries) { level, all ->
        LogUiState(level, all.filter { it.level >= level })
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LogUiState())

    fun setMinLevel(level: LogLevel) { minLevel.value = level }
    fun snapshot(): String = AppLog.snapshot(minLevel.value)
    fun clear() = AppLog.clear()
}
