package com.example.gallerycleaner

import android.app.ActivityManager
import android.content.ContentValues
import android.content.Context
import android.hardware.display.DisplayManager
import android.net.Uri
import android.os.Build
import android.os.Debug
import android.os.Environment
import android.os.PowerManager
import android.os.StatFs
import android.provider.MediaStore
import android.util.Log
import android.view.Display
import androidx.compose.runtime.Immutable
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toPersistentList
import kotlinx.coroutines.delay
import java.io.File
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class LogSeverity { FATAL, ERROR, WARNING }

@Immutable
data class LogIssue(
    val severity: LogSeverity,
    val tag: String,
    val title: String,
    val count: Int,
    val lastTime: String,
    val appFrame: String?,
    val hint: String?,
    val detail: String,
    val noise: Boolean,
    val stale: Boolean,
    // Milik aplikasi lain: hanya tampil di layar, tidak masuk laporan.
    val foreign: Boolean,
    val id: Int = 0
) {
    val relevant: Boolean get() = !noise && !stale
}

@Immutable
data class LogSnapshot(
    val collectedAt: String,
    val lineCount: Int,
    val device: String,
    val issues: ImmutableList<LogIssue>,
    val raw: String,
    // Spesifikasi app, perangkat, dan performa; hanya untuk laporan tersimpan.
    val specs: String
)

private class LogLine(
    val time: String,
    val thread: String,
    val level: Char,
    val tag: String,
    val message: String,
    val own: Boolean,
    // Ditulis oleh UID aplikasi ini sendiri, bukan sekadar menyebut nama paketnya.
    val local: Boolean
)

/**
 * Potret logcat sekali ambil (`-d`), bukan aliran. Tanpa izin khusus, Android hanya
 * memberikan baris milik UID aplikasi ini, termasuk dari proses sebelum crash.
 * Dengan izin Shizuku, seluruh log sistem ikut dibaca.
 */
object LogCollector {

    private const val MAX_LINES = "4000"
    private const val RAW_TAIL = 1500
    private const val DETAIL_LINES = 40
    private const val TITLE_CHARS = 180
    private const val APP_PACKAGE = "com.example.gallerycleaner"
    private const val MB = 1024L * 1024L
    private const val KB_PER_MB_SPEC = 1024
    private const val DISPLAY_SETTLE_MS = 1_000L
    private val FRAME_FIELDS = listOf(
        "Total frames rendered", "Janky frames", "50th percentile", "90th percentile",
        "95th percentile", "99th percentile", "Number Missed Vsync", "Number Slow UI thread"
    )

    private val LINE = Regex("""^(\d\d-\d\d \d\d:\d\d:\d\d\.\d{3})\s+(\d+)\s+(\d+)\s+([VDIWEF])\s+(.*?)\s*: (.*)$""")
    private val PRIVATE_PATH = Regex("""(/storage/|/sdcard/|content://)[^\s,)\]]+""")
    private val DIGITS = Regex("""\d+""")

    // Kebisingan sistem/vendor yang tidak bisa diperbaiki dari kode aplikasi.
    private val NOISE_TAGS = setOf(
        "ashmem", "ColorUtils", "libc", "os.SingleLiceFactory", "CCodec", "GraphicsTracker",
        "Codec2-GraphicBufferAllocator", "MediaCodec", "MediaCodec_loop", "QT", "Surface"
    )
    private val NOISE_TEXT = listOf(
        "avc:  denied", "[perfctl]", "legacy_receive_flag", "AIBinder_linkToDeath",
        "Could not open the profile file", "Failed to query component interface",
        "pending vsync", "InterruptedIOException",
        // Catatan bawaan Android, muncul pada pemakaian normal.
        "sendCancelIfRunning", "Monitor::Inflate", "performResumeActivity r ="
    )

    // Pesan sistem tentang aplikasi ini yang tetap dianggap masalah.
    private val SYSTEM_ALERTS = listOf("ANR in $APP_PACKAGE", "Force finishing activity $APP_PACKAGE")
    private val RAW_SYSTEM = listOf("Displayed ", "Dexopt result")

    private val HINTS = listOf(
        "OutOfMemoryError" to "Memori habis: periksa ukuran decode gambar dan daftar besar.",
        "ClassCastException" to "Tipe tidak cocok: periksa cast di titik kode dan aturan R8.",
        "NullPointerException" to "Nilai kosong dipakai: periksa data dari sistem sebelum titik ini.",
        "SecurityException" to "Izin ditolak: periksa izin media atau kepemilikan berkas.",
        "FileNotFoundException" to "Berkas hilang: mungkin sudah dihapus atau dipindah aplikasi lain.",
        "IOException" to "Baca/tulis gagal: periksa ruang penyimpanan dan akses berkas.",
        "Skipped " to "Frame terlewat: ada pekerjaan berat di utas utama."
    )

