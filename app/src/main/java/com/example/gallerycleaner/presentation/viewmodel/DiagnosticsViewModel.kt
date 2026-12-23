package com.example.gallerycleaner

import android.content.Context
import android.net.Uri
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException

enum class LogFilter(val label: String) {
    RELEVANT("Relevan"), CRASH("Galat"), WARNING("Peringatan"), OLD("Versi lama"), SYSTEM("Sistem")
}

@Immutable
data class DiagnosticsUiState(
    val loading: Boolean = false,
    val snapshot: LogSnapshot? = null,
    val filter: LogFilter = LogFilter.RELEVANT,
    val error: String? = null,
    val shareUri: Uri? = null
)

class DiagnosticsViewModel : ViewModel() {
    private val state = MutableStateFlow(
        DiagnosticsUiState(
            filter = LogFilter.values().firstOrNull { it.name == NavCache["log_filter"] } ?: LogFilter.RELEVANT
        )
    )
    val uiState = state.asStateFlow()

    fun collect(context: Context) {
        if (state.value.loading) return
        state.update { it.copy(loading = true, error = null) }
        viewModelScope.launch {
            try {
                val snapshot = withContext(Dispatchers.IO) { LogCollector.collect(context) }
                state.update { it.copy(loading = false, snapshot = snapshot) }
            } catch (e: IOException) {
                state.update { it.copy(loading = false, error = "Log gagal diambil: ${e.message}") }
            }
        }
    }

    fun save(context: Context) {
        val snapshot = state.value.snapshot ?: return
        viewModelScope.launch {
            try {
                val uri = withContext(Dispatchers.IO) { LogCollector.save(context, snapshot) }
                state.update { it.copy(shareUri = uri, error = null) }
            } catch (e: IOException) {
                state.update { it.copy(error = "Laporan gagal disimpan: ${e.message}") }
            }
        }
    }

    fun shareHandled() = state.update { it.copy(shareUri = null) }

    fun select(filter: LogFilter) = state.update { it.copy(filter = filter) }
}
