package com.example.gallerycleaner

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.util.Log
import android.widget.Toast
import androidx.core.content.IntentCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

private const val TAG = "SilentInstaller"

/** Pasang pembaruan Snaply lewat PackageInstaller tanpa dialog bila Android mengizinkan. */
object SilentInstaller {

    /** false = sesi gagal dibuat; pemanggil memakai pemasang sistem biasa. */
    suspend fun install(context: Context, file: File): Boolean = withContext(Dispatchers.IO) {
        val installer = context.packageManager.packageInstaller
        var sessionId = -1
        try {
            val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
            params.setAppPackageName(context.packageName)
            params.setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
            sessionId = installer.createSession(params)
            installer.openSession(sessionId).use { session ->
                session.openWrite("base.apk", 0, file.length()).use { out ->
                    file.inputStream().use { it.copyTo(out) }
                    session.fsync(out)
                }
                val result = PendingIntent.getBroadcast(
                    context,
                    sessionId,
                    Intent(context, InstallResultReceiver::class.java),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
                )
                session.commit(result.intentSender)
            }
            true
        } catch (e: IOException) {
            abandon(installer, sessionId, e)
        } catch (e: SecurityException) {
            abandon(installer, sessionId, e)
        }
    }

    private fun abandon(installer: PackageInstaller, sessionId: Int, cause: Exception): Boolean {
        Log.w(TAG, "Sesi pemasangan gagal", cause)
        if (sessionId >= 0 && installer.mySessions.any { it.sessionId == sessionId }) {
            installer.abandonSession(sessionId)
        }
        return false
    }
}

/** Hasil sesi: tampilkan konfirmasi bila diminta Android, atau laporkan kegagalan. */
class InstallResultReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
            PackageInstaller.STATUS_PENDING_USER_ACTION ->
                IntentCompat.getParcelableExtra(intent, Intent.EXTRA_INTENT, Intent::class.java)
                    ?.let { context.startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            PackageInstaller.STATUS_SUCCESS -> Unit
            else -> {
                val reason = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE).orEmpty()
                Log.w(TAG, "Pemasangan gagal: $reason")
                Toast.makeText(context, "Pemasangan gagal. $reason", Toast.LENGTH_LONG).show()
            }
        }
    }
}
