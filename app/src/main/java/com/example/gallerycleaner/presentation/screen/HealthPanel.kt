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
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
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
import com.example.gallerycleaner.ui.components.ReliefChip
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import rikka.shizuku.Shizuku
import java.io.IOException

private enum class DiagTab(val label: String) { LOG("Log"), PERMISSION("Izin"), SELF_TEST("Uji mandiri"), ENGINE("Mesin") }

private const val SHIZUKU_ACTION = "shizuku"
private const val SHIZUKU_REQUEST = 1
private const val KB_PER_MB = 1024

private data class HealthRow(val title: String, val ok: Boolean, val detail: String, val action: String? = null)

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun DiagnosticsScreen(modifier: Modifier = Modifier) {
    var tab by remember {
        mutableStateOf(DiagTab.values().firstOrNull { it.name == NavCache["diag_tab"] } ?: DiagTab.LOG)
    }
    SaveNav("diag_tab", tab.name)
    Column(modifier.fillMaxSize()) {
        FlowRow(
            modifier = Modifier.padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            DiagTab.values().forEach {
                ReliefChip(selected = it == tab, onClick = { tab = it }, label = it.label)
            }
        }
        when (tab) {
            DiagTab.LOG -> LogPanel(Modifier.weight(1f))
            DiagTab.PERMISSION -> PermissionPanel(Modifier.weight(1f))
            DiagTab.SELF_TEST -> SelfTestPanel(Modifier.weight(1f))
            DiagTab.ENGINE -> EnginePanel(Modifier.weight(1f))
        }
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
    HealthList(modifier, rows) { row ->
        when (val action = row.action) {
            null -> Unit
            SHIZUKU_ACTION -> if (Shizuku.pingBinder()) Shizuku.requestPermission(SHIZUKU_REQUEST)
            else -> openSystemSettings(context, action)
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
        HealthRow("Shizuku (opsional)", ok, detail, action)
    return when {
        !Shizuku.pingBinder() -> row("Belum berjalan. Jalankan lewat aplikasi Shizuku bila ingin dipakai")
        Shizuku.isPreV11() -> row("Versi Shizuku terlalu lama")
        Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED -> row("Diizinkan", ok = true)
        Shizuku.shouldShowRequestPermissionRationale() -> row("Ditolak. Izinkan lewat aplikasi Shizuku")
        else -> row("Belum diizinkan. Ketuk untuk meminta", action = SHIZUKU_ACTION)
    }
}

private fun permissionRows(context: Context): List<HealthRow> {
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
    return media + listOf(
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
    )
}

@Composable
private fun SelfTestPanel(modifier: Modifier) {
    val context = LocalContext.current.applicationContext
    var run by remember { mutableIntStateOf(0) }
    var rows by remember { mutableStateOf(emptyList<HealthRow>()) }
    LaunchedEffect(run) {
        rows = emptyList()
        rows = withContext(Dispatchers.Default) { selfTest(context) }
    }
    Column(modifier) {
        val failed = rows.count { !it.ok }
        Text(
            when {
                rows.isEmpty() -> "Menguji…"
                failed == 0 -> "Semua ${rows.size} uji lulus"
                else -> "$failed dari ${rows.size} uji gagal"
            },
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
        )
        GlassButton(
            text = "Uji ulang",
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            onClick = { run++ }
        )
        HealthList(Modifier.weight(1f), rows)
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
    fun row(title: String, value: String?) = HealthRow(title, value != null, value ?: "Tidak terbaca")
    val compiled = Regex("""status=([^]]+)]""").find(output(ShellTask.DEXOPT))?.groupValues?.get(1)
    val launch = output(ShellTask.STARTUP).lineSequence()
        .lastOrNull { "Displayed ${context.packageName}/" in it }?.substringAfterLast(": ")
    val frames = output(ShellTask.FRAMES)
    val memory = field(output(ShellTask.MEMORY), "TOTAL PSS")?.substringBefore(' ')?.toIntOrNull()
    return persistentListOf(
        row("Mode kompilasi", compiled),
        row("Waktu tampil terakhir", launch),
        row("Frame digambar", field(frames, "Total frames rendered")),
        row("Frame tersendat", field(frames, "Janky frames")),
        row("Persentil 90", field(frames, "90th percentile")),
        row("Persentil 99", field(frames, "99th percentile")),
        row("Memori (PSS)", memory?.let { "${it / KB_PER_MB} MB" })
    )
}

@Composable
private fun EnginePanel(modifier: Modifier) {
    val context = LocalContext.current.applicationContext
    val viewModel: EngineViewModel = viewModel { EngineViewModel() }
    val ui by viewModel.uiState.collectAsStateWithLifecycle()
    val buttonModifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)
    LaunchedEffect(Unit) { viewModel.measure(context) }
    Column(modifier) {
        Text(
            ui.status,
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
        )
        GlassButton(text = "Percepat muat app", modifier = buttonModifier) { viewModel.compile(context) }
        GlassButton(text = "Ukur ulang", modifier = buttonModifier) { viewModel.measure(context) }
        HealthList(Modifier.weight(1f), ui.rows)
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

@Composable
private fun HealthList(modifier: Modifier, rows: List<HealthRow>, onClick: ((HealthRow) -> Unit)? = null) {
    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(rows, key = { it.title }, contentType = { "health" }) { row ->
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                onClick = if (onClick != null && row.action != null) ({ onClick(row) }) else null
            ) {
                Column {
                    Text(row.title, style = MaterialTheme.typography.titleMedium)
                    Text(
                        row.detail,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (row.ok) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}
