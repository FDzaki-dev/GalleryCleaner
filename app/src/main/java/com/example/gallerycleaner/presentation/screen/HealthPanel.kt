package com.example.gallerycleaner

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.biometric.BiometricManager
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Done
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.work.WorkerParameters
import coil.imageLoader
import com.example.gallerycleaner.ui.components.GlassButton
import com.example.gallerycleaner.ui.components.GlassCard
import com.example.gallerycleaner.ui.components.ReliefTextButton
import com.example.gallerycleaner.ui.components.reliefRaised
import com.example.gallerycleaner.ui.components.reliefRecessed
import com.example.gallerycleaner.ui.components.rememberReliefTokens
import com.example.gallerycleaner.ui.theme.themedHeading
import java.io.IOException
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import rikka.shizuku.Shizuku

private enum class DiagTab(val label: String) { LOG("Log"), PERMISSION("Izin"), SELF_TEST("Uji"), ENGINE("Mesin") }

private const val SHIZUKU_ACTION = "shizuku"
private const val SHIZUKU_REQUEST = 1
private const val KB_PER_MB = 1024
private const val LOAD_ROWS = 3
private const val MUTED_ALPHA = 0.7f
private const val DIVIDER_ALPHA = 0.14f
private const val SHIZUKU_TITLE = "Shizuku (opsional)"

private data class HealthRow(val title: String, val ok: Boolean, val detail: String, val action: String? = null)

@Composable
internal fun DiagnosticsScreen(modifier: Modifier = Modifier) {
    var tab by remember {
        mutableStateOf(DiagTab.values().firstOrNull { it.name == NavCache["diag_tab"] } ?: DiagTab.LOG)
    }
    SaveNav("diag_tab", tab.name)
    Column(modifier.fillMaxSize()) {
        DiagTabs(tab) { tab = it }
        when (tab) {
            DiagTab.LOG -> LogPanel(Modifier.weight(1f))
            DiagTab.PERMISSION -> PermissionPanel(Modifier.weight(1f))
            DiagTab.SELF_TEST -> SelfTestPanel(Modifier.weight(1f))
            DiagTab.ENGINE -> EnginePanel(Modifier.weight(1f))
        }
    }
}

/** Satu bilah bersegmen: empat tab sama lebar, yang aktif timbul dan bercentang. */
@Composable
private fun DiagTabs(selected: DiagTab, onSelect: (DiagTab) -> Unit) {
    val tokens = rememberReliefTokens()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 20.dp, top = 16.dp)
            .reliefRecessed(tokens.chip, tokens, inset = 2)
            .padding(4.dp)
            .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        DiagTab.values().forEach { tab ->
            val active = tab == selected
            val color = if (active) MaterialTheme.colorScheme.onPrimary else mutedColor()
            val surface = if (active) {
                Modifier.reliefRaised(tokens.chip, tokens, depth = 2, accent = true)
            } else {
                Modifier
            }
            Row(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .then(surface)
                    .selectable(
                        selected = active,
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        role = Role.Tab,
                        onClick = { onSelect(tab) }
                    ),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (active) {
                    Icon(Icons.Filled.Done, null, Modifier.padding(end = 4.dp).size(16.dp), color)
                }
                Text(tab.label, color = color, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
private fun mutedColor() = MaterialTheme.colorScheme.onSurface.copy(alpha = MUTED_ALPHA)

/** Susunan bersama semua tab: satu daftar gulir dengan tepi dan jarak yang sama. */
@Composable
internal fun PageList(modifier: Modifier, content: LazyListScope.() -> Unit) {
    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        content = content
    )
}

@Composable
internal fun PageHeader(title: String, caption: String) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(themedHeading(title), style = MaterialTheme.typography.titleLarge)
        Text(caption, style = MaterialTheme.typography.bodySmall, color = mutedColor())
    }
}