    /** Panggil dari Dispatchers.IO. */
    @Throws(IOException::class)
    suspend fun collect(context: Context): LogSnapshot {
        val local = readLocal()
        val system = systemLog(context)
        val ownLines = local.toHashSet()
        // Baris aplikasi yang lebih tua dari jendela log sistem tetap disertakan di depan.
        val lines = system?.let { full -> full.toHashSet().let { seen -> local.filterNot { it in seen } + full } }
            ?: local
        fun isLocal(line: String) = system == null || line in ownLines
        val parsed = lines.mapNotNull { parse(it, isLocal(it) || APP_PACKAGE in it, isLocal(it)) }
        val source = if (system == null) "log app saja" else "log sistem penuh"
        val installed = SimpleDateFormat("MM-dd HH:mm:ss.SSS", Locale.US)
            .format(Date(context.packageManager.getPackageInfo(context.packageName, 0).lastUpdateTime))
        return LogSnapshot(
            collectedAt = stamp("yyyy-MM-dd HH:mm:ss"),
            lineCount = lines.size,
            device = "Batch ${context.getString(R.string.build_batch)} · Android ${Build.VERSION.RELEASE} · " +
                "${Build.MANUFACTURER} ${Build.MODEL} · $source",
            issues = group(parsed, installed).toPersistentList(),
            // Baris info sistem membanjiri ekor log; simpan hanya masalah dan baris milik aplikasi.
            raw = lines.filter { keepRaw(it, isLocal(it)) }
                .takeLast(RAW_TAIL)
                .joinToString("\n"),
            specs = specs(context)
        )
    }

    private suspend fun specs(context: Context): String = buildString {
        appendApp(context)
        // Laporan dipicu sentuhan; beri waktu layar berganti mode sebelum refresh dibaca.
        delay(DISPLAY_SETTLE_MS)
        appendDevice(context)
        appendPerformance(context)
    }

    private fun StringBuilder.appendApp(context: Context) {
        val info = context.packageManager.getPackageInfo(context.packageName, 0)
        val app = context.applicationInfo
        val date = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
        appendLine("--- Aplikasi ---")
        appendLine("Versi: ${info.versionName} (kode ${info.longVersionCode})")
        appendLine("minSdk ${app.minSdkVersion} · targetSdk ${app.targetSdkVersion}")
        appendLine("Ukuran APK: ${File(app.sourceDir).length() / MB} MB")
        appendLine("Dipasang: ${date.format(Date(info.firstInstallTime))} · diperbarui: ${date.format(Date(info.lastUpdateTime))}")
        appendLine("Shizuku: ${if (ShizukuShell.ready()) "siap" else "tidak siap"}")
    }

    private fun StringBuilder.appendDevice(context: Context) {
        val memory = ActivityManager.MemoryInfo()
        val activity = context.getSystemService(ActivityManager::class.java)
        activity?.getMemoryInfo(memory)
        val storage = StatFs(Environment.getDataDirectory().path)
        val display = context.getSystemService(DisplayManager::class.java)?.getDisplay(Display.DEFAULT_DISPLAY)
        val metrics = context.resources.displayMetrics
        val power = context.getSystemService(PowerManager::class.java)
        appendLine("\n--- Perangkat ---")
        appendLine("Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT}) · ${Build.MANUFACTURER} ${Build.MODEL}")
        appendLine("Chip: ${Build.SOC_MANUFACTURER} ${Build.SOC_MODEL} · ${Runtime.getRuntime().availableProcessors()} inti · ${Build.SUPPORTED_ABIS.firstOrNull()}")
        appendLine("RAM: ${memory.availMem / MB} MB bebas dari ${memory.totalMem / MB} MB${if (memory.lowMemory) " · MENIPIS" else ""}")
        appendLine("Penyimpanan: ${storage.availableBytes / MB} MB bebas dari ${storage.totalBytes / MB} MB")
        appendLine(
            "Layar: ${metrics.widthPixels}x${metrics.heightPixels} · ${metrics.densityDpi} dpi · " +
                "${display?.refreshRate?.toInt()} Hz (maks ${display?.supportedModes?.maxOfOrNull { it.refreshRate }?.toInt()} Hz) · " +
                "skala font ${context.resources.configuration.fontScale}"
        )
        appendLine("Hemat baterai: ${if (power?.isPowerSaveMode == true) "aktif" else "mati"} · status panas: ${power?.currentThermalStatus}")
    }

