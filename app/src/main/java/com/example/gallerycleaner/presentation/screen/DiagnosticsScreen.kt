package com.example.gallerycleaner

import com.example.gallerycleaner.ui.components.ReliefTextButton
import com.example.gallerycleaner.ui.components.ReliefChip
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.gallerycleaner.ui.components.GlassButton
import com.example.gallerycleaner.ui.components.GlassCard
import com.example.gallerycleaner.ui.components.reliefRecessed
import com.example.gallerycleaner.ui.components.rememberReliefTokens

@Composable
internal fun DiagnosticsScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current.applicationContext
    val activity = LocalContext.current
    val viewModel: DiagnosticsViewModel = viewModel { DiagnosticsViewModel() }
    val ui by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) { if (ui.snapshot == null) viewModel.collect(context) }
    LaunchedEffect(ui.shareUri) {
        ui.shareUri?.let {
            activity.startActivity(Intent.createChooser(shareIntent(it), "Bagikan laporan log"))
            viewModel.shareHandled()
        }
    }

    RestoreNav("log_filter", ui.filter.name) { saved ->
        LogFilter.values().firstOrNull { it.name == saved }?.let(viewModel::select)
    }

    val issues = ui.snapshot?.issues.orEmpty().filter { issue ->
        when (ui.filter) {
            LogFilter.RELEVANT -> issue.relevant
            LogFilter.CRASH -> issue.relevant && issue.severity != LogSeverity.WARNING
            LogFilter.WARNING -> issue.relevant && issue.severity == LogSeverity.WARNING
            LogFilter.OLD -> issue.stale && !issue.noise
            LogFilter.SYSTEM -> issue.noise
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item(contentType = "summary") { SummaryCard(ui) }
        item(contentType = "actions") {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                GlassButton(
                    text = if (ui.loading) "Mengumpulkan…" else "Kumpulkan ulang",
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { viewModel.collect(context) }
                )
                if (ui.snapshot != null) {
                    GlassButton(
                        text = "Simpan & bagikan laporan",
                        modifier = Modifier.fillMaxWidth(),
                        onClick = { viewModel.save(context) }
                    )
                }
            }
        }
        item(contentType = "filters") { FilterChips(ui.filter, viewModel::select) }
        if (ui.snapshot != null && issues.isEmpty()) {
            item(contentType = "empty") { Text("Tidak ada temuan pada saringan ini.") }
        }
        items(issues, key = { it.id }, contentType = { "issue" }) { IssueCard(it) }
    }
}

private fun shareIntent(uri: Uri): Intent = Intent(Intent.ACTION_SEND)
    .setType("text/plain")
    .putExtra(Intent.EXTRA_STREAM, uri)
    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)

@Composable
private fun SummaryCard(ui: DiagnosticsUiState) {
    GlassCard(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            val snapshot = ui.snapshot
            val relevant = snapshot?.issues.orEmpty().filter { it.relevant }
            val errors = relevant.count { it.severity != LogSeverity.WARNING }
            val warnings = relevant.size - errors
            val verdict = when {
                snapshot == null -> if (ui.loading) "Mengumpulkan log…" else "Belum ada data"
                errors > 0 -> "$errors jenis galat perlu dicek"
                warnings > 0 -> "Tanpa galat, $warnings jenis peringatan"
                else -> "Tidak ada masalah tercatat"
            }
            Text(verdict, style = MaterialTheme.typography.titleLarge)
            if (snapshot != null) {
                Text("${snapshot.collectedAt} · ${snapshot.lineCount} baris", style = MaterialTheme.typography.bodySmall)
                Text(snapshot.device, style = MaterialTheme.typography.bodySmall)
            }
            ui.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FilterChips(selected: LogFilter, onSelect: (LogFilter) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        LogFilter.entries.forEach { filter ->
            ReliefChip(
                selected = filter == selected,
                onClick = { onSelect(filter) },
                label = filter.label
            )
        }
    }
}

@Composable
private fun IssueCard(issue: LogIssue) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val clipboard = LocalClipboardManager.current
    val tokens = rememberReliefTokens()
    val color = if (issue.severity == LogSeverity.WARNING) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.error
    }
    val label = when (issue.severity) {
        LogSeverity.FATAL -> "Crash"
        LogSeverity.ERROR -> "Galat"
        LogSeverity.WARNING -> "Peringatan"
    }
    GlassCard(modifier = Modifier.fillMaxWidth(), onClick = { expanded = !expanded }) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            val age = if (issue.stale) " · versi lama" else ""
            Text("$label · ${issue.count} kali · ${issue.tag}$age", color = color, style = MaterialTheme.typography.labelLarge)
            Text(issue.title, style = MaterialTheme.typography.titleSmall)
            issue.hint?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
            issue.appFrame?.let { Text(it, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodySmall) }
            if (expanded) {
                Box(Modifier.fillMaxWidth().reliefRecessed(tokens.chip, tokens, inset = 3).padding(12.dp)) {
                    Text(issue.detail, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodySmall)
                }
                ReliefTextButton(onClick = { clipboard.setText(AnnotatedString(LogCollector.describe(issue))) }) {
                    Text("Salin temuan ini")
                }
            }
        }
    }
}