@Composable
private fun PermissionPanel(modifier: Modifier) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    var rows by remember { mutableStateOf(permissionRows(context)) }
    // Dibaca ulang setelah kembali dari Pengaturan sistem atau saat status Shizuku berubah.
    DisposableEffect(owner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) rows = permissionRows(context)
        }
        owner.lifecycle.addObserver(observer)
        val stopWatching = watchShizuku { rows = permissionRows(context) }
        onDispose {
            owner.lifecycle.removeObserver(observer)
            stopWatching()
        }
    }
    val missing = rows.count { !it.ok && it.title != SHIZUKU_TITLE }
    PageList(modifier) {
        item {
            PageHeader(
                if (missing == 0) "Semua siap" else "$missing hal perlu diatur",
                "Ketuk baris untuk membuka pengaturannya."
            )
        }
        item {
            RowGroup(rows) { item ->
                StatusRow(item) {
                    when (val action = item.action) {
                        null -> Unit
                        SHIZUKU_ACTION -> if (Shizuku.pingBinder()) Shizuku.requestPermission(SHIZUKU_REQUEST)
                        else -> openSystemSettings(context, action)
                    }
                }
            }
        }
    }
}

private fun openSystemSettings(context: Context, action: String) {
    val intent = Intent(action)
    if (action == Settings.ACTION_APP_NOTIFICATION_SETTINGS) {
        intent.putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
    } else {
        intent.data = Uri.fromParts("package", context.packageName, null)
    }
    context.startActivity(intent)
}

/** Pasang pendengar status Shizuku; hasilnya fungsi untuk melepasnya. */
private fun watchShizuku(onChange: () -> Unit): () -> Unit {
    val received = Shizuku.OnBinderReceivedListener { onChange() }
    val dead = Shizuku.OnBinderDeadListener { onChange() }
    val result = Shizuku.OnRequestPermissionResultListener { _, _ -> onChange() }
    Shizuku.addBinderReceivedListenerSticky(received)
    Shizuku.addBinderDeadListener(dead)
    Shizuku.addRequestPermissionResultListener(result)
    return {
        Shizuku.removeBinderReceivedListener(received)
        Shizuku.removeBinderDeadListener(dead)
        Shizuku.removeRequestPermissionResultListener(result)
    }
}

private fun shizukuRow(): HealthRow {
    fun row(detail: String, ok: Boolean = false, action: String? = null) =
        HealthRow(SHIZUKU_TITLE, ok, detail, action)
    return when {
        !Shizuku.pingBinder() -> row("Belum berjalan. Jalankan lewat aplikasi Shizuku bila ingin dipakai")
        Shizuku.isPreV11() -> row("Versi Shizuku terlalu lama")
        Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED -> row("Diizinkan", ok = true)
        Shizuku.shouldShowRequestPermissionRationale() -> row("Ditolak. Izinkan lewat aplikasi Shizuku")
        else -> row("Belum diizinkan. Ketuk untuk meminta", action = SHIZUKU_ACTION)
    }
}

private fun permissionRows(context: Context): ImmutableList<HealthRow> {
    fun granted(name: String) =
        ContextCompat.checkSelfPermission(context, name) == PackageManager.PERMISSION_GRANTED
    fun row(title: String, ok: Boolean, action: String = Settings.ACTION_APPLICATION_DETAILS_SETTINGS) =
        HealthRow(title, ok, if (ok) "Diizinkan" else "Belum diizinkan", action)
    val media = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        listOf(
            row("Akses foto", granted(Manifest.permission.READ_MEDIA_IMAGES)),
            row("Akses video", granted(Manifest.permission.READ_MEDIA_VIDEO))
        )
    } else {
        listOf(row("Akses foto dan video", granted(Manifest.permission.READ_EXTERNAL_STORAGE)))
    }
    val lockReady = BiometricManager.from(context).canAuthenticate(
        BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.DEVICE_CREDENTIAL
    ) == BiometricManager.BIOMETRIC_SUCCESS
    return (media + listOf(
        row(
            "Notifikasi",
            NotificationManagerCompat.from(context).areNotificationsEnabled(),
            Settings.ACTION_APP_NOTIFICATION_SETTINGS
        ),
        row(
            "Pasang pembaruan",
            context.packageManager.canRequestPackageInstalls(),
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES
        ),
        HealthRow("Kunci layar ponsel", lockReady, if (lockReady) "Tersedia" else "Belum dipasang"),
        shizukuRow()
    )).toImmutableList()
}

