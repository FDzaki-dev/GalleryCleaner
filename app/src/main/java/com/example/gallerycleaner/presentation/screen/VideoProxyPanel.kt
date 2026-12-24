package com.example.gallerycleaner

import android.net.Uri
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
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

private const val PROGRESS_REFRESH_MS = 500L

/**
 * Tawaran dan kemajuan salinan 1080p di atas pemutar. Salinan yang sudah ada
 * langsung dipakai. Menutup layar ini membatalkan ekspor.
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
    val view = LocalView.current
    val ready by rememberUpdatedState(onReady)
    val converting by rememberUpdatedState(onConverting)
    var source by remember(sourceUri) { mutableStateOf<VideoProxy.Source?>(null) }
    var running by remember(sourceUri) { mutableStateOf(false) }
    var export by remember(sourceUri) { mutableStateOf<VideoProxy.Export?>(null) }
    var percent by remember(sourceUri) { mutableStateOf<Int?>(null) }
    var message by remember(sourceUri) { mutableStateOf<String?>(null) }
    var done by remember(sourceUri) { mutableStateOf(false) }

    fun stop() {
        running = false
        converting(false)
    }

    LaunchedEffect(sourceUri) {
        val info = withContext(Dispatchers.IO) { VideoProxy.inspect(context, sourceUri) }
        source = info
        if (info != null && info.ready) {
            done = true
            ready(Uri.fromFile(info.target))
        }
    }

    if (running) {
        DisposableEffect(sourceUri) {
            view.keepScreenOn = true
            percent = null
            val info = source
            val problem = info?.let { VideoProxy.prepare(it) }
            if (info == null || problem != null) {
                message = problem
                stop()
            } else {
                export = VideoProxy.export(
                    context = context,
                    uri = sourceUri,
                    source = info,
                    onDone = {
                        done = true
                        ready(it)
                        stop()
                    },
                    onFailed = {
                        message = it
                        stop()
                    }
                )
            }
            onDispose {
                view.keepScreenOn = false
                export?.cancel()
                export = null
            }
        }
        LaunchedEffect(export) {
            while (export != null) {
                percent = export?.percent()
                delay(PROGRESS_REFRESH_MS)
            }
        }
    }

    Column(
        modifier = modifier.padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (running) {
            val done99 = (percent ?: 0) >= 99
            ProxyText(
                if (done99) "Menyelesaikan salinan…" else "Membuat salinan 1080p… ${percent?.let { "$it%" }.orEmpty()}"
            )
            ProxyText("Biarkan layar ini terbuka. Video panjang butuh beberapa menit.")
            ProxyButton("Batal") { stop() }
        } else if (offerVisible && !done && source?.needsCopy == true) {
            message?.let { ProxyText(it) }
            ProxyButton("Buat salinan 1080p") {
                message = null
                running = true
                converting(true)
            }
        }
    }
}

@Composable
private fun ProxyText(text: String) {
    Text(text, color = Color.White, textAlign = TextAlign.Center)
}

@Composable
private fun ProxyButton(label: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(Color.Black.copy(alpha = 0.65f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 20.dp),
        contentAlignment = Alignment.Center
    ) {
        ProxyText(label)
    }
}
