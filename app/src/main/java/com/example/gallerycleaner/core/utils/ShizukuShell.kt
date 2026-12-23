package com.example.gallerycleaner

import android.content.ComponentName
import android.content.Context
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.Binder
import android.os.IBinder
import android.os.Parcel
import android.os.ParcelFileDescriptor
import android.os.Process
import android.os.RemoteException
import android.util.Log
import androidx.annotation.Keep
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import rikka.shizuku.Shizuku
import java.io.IOException
import java.util.concurrent.atomic.AtomicReference
import kotlin.concurrent.thread
import kotlin.coroutines.resume

private const val TAG = "ShizukuShell"
private const val PKG = "com.example.gallerycleaner"
private const val RUN = IBinder.FIRST_CALL_TRANSACTION

// Kode yang dipakai Shizuku untuk mematikan layanan pengguna.
private const val DESTROY = 16777115
private const val BIND_TIMEOUT_MS = 10_000L

/** Hanya perintah tetap ini yang boleh dijalankan sebagai shell. */
enum class ShellTask(val command: List<String>) {
    LOGCAT(listOf("logcat", "-d", "-v", "threadtime", "-b", "main,system,crash", "-t", "12000")),
    STARTUP(listOf("logcat", "-d", "-b", "main,system", "-v", "brief", "-s", "ActivityTaskManager:I")),
    COMPILE(listOf("cmd", "package", "compile", "-m", "speed", "-f", PKG)),
    DEXOPT(listOf("dumpsys", "package", PKG)),
    FRAMES(listOf("dumpsys", "gfxinfo", PKG)),
    MEMORY(listOf("dumpsys", "meminfo", PKG))
}

/** Berjalan di proses terpisah milik Shizuku (UID shell). */
@Keep
class ShellService : Binder() {
    override fun onTransact(code: Int, data: Parcel, reply: Parcel?, flags: Int): Boolean {
        if (code == DESTROY) Process.killProcess(Process.myPid())
        if (code != RUN) return super.onTransact(code, data, reply, flags)
        val task = ShellTask.entries.getOrNull(data.readInt())
        val output = data.readFileDescriptor()
        if (task == null || output == null) return false
        // Disalin di utas lain supaya pipa yang penuh tidak mengunci transaksi.
        thread { pipe(task, output) }
        reply?.writeNoException()
        return true
    }

    private fun pipe(task: ShellTask, output: ParcelFileDescriptor) {
        try {
            ParcelFileDescriptor.AutoCloseOutputStream(output).use { sink ->
                val process = ProcessBuilder(task.command).redirectErrorStream(true).start()
                try {
                    process.inputStream.use { it.copyTo(sink) }
                } finally {
                    process.destroy()
                }
            }
        } catch (e: IOException) {
            Log.w(TAG, "Perintah ${task.name} gagal", e)
        }
    }
}

object ShizukuShell {
    private val cached = AtomicReference<IBinder?>()

    fun ready(): Boolean = Shizuku.pingBinder() && !Shizuku.isPreV11() &&
        Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED

    /** Panggil dari Dispatchers.IO. */
    @Throws(IOException::class)
    suspend fun run(context: Context, task: ShellTask): String = try {
        val binder = connect(context)
        val (read, write) = ParcelFileDescriptor.createPipe()
        ParcelFileDescriptor.AutoCloseInputStream(read).use { input ->
            write.use { send(binder, task, it) }
            input.bufferedReader().readText()
        }
    } catch (e: RemoteException) {
        throw IOException("Layanan Shizuku terputus", e)
    } catch (e: SecurityException) {
        throw IOException("Izin Shizuku ditolak", e)
    } catch (e: IllegalStateException) {
        throw IOException("Shizuku tidak berjalan", e)
    }

    private fun send(binder: IBinder, task: ShellTask, output: ParcelFileDescriptor) {
        val data = Parcel.obtain()
        val reply = Parcel.obtain()
        try {
            data.writeInt(task.ordinal)
            data.writeFileDescriptor(output.fileDescriptor)
            check(binder.transact(RUN, data, reply, 0)) { "Perintah ditolak" }
            reply.readException()
        } finally {
            data.recycle()
            reply.recycle()
        }
    }

    private suspend fun connect(context: Context): IBinder =
        cached.get()?.takeIf { it.pingBinder() }
            ?: withTimeoutOrNull(BIND_TIMEOUT_MS) { bind(context) }?.also { cached.set(it) }
            ?: throw IOException("Layanan Shizuku tidak menjawab")

    private suspend fun bind(context: Context): IBinder = suspendCancellableCoroutine { continuation ->
        val version = context.packageManager.getPackageInfo(context.packageName, 0).longVersionCode.toInt()
        val args = Shizuku.UserServiceArgs(ComponentName(context.packageName, ShellService::class.java.name))
            .daemon(false)
            .processNameSuffix("shell")
            .version(version)
        val connection = object : ServiceConnection {
            override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
                if (service != null && continuation.isActive) continuation.resume(service)
            }

            override fun onServiceDisconnected(name: ComponentName?) = cached.set(null)
        }
        Shizuku.bindUserService(args, connection)
    }
}
