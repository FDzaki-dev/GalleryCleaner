package com.example.gallerycleaner

import com.example.gallerycleaner.ui.components.ReliefTextButton
import com.example.gallerycleaner.ui.components.ReliefLinearProgress
import com.example.gallerycleaner.ui.components.ReliefButton
import android.text.format.Formatter
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.gallerycleaner.ui.components.GlassCard

/** Satu kartu, satu aksi utama per keadaan: status, rincian, lalu tombol. */
@Composable
internal fun UpdateCard(
    state: UpdateUiState,
    installedVersion: String,
    onCheck: () -> Unit,
    onDownload: (UpdateChecker.UpdateInfo) -> Unit,
    onInstall: (java.io.File) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val headline = when (state) {
        UpdateUiState.Idle -> stringResource(R.string.settings_update_idle)
        UpdateUiState.Checking -> stringResource(R.string.settings_update_checking)
        UpdateUiState.UpToDate -> stringResource(R.string.settings_update_uptodate)
        is UpdateUiState.Available -> stringResource(R.string.settings_update_available, state.info.tagName)
        is UpdateUiState.Downloading ->
            stringResource(R.string.settings_update_downloading, (state.progress * 100).toInt())
        is UpdateUiState.ReadyToInstall -> stringResource(R.string.settings_update_ready)
        is UpdateUiState.Error -> stringResource(R.string.settings_update_error, state.message)
    }
    val icon = when (state) {
        UpdateUiState.UpToDate, is UpdateUiState.ReadyToInstall -> Icons.Filled.Check
        is UpdateUiState.Error -> Icons.Filled.Info
        else -> Icons.Filled.Refresh
    }
    val detail = when (state) {
        is UpdateUiState.Available -> state.info.shortSummary
        is UpdateUiState.Downloading -> state.info.shortSummary
        is UpdateUiState.ReadyToInstall -> stringResource(R.string.settings_update_dialog_ready_body)
        else -> null
    }
    GlassCard(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    icon,
                    contentDescription = null,
                    modifier = Modifier.size(32.dp),
                    tint = if (state is UpdateUiState.Error) MaterialTheme.colorScheme.error
                    else MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(headline, style = MaterialTheme.typography.titleMedium)
                    Text(
                        stringResource(R.string.settings_update_installed, installedVersion),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (detail != null) Text(detail, style = MaterialTheme.typography.bodyMedium)
            if (state is UpdateUiState.Checking) ReliefLinearProgress(Modifier.fillMaxWidth())
            if (state is UpdateUiState.Downloading) {
                GrooveProgress(progress = state.progress, color = MaterialTheme.colorScheme.primary)
                Text(
                    stringResource(
                        R.string.settings_update_dialog_downloading_progress,
                        (state.progress * 100).toInt()
                    ),
                    style = MaterialTheme.typography.bodySmall
                )
            }
            val button = Modifier.fillMaxWidth().heightIn(min = 48.dp)
            when (state) {
                is UpdateUiState.Available -> ReliefButton(onClick = { onDownload(state.info) }, modifier = button) {
                    Text(
                        stringResource(R.string.settings_update_dialog_download_btn) + " (" +
                            Formatter.formatShortFileSize(context, state.info.apkSizeBytes) + ")"
                    )
                }
                is UpdateUiState.ReadyToInstall -> ReliefButton(onClick = { onInstall(state.file) }, modifier = button) {
                    Text(stringResource(R.string.settings_update_dialog_install_btn))
                }
                UpdateUiState.Idle, UpdateUiState.UpToDate, is UpdateUiState.Error ->
                    ReliefButton(onClick = onCheck, modifier = button) {
                        Text(stringResource(R.string.settings_check_update_title))
                    }
                UpdateUiState.Checking, is UpdateUiState.Downloading -> {}
            }
            if (state is UpdateUiState.Available || state is UpdateUiState.ReadyToInstall) {
                ReliefTextButton(onClick = onDismiss, modifier = button) {
                    Text(stringResource(R.string.settings_update_dialog_cancel_btn))
                }
            }
        }
    }
}
