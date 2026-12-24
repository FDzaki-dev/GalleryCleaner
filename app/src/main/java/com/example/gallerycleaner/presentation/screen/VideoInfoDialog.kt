package com.example.gallerycleaner

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.util.Log
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.example.gallerycleaner.ui.components.DissolveModal
import com.example.gallerycleaner.ui.components.AppCanvas
import com.example.gallerycleaner.ui.components.ReliefButton
import com.example.gallerycleaner.ui.components.ReliefIconButton
import com.example.gallerycleaner.ui.components.reliefRecessed
import com.example.gallerycleaner.ui.components.rememberReliefTokens
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val TAG = "VideoInfo"

/** Nama keluaran VideoProxy: `<judul>_1080p_<id>.mp4`, bisa diberi nomor urut oleh sistem. */
private val CONVERTED_NAME = Regex("_1080p_\\d+( \\(\\d+\\))?\\.mp4$")

internal data class VideoMeta(
    val resolution: String?,
    val duration: String?,
    val codec: String?,
    val frameRate: String?,
    val bitrate: String?,
    val convertedCopy: Uri?
)

/** Dibaca sejak video dibuka, supaya halaman info langsung lengkap. [refreshKey] memicu baca ulang. */
@Composable
internal fun rememberVideoMeta(item: MediaItem, refreshKey: Uri = item.uri): VideoMeta? {
    val context = LocalContext.current.applicationContext
    val meta by produceState<VideoMeta?>(initialValue = null, item.uri, refreshKey) {
        value = withContext(Dispatchers.IO) { readMeta(context, item.uri, item.sizeBytes) }
    }
    return meta
}

/** Baru tampil setelah [info] lengkap, sehingga isinya tidak melompat. */
@Composable
internal fun VideoInfoDialog(item: MediaItem, info: VideoMeta?, onDismiss: () -> Unit) {
    if (info == null) return
    val converted = item.relativePath.trimEnd('/') == "Movies/Snaply" && CONVERTED_NAME.containsMatchIn(item.displayName)
    val stats = listOfNotNull(
        "Ukuran" to formatBytes(item.sizeBytes),
        info.resolution?.let { "Resolusi" to it },
        info.duration?.let { "Durasi" to it },
        info.codec?.let { "Codec" to it },
        info.frameRate?.let { "Frame rate" to it },
        info.bitrate?.let { "Bitrate" to it }
    )
    val status = when {
        converted -> "Hasil konversi Snaply"
        info.convertedCopy != null -> "Asli, versi 1080p sudah ada"
        else -> "Berkas asli"
    }
    MediaInfoSheet(item, status, stats, info.convertedCopy.takeIf { !converted }, onDismiss)
}

@Composable
internal fun FileInfoDialog(item: MediaItem, onDismiss: () -> Unit) {
    if (item.mediaType == MediaType.VIDEO) {
        VideoInfoDialog(item, rememberVideoMeta(item), onDismiss)
        return
    }
    val pixels = item.width.toLong() * item.height
    val format = item.displayName.substringAfterLast('.', "").uppercase(Locale.US)
    val stats = listOfNotNull(
        "Ukuran" to formatBytes(item.sizeBytes),
        if (pixels > 0) "Dimensi" to "${item.width} × ${item.height}" else null,
        if (pixels > 0) "Megapiksel" to String.format(Locale.US, "%.1f MP", pixels / 1_000_000.0) else null,
        if (format.isNotEmpty()) "Format" to format else null
    )
    MediaInfoSheet(item, "Foto", stats, null, onDismiss)
}

/**
 * Halaman info bersama di jendela yang sama, menutupi seluruh layar: ringkasan,
 * tindakan, lalu rincian yang bisa disalin.
 */