    private suspend fun StringBuilder.appendPerformance(context: Context) {
        val runtime = Runtime.getRuntime()
        val memory = Debug.MemoryInfo().also { Debug.getMemoryInfo(it) }
        appendLine("\n--- Performa ---")
        appendLine("Memori app (PSS): ${memory.totalPss / KB_PER_MB_SPEC} MB")
        appendLine("Heap: ${(runtime.totalMemory() - runtime.freeMemory()) / MB} MB terpakai dari batas ${runtime.maxMemory() / MB} MB")
        appendLine("Heap native: ${Debug.getNativeHeapAllocatedSize() / MB} MB")
        if (!ShizukuShell.ready()) {
            appendLine("Mode kompilasi, waktu tampil, dan frame: perlu Shizuku")
            return
        }
        try {
            val dexopt = ShizukuShell.run(context, ShellTask.DEXOPT)
            val compiled = Regex("""status=([^]]+)]""").find(dexopt)?.groupValues?.get(1)
            appendLine("Mode kompilasi: ${compiled ?: "tidak diketahui"}")
            if (compiled != null && compiled != "speed") {
                appendLine("  Belum dipercepat; kompilasi otomatis mungkin masih berjalan.")
            }
            val launch = ShizukuShell.run(context, ShellTask.STARTUP).lineSequence()
                .lastOrNull { "Displayed $APP_PACKAGE/" in it }?.substringAfterLast(": ")
            appendLine("Waktu tampil terakhir: ${launch ?: "tidak ada di log"}")
            val frames = ShizukuShell.run(context, ShellTask.FRAMES).lineSequence().map { it.trim() }.toList()
            appendLine("Kelancaran layar (sejak app dibuka):")
            FRAME_FIELDS.forEach { name ->
                frames.firstOrNull { it.startsWith("$name:") }?.let { appendLine("  $it") }
            }
        } catch (e: IOException) {
            Log.w("LogCollector", "Data performa gagal diambil", e)
            appendLine("Data Shizuku gagal diambil: ${e.message}")
        }
    }

    /** Baris sistem hanya disimpan bila menyebut Snaply dan berguna, supaya nama app lain tidak terbawa. */
    private fun keepRaw(line: String, local: Boolean): Boolean {
        val parsed = parse(line, true, local) ?: return false
        val mention = APP_PACKAGE in line
        return if (local) {
            isProblem(parsed) || mention
        } else {
            mention && (isProblem(parsed) || RAW_SYSTEM.any { it in line })
        }
    }

    private fun readLocal(): List<String> {
        val process = ProcessBuilder(
            "logcat", "-d", "-v", "threadtime", "-b", "main,system,crash", "-t", MAX_LINES
        ).redirectErrorStream(true).start()
        return try {
            process.inputStream.bufferedReader(Charsets.UTF_8).useLines { seq -> seq.map(::redact).toList() }
        } finally {
            process.destroy()
        }
    }

    /** null = Shizuku belum siap atau gagal; pemanggil memakai log aplikasi saja. */
    private suspend fun systemLog(context: Context): List<String>? {
        if (!ShizukuShell.ready()) return null
        return try {
            ShizukuShell.run(context, ShellTask.LOGCAT).lineSequence().map(::redact).toList()
        } catch (e: IOException) {
            Log.w("LogCollector", "Log sistem gagal diambil", e)
            null
        }
    }

    private fun redact(line: String): String = PRIVATE_PATH.replace(line, "<berkas>")

    private fun parse(line: String, own: Boolean, local: Boolean): LogLine? =
        LINE.find(line)?.destructured?.let { (time, pid, tid, level, tag, message) ->
            LogLine(time, "$pid:$tid", level.first(), tag, message, own, local)
        }

    private fun isProblem(line: LogLine): Boolean =
        line.level == 'W' || line.level == 'E' || line.level == 'F' || line.message.startsWith("Skipped ")

