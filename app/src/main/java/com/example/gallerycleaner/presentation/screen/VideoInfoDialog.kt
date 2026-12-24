package com.example.gallerycleaner

import android.content.Context
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.util.Log
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.example.gallerycleaner.ui.components.ReliefDialog
import com.example.gallerycleaner.ui.components.ReliefTextButton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale

private const val TAG = "VideoInfo"

/** Nama keluaran VideoProxy: `<judul>_1080p_<id>.mp4`, bisa diberi nomor urut oleh sistem. */
private val CONVERTED_NAME = Regex("_1080p_\\d+( \\(\\d+\\))?\\.mp4$")

private data class VideoMeta(
    val resolution: String?,
    val duration: String?,
    val codec: String?,
    val frameRate: String?,
    val bitrate: String?,
    val hasConvertedCopy: Boolean
)

@Composable
internal fun VideoInfoDialog(item: MediaItem, onDismiss: () -> Unit) {
    val context = LocalContext.current.applicationContext
    val converted = item.relativePath.trimEnd('/') == "Movies/Snaply" && CONVERTED_NAME.containsMatchIn(item.displayName)
    val meta by produceState<VideoMeta?>(initialValue = null, item.uri) {
        value = withContext(Dispatchers.IO) { readMeta(context, item.uri, item.sizeBytes) }
    }
    ReliefDialog(
        onDismissRequest = onDismiss,
        title = { Text("Info Video") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                val info = meta
                FileInfoRow(
                    "Status",
                    when {
                        converted -> "Hasil konversi Snaply"
                        info?.hasConvertedCopy == true -> "Asli (versi 1080p sudah ada)"
                        else -> "Bukan hasil konversi Snaply"
                    }
                )
                if (info == null) Text("Membaca metadata…")
                info?.resolution?.let { FileInfoRow("Resolusi", it) }
                info?.codec?.let { FileInfoRow("Codec", it) }
                info?.frameRate?.let { FileInfoRow("Frame rate", it) }
                info?.bitrate?.let { FileInfoRow("Bitrate", it) }
                info?.duration?.let { FileInfoRow("Durasi", it) }
                FileInfoRow("Ukuran", formatBytes(item.sizeBytes))
                FileInfoRow("Nama", item.displayName)
                FileInfoRow("Lokasi", item.relativePath)
            }
        },
        confirmButton = {
            ReliefTextButton(onClick = onDismiss) { Text("Oke") }
        }
    )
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
        hasConvertedCopy = VideoProxy.inspect(context, uri)?.existing != null
    )
}
