package com.example.gallerycleaner

import android.net.Uri
import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Tawaran dan kemajuan konversi 1080p di atas pemutar. Ekspor berjalan di
 * [VideoProxyService], jadi layar ini boleh ditutup.
 */
@Composable
internal fun VideoProxyPanel(
    sourceUri: Uri,
    offerVisible: Boolean,
    onConverting: (Boolean) -> Unit,
    onReady: (Uri) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current.applicationContext
    val ready by rememberUpdatedState(onReady)
    val converting by rememberUpdatedState(onConverting)
    var source by remember(sourceUri) { mutableStateOf<VideoProxy.Source?>(null) }
    val job by ProxyJob.state.collectAsStateWithLifecycle()
    val running = (job as? ProxyState.Running)?.takeIf { it.source == sourceUri }
    val result = (job as? ProxyState.Done)?.takeIf { it.source == sourceUri }?.result
    val failure = (job as? ProxyState.Failed)?.takeIf { it.source == sourceUri }?.message
    val busyElsewhere = job is ProxyState.Running && running == null

    // Izin notifikasi hanya untuk menampilkan progres; ditolak pun ekspor tetap jalan.
    val askNotification = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        source?.let { ProxyJob.start(context, sourceUri, it) }
    }

    fun begin() {
        val info = source ?: return
        val needsAsk = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        if (needsAsk) {
            askNotification.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            ProxyJob.start(context, sourceUri, info)
        }
    }

    LaunchedEffect(sourceUri) {
        source = withContext(Dispatchers.IO) { VideoProxy.inspect(context, sourceUri) }
    }
    LaunchedEffect(sourceUri, running != null) { converting(running != null) }
    LaunchedEffect(sourceUri, result, source?.existing) {
        val saved = result ?: source?.existing
        if (saved != null) ready(saved)
    }

    val done = result != null || source?.existing != null

    Column(
        modifier = modifier.padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (running != null) {
            val percent = running.percent
            ProxyTitle(
                when {
                    percent == null -> "Menyiapkan konversi…"
                    percent >= 99 -> "Menyimpan ke Galeri…"
                    else -> "Mengonversi ke 1080p · $percent%"
                }
            )
            ProxyBar((percent ?: 0) / 100f)
            ProxyText("Boleh ditinggal. Progres ada di notifikasi.")
            ProxyButton("Batal") { ProxyJob.cancel(context) }
        } else if (offerVisible && done) {
            ProxyText("Versi 1080p tersimpan di Galeri (Movies/Snaply)")
        } else if (offerVisible && source?.needsCopy == true) {
            failure?.let { ProxyText(it) }
            if (busyElsewhere) {
                ProxyText("Video lain sedang dikonversi.")
            } else {
                ProxyButton("Konversi ke 1080p", primary = true) { begin() }
                val megabytes = (source?.estimatedBytes ?: 0L) / (1024 * 1024)
                ProxyText("Perkiraan $megabytes MB · video asli tetap ada")
            }
        }
    }
}

@Composable
private fun ProxyTitle(text: String) {
    Text(text, color = Color.White, textAlign = TextAlign.Center, style = MaterialTheme.typography.titleMedium)
}

@Composable
private fun ProxyBar(fraction: Float) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(8.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(Color.White.copy(alpha = 0.25f))
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(fraction.coerceIn(0f, 1f))
                .fillMaxHeight()
                .background(Color.White)
        )
    }
}

@Composable
private fun ProxyText(text: String, color: Color = Color.White) {
    Text(text, color = color, textAlign = TextAlign.Center)
}

@Composable
private fun ProxyButton(label: String, primary: Boolean = false, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(if (primary) Color.White else Color.White.copy(alpha = 0.2f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 20.dp),
        contentAlignment = Alignment.Center
    ) {
        ProxyText(label, if (primary) Color.Black else Color.White)
    }
}
