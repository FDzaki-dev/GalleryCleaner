package com.example.gallerycleaner

import com.example.gallerycleaner.ui.components.ReliefTextButton
import com.example.gallerycleaner.ui.components.ReliefChip
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.gallerycleaner.ui.components.GlassButton
import com.example.gallerycleaner.ui.components.reliefRecessed
import com.example.gallerycleaner.ui.components.rememberReliefTokens

@Composable
internal fun LogPanel(modifier: Modifier = Modifier) {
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

    SaveNav("log_filter", ui.filter.name)

    val issues = ui.snapshot?.issues.orEmpty().filter { issue ->
        when (ui.filter) {
            LogFilter.RELEVANT -> issue.relevant
            LogFilter.CRASH -> issue.relevant && issue.severity != LogSeverity.WARNING
            LogFilter.WARNING -> issue.relevant && issue.severity == LogSeverity.WARNING
            LogFilter.OLD -> issue.stale && !issue.noise
            LogFilter.SYSTEM -> issue.noise
        }
    }

    PageList(modifier) {
        item(contentType = "summary") { Summary(ui) }
        item(contentType = "actions") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (ui.snapshot != null) {
                    GlassButton(
                        text = "Simpan & bagikan laporan",
                        modifier = Modifier.fillMaxWidth(),
                        onClick = { viewModel.save(context) }
                    )
                }
                ReliefTextButton(onClick = { viewModel.collect(context) }, modifier = Modifier.fillMaxWidth()) {
                    Text(if (ui.loading) "Mengumpulkan…" else "Kumpulkan ulang")
                }
            }
        }
        item(contentType = "filters") { FilterChips(ui.filter, viewModel::select) }
        if (ui.snapshot != null && issues.isEmpty()) {
            item(contentType = "empty") {
                Text(
                    "Tidak ada temuan pada saringan ini.",
                    modifier = Modifier.fillMaxWidth().padding(vertical = 32.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center
                )
            }
        }
        items(issues, key = { it.id }, contentType = { "issue" }) { IssueCard(it) }
    }
}

private fun shareIntent(uri: Uri): Intent = Intent(Intent.ACTION_SEND)
    .setType("text/plain")
    .putExtra(Intent.EXTRA_STREAM, uri)
    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)

@Composable
private fun Summary(ui: DiagnosticsUiState) {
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
    val caption = snapshot?.let { "${it.collectedAt} · ${it.lineCount} baris\n${it.device}" }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        PageHeader(verdict, caption ?: "Potret log aplikasi saat ini.")
        ui.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    }
}

@Composable
private fun FilterChips(selected: LogFilter, onSelect: (LogFilter) -> Unit) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(LogFilter.entries, key = { it.name }, contentType = { "filter" }) { filter ->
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
    val source = remember { MutableInteractionSource() }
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
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .reliefRecessed(tokens.chip, tokens, inset = 2)
            .clickable(source, indication = null) { expanded = !expanded }
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        val age = if (issue.stale) " · versi lama" else ""
        Text("$label · ${issue.count} kali · ${issue.tag}$age", color = color, style = MaterialTheme.typography.labelMedium)
        Text(issue.title, style = MaterialTheme.typography.bodyMedium)
        issue.hint?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
        issue.appFrame?.let { Text(it, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodySmall) }
        if (expanded) {
            HorizontalDivider()
            Text(issue.detail, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodySmall)
            ReliefTextButton(onClick = { clipboard.setText(AnnotatedString(LogCollector.describe(issue))) }) {
                Text("Salin temuan ini")
            }
        }
    }
}