@Composable
private fun MediaInfoSheet(
    item: MediaItem,
    status: String,
    stats: List<Pair<String, String>>,
    convertedCopy: Uri?,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val video = item.mediaType == MediaType.VIDEO
    val mime = if (video) "video/*" else "image/*"
    val date = remember(item.dateTakenMillis, item.dateModifiedMillis) {
        val millis = item.dateTakenMillis.takeIf { it > 0 } ?: item.dateModifiedMillis
        SimpleDateFormat("d MMM yyyy, HH:mm", Locale.forLanguageTag("id-ID")).format(Date(millis))
    }
    DissolveModal(onDismiss, Modifier.zIndex(1f).fillMaxSize()) { close ->
        AppCanvas(Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ReliefIconButton(onClick = close) {
                        Icon(Icons.Filled.Close, contentDescription = "Tutup info")
                    }
                    Column(Modifier.weight(1f).padding(start = 8.dp)) {
                        Text(item.displayName, style = MaterialTheme.typography.titleMedium)
                        Text(
                            "$status, $date",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                stats.chunked(2).forEach { pair ->
                    Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        pair.forEach { (label, value) -> StatTile(label, value, Modifier.weight(1f).fillMaxHeight()) }
                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
                if (convertedCopy != null) {
                    SheetAction("Putar versi 1080p", Icons.Filled.PlayArrow, Modifier.fillMaxWidth()) {
                        open(context, viewIntent(Intent.ACTION_VIEW, convertedCopy, mime))
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    SheetAction("Bagikan", Icons.Filled.Share, Modifier.weight(1f)) {
                        val send = Intent(Intent.ACTION_SEND)
                            .setType(mime)
                            .putExtra(Intent.EXTRA_STREAM, item.uri)
                            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        send.clipData = ClipData.newRawUri(item.displayName, item.uri)
                        open(context, send)
                    }
                    SheetAction("Buka dengan", Icons.AutoMirrored.Filled.OpenInNew, Modifier.weight(1f)) {
                        open(context, viewIntent(Intent.ACTION_VIEW, item.uri, mime))
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    SheetAction("Edit", Icons.Filled.Edit, Modifier.weight(1f)) {
                        open(context, viewIntent(Intent.ACTION_EDIT, item.uri, mime))
                    }
                    SheetAction("Salin info", Icons.Filled.ContentCopy, Modifier.weight(1f)) {
                        val lines = listOf("Nama" to item.displayName) + stats +
                            listOf("Tanggal" to date, "Lokasi" to item.relativePath)
                        copy(context, lines.joinToString("\n") { "${it.first}: ${it.second}" })
                    }
                }
                CopyRow("Nama", item.displayName) { copy(context, item.displayName) }
                CopyRow("Album", item.bucketName) { copy(context, item.bucketName) }
                CopyRow("Lokasi", item.relativePath) { copy(context, item.relativePath) }
            }
        }
    }
}

@Composable
private fun StatTile(label: String, value: String, modifier: Modifier) {
    val tokens = rememberReliefTokens()
    Column(modifier.reliefRecessed(tokens.chip, tokens, inset = 2).padding(12.dp)) {
        Text(value, style = MaterialTheme.typography.titleMedium)
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun SheetAction(label: String, icon: ImageVector, modifier: Modifier, onClick: () -> Unit) {
    ReliefButton(onClick = onClick, modifier = modifier.heightIn(min = 48.dp)) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(8.dp))
        Text(label)
    }
}

@Composable
private fun CopyRow(label: String, value: String, onCopy: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(remember { MutableInteractionSource() }, indication = null, onClick = onCopy),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.bodyMedium)
        }
        Icon(Icons.Filled.ContentCopy, contentDescription = "Salin $label", modifier = Modifier.size(20.dp))
    }
}

private fun viewIntent(action: String, uri: Uri, mime: String): Intent = Intent(action)
    .setDataAndType(uri, mime)
    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)

private fun open(context: Context, intent: Intent) {
    try {
        context.startActivity(Intent.createChooser(intent, null))
    } catch (e: ActivityNotFoundException) {
        Log.w(TAG, "Tidak ada aplikasi untuk ${intent.action}", e)
        Toast.makeText(context, "Tidak ada aplikasi yang bisa membukanya", Toast.LENGTH_SHORT).show()
    }
}

private fun copy(context: Context, text: String) {
    context.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("Snaply", text))
    // Android 13+ sudah menampilkan konfirmasinya sendiri.
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
        Toast.makeText(context, "Disalin", Toast.LENGTH_SHORT).show()
    }
}

/** Jangan di utas utama. Nilai yang tidak terbaca dibiarkan null. */
private fun readMeta(context: Context, uri: Uri, sizeBytes: Long): VideoMeta {
    var codec: String? = null
    var frameRate: String? = null
    val extractor = MediaExtractor()
    runCatching {
        extractor.setDataSource(context, uri, null)
        val format = (0 until extractor.trackCount)
            .map { extractor.getTrackFormat(it) }
            .firstOrNull { it.getString(MediaFormat.KEY_MIME)?.startsWith("video/") == true }
        codec = when (val mime = format?.getString(MediaFormat.KEY_MIME)) {
            MediaFormat.MIMETYPE_VIDEO_HEVC -> "HEVC (H.265)"
            MediaFormat.MIMETYPE_VIDEO_AVC -> "AVC (H.264)"
            else -> mime?.removePrefix("video/")
        }
        if (format != null && format.containsKey(MediaFormat.KEY_FRAME_RATE)) {
            frameRate = "${format.getNumber(MediaFormat.KEY_FRAME_RATE)?.toInt()} fps"
        }
    }.onFailure { Log.w(TAG, "Trek video tidak terbaca", it) }
    extractor.release()

    var resolution: String? = null
    var durationMs = 0L
    val retriever = MediaMetadataRetriever()
    runCatching {
        retriever.setDataSource(context, uri)
        fun number(key: Int) = retriever.extractMetadata(key)?.toLongOrNull() ?: 0L
        val rotated = number(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION) % 180L != 0L
        val width = number(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
        val height = number(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
        if (width > 0 && height > 0) resolution = if (rotated) "$height × $width" else "$width × $height"
        durationMs = number(MediaMetadataRetriever.METADATA_KEY_DURATION)
    }.onFailure { Log.w(TAG, "Metadata video tidak terbaca", it) }
    retriever.release()

    val seconds = durationMs / 1_000
    return VideoMeta(
        resolution = resolution,
        duration = if (seconds > 0) String.format(Locale.US, "%d:%02d", seconds / 60, seconds % 60) else null,
        codec = codec,
        frameRate = frameRate,
        // Rata-rata seluruh berkas, termasuk audio.
        bitrate = if (durationMs > 0) {
            String.format(Locale.US, "%.1f Mbps", sizeBytes * 8.0 / durationMs / 1_000)
        } else {
            null
        },
        convertedCopy = VideoProxy.inspect(context, uri)?.existing
    )
}