@Composable
private fun SelfTestPanel(modifier: Modifier) {
    val context = LocalContext.current.applicationContext
    var run by remember { mutableIntStateOf(0) }
    var rows by remember { mutableStateOf<ImmutableList<HealthRow>>(persistentListOf()) }
    LaunchedEffect(run) {
        rows = persistentListOf()
        rows = withContext(Dispatchers.Default) { selfTest(context).toImmutableList() }
    }
    val failed = rows.count { !it.ok }
    PageList(modifier) {
        item {
            PageHeader(
                when {
                    rows.isEmpty() -> "Menguji…"
                    failed == 0 -> "Semua ${rows.size} uji lulus"
                    else -> "$failed dari ${rows.size} uji gagal"
                },
                "Memeriksa bagian APK yang rawan hilang saat dipadatkan."
            )
        }
        item {
            ReliefTextButton(onClick = { run++ }, modifier = Modifier.fillMaxWidth()) { Text("Uji ulang") }
        }
        if (rows.isNotEmpty()) {
            item { RowGroup(rows) { StatusRow(it) } }
        }
    }
}

@Immutable
private data class EngineUiState(
    val status: String = "Mesin aplikasi",
    val busy: Boolean = false,
    val rows: ImmutableList<HealthRow> = persistentListOf()
)

private class EngineViewModel : ViewModel() {
    private val state = MutableStateFlow(EngineUiState())
    val uiState = state.asStateFlow()

    fun measure(context: Context) = work(context, "Mengukur…") { "Pengukuran selesai" }

    fun compile(context: Context) = work(context, "Mengompilasi, bisa beberapa menit…") {
        val result = ShizukuShell.run(context, ShellTask.COMPILE).trim()
        if (result.startsWith("Success")) "Selesai. Tutup lalu buka lagi app" else "Gagal: $result"
    }

    private fun work(context: Context, progress: String, task: suspend () -> String) {
        if (state.value.busy) return
        if (!ShizukuShell.ready()) {
            state.update { it.copy(status = "Shizuku belum siap. Cek tab Izin") }
            return
        }
        state.update { it.copy(status = progress, busy = true) }
        viewModelScope.launch {
            try {
                val (status, rows) = withContext(Dispatchers.IO) { task() to engineRows(context) }
                state.update { it.copy(status = status, busy = false, rows = rows) }
            } catch (e: IOException) {
                state.update { it.copy(status = e.message.orEmpty(), busy = false) }
            }
        }
    }
}

private suspend fun engineRows(context: Context): ImmutableList<HealthRow> {
    suspend fun output(task: ShellTask) = ShizukuShell.run(context, task)
    fun field(text: String, name: String) = text.lineSequence().map { it.trim() }
        .firstOrNull { it.startsWith("$name:") }?.substringAfter(':')?.trim()
    fun row(title: String, value: String?) = HealthRow(title, value != null, value ?: "Belum ada di log")
    val compiled = Regex("""status=([^]]+)]""").find(output(ShellTask.DEXOPT))?.groupValues?.get(1)
    val launch = output(ShellTask.STARTUP).lineSequence()
        .lastOrNull { "Displayed ${context.packageName}/" in it }?.substringAfterLast(": ")
    val frames = output(ShellTask.FRAMES)
    val memory = field(output(ShellTask.MEMORY), "TOTAL PSS")?.substringBefore(' ')?.toIntOrNull()
    return persistentListOf(
        row("Mode kompilasi", compiled),
        row("Waktu tampil terakhir", launch),
        row("Memori (PSS)", memory?.let { "${it / KB_PER_MB} MB" }),
        row("Frame digambar", field(frames, "Total frames rendered")),
        row("Frame tersendat", field(frames, "Janky frames")),
        row("Persentil 90", field(frames, "90th percentile")),
        row("Persentil 99", field(frames, "99th percentile"))
    )
}

@Composable
private fun EnginePanel(modifier: Modifier) {
    val context = LocalContext.current.applicationContext
    val viewModel: EngineViewModel = viewModel { EngineViewModel() }
    val ui by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { viewModel.measure(context) }
    PageList(modifier) {
        item { PageHeader(ui.status, "Percepat muat berjalan otomatis setelah tiap pembaruan.") }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                GlassButton(text = "Percepat muat app", modifier = Modifier.fillMaxWidth()) {
                    viewModel.compile(context)
                }
                ReliefTextButton(onClick = { viewModel.measure(context) }, modifier = Modifier.fillMaxWidth()) {
                    Text("Ukur ulang")
                }
            }
        }
        if (ui.rows.isNotEmpty()) {
            item { MetricSection("Pemuatan", ui.rows.take(LOAD_ROWS).toImmutableList()) }
            item { MetricSection("Kelancaran layar", ui.rows.drop(LOAD_ROWS).toImmutableList()) }
        }
    }
}

