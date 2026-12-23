package com.example.gallerycleaner

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val STOP_TIMEOUT_MILLIS = 5_000L

/** Keadaan layar Pengaturan; nilai awalnya sama dengan bawaan SettingsStore. */
@Immutable
data class SettingsUiState(
    val themeMode: ThemeMode = ThemeMode.DARK,
    val appTheme: AppTheme = AppTheme.BURGUNDY,
    val retentionDays: Int = SettingsStore.DEFAULT_TRASH_RETENTION_DAYS,
    val reminderEnabled: Boolean = false,
    val inProgressReminderEnabled: Boolean = false,
    val hapticsEnabled: Boolean = true,
    val randomModeEnabled: Boolean = false,
    val randomCount: Int = DEFAULT_RANDOM_COUNT,
    val videoSoundEnabled: Boolean = true,
    val shareTextEnabled: Boolean = false,
    val animateButtonsEnabled: Boolean = true,
    val showTopMediaStrip: Boolean = true,
    val showFileDetails: Boolean = true,
    val showMoveFolders: Boolean = true,
    val proceedButtonOnTop: Boolean = false,
    val appLockEnabled: Boolean = false,
    val appLockDelaySeconds: Int = 0,
    val backupBeforeDeleteEnabled: Boolean = false,
)

class SettingsViewModel(private val store: SettingsStore) : ViewModel() {
    val uiState: StateFlow<SettingsUiState> = flowOf(SettingsUiState())
        .combine(store.themeModeFlow) { state, value -> state.copy(themeMode = value) }
        .combine(store.appThemeFlow) { state, value -> state.copy(appTheme = value) }
        .combine(store.trashRetentionDaysFlow) { state, value -> state.copy(retentionDays = value) }
        .combine(store.cleaningReminderEnabledFlow) { state, value -> state.copy(reminderEnabled = value) }
        .combine(store.inProgressReminderEnabledFlow) { state, value -> state.copy(inProgressReminderEnabled = value) }
        .combine(store.hapticFeedbackEnabledFlow) { state, value -> state.copy(hapticsEnabled = value) }
        .combine(store.randomModeEnabledFlow) { state, value -> state.copy(randomModeEnabled = value) }
        .combine(store.randomCountFlow) { state, value -> state.copy(randomCount = value) }
        .combine(store.videoSoundEnabledFlow) { state, value -> state.copy(videoSoundEnabled = value) }
        .combine(store.shareTextEnabledFlow) { state, value -> state.copy(shareTextEnabled = value) }
        .combine(store.animateButtonsEnabledFlow) { state, value -> state.copy(animateButtonsEnabled = value) }
        .combine(store.showTopMediaStripFlow) { state, value -> state.copy(showTopMediaStrip = value) }
        .combine(store.showFileDetailsFlow) { state, value -> state.copy(showFileDetails = value) }
        .combine(store.showMoveFoldersFlow) { state, value -> state.copy(showMoveFolders = value) }
        .combine(store.proceedButtonOnTopFlow) { state, value -> state.copy(proceedButtonOnTop = value) }
        .combine(store.appLockEnabledFlow) { state, value -> state.copy(appLockEnabled = value) }
        .combine(store.appLockDelaySecondsFlow) { state, value -> state.copy(appLockDelaySeconds = value) }
        .combine(store.backupBeforeDeleteEnabledFlow) { state, value -> state.copy(backupBeforeDeleteEnabled = value) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), SettingsUiState())

    /** Penulisan hidup di viewModelScope, jadi tidak batal saat layar ditutup. */
    fun save(write: suspend SettingsStore.() -> Unit) {
        viewModelScope.launch { store.write() }
    }
}
