package com.example.gallerycleaner

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

private const val TAG = "VideoProxy"
private const val CHANNEL_ID = "video_proxy"
private const val PROGRESS_ID = 4201
private const val RESULT_ID = 4202
private const val ACTION_CANCEL = "com.example.gallerycleaner.action.CANCEL_PROXY"
private const val REFRESH_MS = 500L
private const val WAKE_LIMIT_MS = 3 * 60 * 60 * 1_000L

sealed interface ProxyState {
    data object Idle : ProxyState
    data class Running(val source: Uri, val percent: Int?) : ProxyState
    data class Done(val source: Uri, val result: Uri) : ProxyState
    data class Failed(val source: Uri, val message: String) : ProxyState
}

/** Satu ekspor dalam satu waktu. Semua fungsi dipanggil dari utas utama. */
object ProxyJob {
    private val mutable = MutableStateFlow<ProxyState>(ProxyState.Idle)
    val state: StateFlow<ProxyState> = mutable.asStateFlow()
    internal val request = AtomicReference<Pair<Uri, VideoProxy.Source>?>()

    internal fun publish(next: ProxyState) {
        mutable.value = next
    }

    fun start(context: Context, uri: Uri, source: VideoProxy.Source) {
        if (mutable.value is ProxyState.Running) return
        request.set(uri to source)
        publish(ProxyState.Running(uri, null))
        runCatching {
            ContextCompat.startForegroundService(context, Intent(context, VideoProxyService::class.java))
        }.onFailure {
            Log.w(TAG, "Layanan ekspor tidak bisa dimulai", it)
            request.set(null)
            publish(ProxyState.Failed(uri, "Ekspor tidak bisa dimulai"))
        }
    }

    fun cancel(context: Context) {
        runCatching { context.startService(cancelIntent(context)) }
            .onFailure { Log.w(TAG, "Ekspor tidak bisa dibatalkan", it) }
    }

    internal fun cancelIntent(context: Context): Intent =
        Intent(context, VideoProxyService::class.java).setAction(ACTION_CANCEL)
}

/** Menjaga ekspor tetap jalan saat layar ditinggalkan atau dimatikan. */
class VideoProxyService : Service() {

    private val main = Handler(Looper.getMainLooper())
    private var export: VideoProxy.Export? = null
    private var source: Uri? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var shownPercent: Int? = null

    private val refresh = object : Runnable {
        override fun run() {
            val uri = source ?: return
            val percent = export?.percent()
            if (percent != shownPercent) {
                shownPercent = percent
                ProxyJob.publish(ProxyState.Running(uri, percent))
                notifyIfAllowed(PROGRESS_ID, progressNotification(percent))
            }
            main.postDelayed(this, REFRESH_MS)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_CANCEL) {
            abort(ProxyState.Idle)
            return START_NOT_STICKY
        }
        val request = ProxyJob.request.getAndSet(null)
        if (!enterForeground()) {
            abort(request?.let { ProxyState.Failed(it.first, "Ekspor tidak bisa dimulai") } ?: ProxyState.Idle)
        } else if (request != null && export == null) {
            begin(request.first, request.second)
        } else if (export == null) {
            abort(ProxyState.Idle)
        }
        return START_NOT_STICKY
    }

    /** Batas waktu layanan dari Android 15. */
    override fun onTimeout(startId: Int, fgsType: Int) {
        abort(source?.let { ProxyState.Failed(it, "Ekspor melewati batas waktu sistem") } ?: ProxyState.Idle)
    }

    override fun onDestroy() {
        release()
        // Sistem menghentikan layanan saat ekspor belum selesai.
        if (ProxyJob.state.value is ProxyState.Running && ProxyJob.request.get() == null) ProxyJob.publish(ProxyState.Idle)
        super.onDestroy()
    }

    private fun begin(uri: Uri, info: VideoProxy.Source) {
        source = uri
        wakeLock = getSystemService(PowerManager::class.java)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "Snaply:videoProxy")
            .apply { acquire(WAKE_LIMIT_MS) }
        val problem = VideoProxy.prepare(info)
        if (problem != null) {
            finish(ProxyState.Failed(uri, problem), problem)
            return
        }
        runCatching {
            VideoProxy.export(
                context = applicationContext,
                uri = uri,
                source = info,
                onDone = { finish(ProxyState.Done(uri, it), "Konversi 1080p tersimpan di Galeri") },
                onFailed = { finish(ProxyState.Failed(uri, it), it) }
            )
        }.onSuccess {
            export = it
            main.post(refresh)
        }.onFailure {
            Log.w(TAG, "Ekspor gagal dimulai", it)
            finish(ProxyState.Failed(uri, "Ekspor tidak bisa dimulai"), "Ekspor tidak bisa dimulai")
        }
    }

    private fun finish(result: ProxyState, title: String) {
        abort(result)
        notifyIfAllowed(RESULT_ID, builder(title).setAutoCancel(true).build())
    }

    private fun abort(result: ProxyState) {
        release()
        ProxyJob.publish(result)
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun release() {
        main.removeCallbacks(refresh)
        export?.cancel()
        export = null
        source = null
        wakeLock?.let { if (it.isHeld) it.release() }
        wakeLock = null
    }

    private fun enterForeground(): Boolean = runCatching {
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "Konversi video", NotificationManager.IMPORTANCE_LOW)
        )
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROCESSING
        } else {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
        }
        startForeground(PROGRESS_ID, progressNotification(null), type)
    }.onFailure { Log.w(TAG, "Mode latar depan ditolak", it) }.isSuccess

    private fun builder(title: String): NotificationCompat.Builder {
        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_gallery)
            .setContentTitle(title)
        packageManager.getLaunchIntentForPackage(packageName)?.let {
            builder.setContentIntent(PendingIntent.getActivity(this, 0, it, PendingIntent.FLAG_IMMUTABLE))
        }
        return builder
    }

    private fun progressNotification(percent: Int?): Notification = builder("Mengonversi ke 1080p")
        .setContentText(
            when {
                percent == null -> "Menyiapkan…"
                percent >= 99 -> "Menyelesaikan…"
                else -> "$percent%"
            }
        )
        .setProgress(100, percent ?: 0, percent == null)
        .setOngoing(true)
        .setOnlyAlertOnce(true)
        .addAction(
            android.R.drawable.ic_menu_close_clear_cancel,
            "Batal",
            PendingIntent.getService(this, 1, ProxyJob.cancelIntent(this), PendingIntent.FLAG_IMMUTABLE)
        )
        .build()

    private fun notifyIfAllowed(id: Int, notification: Notification) {
        val allowed = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
        if (allowed) getSystemService(NotificationManager::class.java).notify(id, notification)
    }
}