@Composable
private fun MetricSection(title: String, rows: ImmutableList<HealthRow>) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
        RowGroup(rows) { MetricRow(it) }
    }
}

/** Menguji bagian yang rawan hilang karena R8 pada APK yang sedang terpasang. */
private fun selfTest(context: Context): List<HealthRow> {
    fun check(title: String, test: () -> Boolean): HealthRow {
        val result = runCatching(test)
        val ok = result.getOrDefault(false)
        val error = result.exceptionOrNull()?.javaClass?.simpleName
        return HealthRow(title, ok, if (ok) "Lulus" else "Gagal${error?.let { ": $it" }.orEmpty()}")
    }
    return listOf(
        check("Resource gambar dan XML") {
            listOf(
                R.drawable.ic_folder, R.drawable.ic_grid_view, R.drawable.ic_shuffle, R.drawable.ic_sort,
                R.drawable.ic_undo, R.drawable.ic_view_carousel, R.drawable.ic_zoom_in
            ).all { ContextCompat.getDrawable(context, it) != null } &&
                listOf(R.xml.file_paths, R.xml.shortcuts).all { id -> context.resources.getXml(id).use { true } }
        },
        check("Ikon") {
            listOf(
                Icons.Filled.Close, Icons.Filled.PlayArrow, Icons.Filled.Pause,
                Icons.Filled.Replay10, Icons.Filled.Forward10
            ).all { it.root.size > 0 }
        },
        check("Decoder gambar dan video") {
            val names = context.imageLoader.components.decoderFactories.map { it.javaClass.name }
            listOf("ImageDecoderDecoder", "VideoFrameDecoder").all { wanted -> names.any { wanted in it } }
        },
        check("Pekerja latar belakang") {
            listOf(CleaningReminderWorker::class.java.name, TrashExpiryWorker::class.java.name).all {
                Class.forName(it).getConstructor(Context::class.java, WorkerParameters::class.java).parameterCount == 2
            }
        },
        check("Pemutar video") {
            listOf("androidx.media3.extractor.DefaultExtractorsFactory", "androidx.media3.extractor.mp4.Mp4Extractor")
                .all { Class.forName(it).name == it }
        },
        check("Layanan Shizuku") { ShellService::class.java.getConstructor().parameterCount == 0 },
        check("Penerima hasil pemasangan") {
            val receiver = ComponentName(context, InstallResultReceiver::class.java)
            context.packageManager.getComponentEnabledSetting(receiver) !=
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED
        }
    )
}

/** Satu kartu berbingkai per kelompok; baris dipisah garis tipis. */
@Composable
private fun RowGroup(rows: ImmutableList<HealthRow>, row: @Composable (HealthRow) -> Unit) {
    GlassCard(modifier = Modifier.fillMaxWidth(), contentPadding = 20.dp) {
        Column {
            rows.forEachIndexed { index, item ->
                if (index > 0) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = DIVIDER_ALPHA))
                }
                row(item)
            }
        }
    }
}

@Composable
private fun StatusRow(row: HealthRow, onClick: (() -> Unit)? = null) {
    val source = remember { MutableInteractionSource() }
    val action = onClick?.takeIf { row.action != null }
    val click = if (action != null) {
        Modifier.clickable(source, indication = null, role = Role.Button, onClick = action)
    } else {
        Modifier
    }
    val tint = if (row.ok) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
    Row(
        modifier = Modifier.fillMaxWidth().then(click).heightIn(min = 56.dp).padding(vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(if (row.ok) Icons.Filled.Done else Icons.Filled.Close, row.detail, Modifier.size(20.dp), tint)
        Column(Modifier.weight(1f)) {
            Text(row.title, style = MaterialTheme.typography.bodyLarge)
            if (!row.ok) Text(row.detail, style = MaterialTheme.typography.bodySmall, color = tint)
        }
        if (action != null) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, Modifier.size(20.dp), mutedColor())
        }
    }
}

@Composable
private fun MetricRow(row: HealthRow) {
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(row.title, Modifier.weight(1f), mutedColor(), style = MaterialTheme.typography.bodyMedium)
        Text(
            row.detail,
            color = if (row.ok) MaterialTheme.colorScheme.onSurface else mutedColor(),
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.End
        )
    }
}