    /** Baris berurutan dari utas, tag, dan level yang sama dianggap satu kejadian (mis. stack trace). */
    private fun group(lines: List<LogLine>, installed: String): List<LogIssue> {
        val events = mutableListOf<MutableList<LogLine>>()
        lines.filter(::isProblem).forEach { line ->
            val last = events.lastOrNull()?.last()
            val same = last != null && last.own == line.own && last.thread == line.thread &&
                last.tag == line.tag && last.level == line.level
            if (same) events.last().add(line) else events.add(mutableListOf(line))
        }
        return events
            .groupBy { event -> "${event[0].own}|${event[0].tag}|${DIGITS.replace(event[0].message, "#")}" }
            .values
            .map { toIssue(it, installed) }
            .sortedWith(compareBy<LogIssue> { !it.relevant }.thenBy { it.severity }.thenBy { it.appFrame == null }.thenByDescending { it.count })
            .mapIndexed { index, issue -> issue.copy(id = index) }
    }

    private fun toIssue(events: List<List<LogLine>>, installed: String): LogIssue {
        val latest = events.last()
        val head = latest.first()
        val text = latest.joinToString("\n") { it.message }
        val fatal = head.level == 'F' || text.contains("FATAL EXCEPTION")
        val cause = latest.lastOrNull { it.message.startsWith("Caused by:") }
            ?: latest.firstOrNull { it.message.contains("Exception") || it.message.contains("Error:") }
        val frame = latest.firstOrNull { it.message.contains("at $APP_PACKAGE") }?.message?.trim()
        val system = head.tag in NOISE_TAGS || NOISE_TEXT.any { it in text }
        val foreign = !head.own
        // Obrolan sistem yang hanya menyebut Snaply bukan masalah aplikasi.
        val external = events.none { event -> event.any { it.local } } && SYSTEM_ALERTS.none { it in text }
        return LogIssue(
            severity = when {
                fatal -> LogSeverity.FATAL
                head.level == 'E' -> LogSeverity.ERROR
                else -> LogSeverity.WARNING
            },
            tag = head.tag,
            title = (cause ?: head).message.trim().take(TITLE_CHARS),
            count = events.size,
            lastTime = head.time,
            appFrame = frame,
            hint = HINTS.firstOrNull { text.contains(it.first) }?.second,
            detail = latest.take(DETAIL_LINES).joinToString("\n") { it.message },
            // Log sistem penuh memuat aplikasi lain; itu selalu masuk saringan Sistem.
            noise = foreign || (!fatal && frame == null && (system || external)),
            stale = head.time < installed,
            foreign = foreign
        )
    }

    fun describe(issue: LogIssue): String = buildString {
        val age = if (issue.stale) " · sebelum versi terpasang" else ""
        appendLine("[${issue.severity}] ${issue.tag} x${issue.count} (terakhir ${issue.lastTime})$age")
        appendLine(issue.title)
        issue.appFrame?.let { appendLine("Titik di kode: $it") }
        appendLine(issue.detail)
    }

    /** Simpan ke Documents/GalleryCleaner/logs. Panggil dari Dispatchers.IO. */
    @Throws(IOException::class)
    fun save(context: Context, snapshot: LogSnapshot): Uri {
        val name = "SNP_log_Batch${context.getString(R.string.build_batch)}_${stamp("yyyyMMdd_HHmmss")}.txt"
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, name)
            put(MediaStore.MediaColumns.MIME_TYPE, "text/plain")
            put(MediaStore.MediaColumns.RELATIVE_PATH, "${Environment.DIRECTORY_DOCUMENTS}/GalleryCleaner/logs")
        }
        val resolver = context.contentResolver
        val uri = resolver.insert(MediaStore.Files.getContentUri("external"), values)
            ?: throw IOException("MediaStore menolak berkas log")
        val stream = resolver.openOutputStream(uri) ?: throw IOException("Berkas log tidak bisa dibuka")
        stream.bufferedWriter(Charsets.UTF_8).use { out ->
            out.appendLine("=== SNAPLY LOG REPORT ===")
            out.appendLine("${snapshot.device}\nDiambil: ${snapshot.collectedAt} · ${snapshot.lineCount} baris")
            out.appendLine()
            out.append(snapshot.specs)
            val (system, own) = snapshot.issues.filterNot { it.foreign }.partition { it.noise }
            val (old, current) = own.partition { it.stale }
            out.appendLine("\n--- Masalah (${current.size}) ---")
            current.forEach { out.appendLine(describe(it)) }
            out.appendLine("--- Versi lama (${old.size}) ---")
            old.forEach { out.appendLine(describe(it)) }
            out.appendLine("--- Sistem/vendor (${system.size}) ---")
            system.forEach { out.appendLine("${it.tag} x${it.count}: ${it.title}") }
            out.appendLine("--- Log mentah ---")
            out.appendLine(snapshot.raw)
        }
        return uri
    }

    private fun stamp(pattern: String): String = SimpleDateFormat(pattern, Locale.US).format(Date())
}
