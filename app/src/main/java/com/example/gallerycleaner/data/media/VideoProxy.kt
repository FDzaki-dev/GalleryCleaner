package com.example.gallerycleaner

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.SystemClock
import android.os.storage.StorageManager
import android.util.Log
import androidx.media3.common.MediaItem as Media3MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.util.Clock
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.FrameDropEffect
import androidx.media3.effect.Presentation
import androidx.media3.effect.RgbMatrix
import androidx.media3.transformer.Composition
import androidx.media3.transformer.DefaultAssetLoaderFactory
import androidx.media3.transformer.DefaultDecoderFactory
import androidx.media3.transformer.DefaultEncoderFactory
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.Transformer
import androidx.media3.transformer.VideoEncoderSettings
import java.io.File
import java.util.concurrent.atomic.AtomicLong

private const val TAG = "VideoProxy"
private const val DIR = "video_proxy"
private const val MB = 1024L * 1024L
private const val CACHE_LIMIT_BYTES = 500 * MB
private const val SPARE_BYTES = 500 * MB
private const val VIDEO_BITRATE = 8_000_000
private const val AUDIO_BYTES_PER_SECOND = 32_000L
private const val SHORT_SIDE = 1080
private const val TARGET_FPS = 30f
private val IDENTITY = floatArrayOf(1f, 0f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 0f, 1f)

/**
 * Salinan putar 1080p untuk video di atas kemampuan chip. Hanya disimpan di cache
 * app (tidak masuk galeri), dibatasi [CACHE_LIMIT_BYTES], dan yang paling lama
 * tidak dipakai dihapus lebih dulu.
 */
private fun File.discard() {
    if (exists() && !delete()) Log.w(TAG, "Berkas cache tidak terhapus: $name")
}

@androidx.annotation.OptIn(UnstableApi::class)
object VideoProxy {

    data class Source(
        val width: Int,
        val height: Int,
        val durationMs: Long,
        val target: File,
        val ready: Boolean,
        val freeBytes: Long
    ) {
        val needsCopy: Boolean get() = minOf(width, height) > SHORT_SIDE
        val estimatedBytes: Long get() = durationMs * (VIDEO_BITRATE / 8 + AUDIO_BYTES_PER_SECOND) / 1_000
    }

    /** Pegangan ekspor yang berjalan. [percent] dan [cancel] dipakai hanya dari utas utama. */
    class Export internal constructor(
        private val transformer: Transformer,
        private val part: File,
        private val processedUs: AtomicLong,
        private val durationUs: Long
    ) {
        internal var finished = false

        /** Dihitung dari bingkai yang sudah diolah, bukan dari bagian berkas yang sudah dibaca. */
        fun percent(): Int? {
            val done = processedUs.get()
            return if (durationUs > 0 && done > 0) (done * 100 / durationUs).toInt().coerceAtMost(99) else null
        }

        fun cancel() {
            if (finished) return
            finished = true
            transformer.cancel()
            part.discard()
        }
    }

    /** Panggil dari Dispatchers.IO. Null bila berkas tidak terbaca. */
    fun inspect(context: Context, uri: Uri): Source? = runCatching {
        val size = context.contentResolver.openFileDescriptor(uri, "r")?.use { it.statSize } ?: 0L
        val target = File(File(context.cacheDir, DIR), "${uri.lastPathSegment}_${size}_30fps.mp4")
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, uri)
            fun number(key: Int) = retriever.extractMetadata(key)?.toLongOrNull() ?: 0L
            val rotated = number(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION) % 180L != 0L
            val w = number(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH).toInt()
            val h = number(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT).toInt()
            val ready = target.isFile
            if (ready && !target.setLastModified(System.currentTimeMillis())) {
                Log.w(TAG, "Waktu pakai salinan tidak tercatat")
            }
            val storage = context.getSystemService(StorageManager::class.java)
            val free = runCatching { storage.getAllocatableBytes(storage.getUuidForPath(context.cacheDir)) }
                .getOrDefault(Long.MAX_VALUE)
            Source(
                width = if (rotated) h else w,
                height = if (rotated) w else h,
                durationMs = number(MediaMetadataRetriever.METADATA_KEY_DURATION),
                target = target,
                ready = ready,
                freeBytes = free
            )
        } finally {
            retriever.release()
        }
    }.onFailure { Log.w(TAG, "Video tidak bisa diperiksa", it) }.getOrNull()

    /** Membersihkan cache agar salinan baru muat. Mengembalikan alasan bila tidak bisa. */
    fun prepare(source: Source): String? {
        val dir = source.target.parentFile ?: return "Cache tidak tersedia"
        if (!dir.isDirectory && !dir.mkdirs()) return "Cache tidak tersedia"
        val needed = source.estimatedBytes
        if (needed > CACHE_LIMIT_BYTES) return "Video terlalu panjang untuk disalin (batas sekitar 8 menit)"
        val files = dir.listFiles().orEmpty().sortedBy { it.lastModified() }
        var total = files.sumOf { it.length() }
        for (file in files) {
            val stale = file.name.endsWith(".part")
            if (!stale && total + needed <= CACHE_LIMIT_BYTES) continue
            val length = file.length()
            if (file.delete()) total -= length
        }
        return if (source.freeBytes < needed + SPARE_BYTES) "Ruang simpan tidak cukup" else null
    }

    /** Harus dipanggil dari utas utama. */
    fun export(
        context: Context,
        uri: Uri,
        source: Source,
        onDone: (Uri) -> Unit,
        onFailed: (String) -> Unit
    ): Export {
        val part = File(source.target.path + ".part")
        val targetHeight = if (source.height > source.width) {
            SHORT_SIDE * source.height / source.width / 2 * 2
        } else {
            SHORT_SIDE
        }
        var handle: Export? = null
        val startedAt = SystemClock.elapsedRealtime()
        val listener = object : Transformer.Listener {
            override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                handle?.finished = true
                // Level warning supaya ikut tercatat di laporan log.
                val seconds = (SystemClock.elapsedRealtime() - startedAt) / 1_000
                Log.w(TAG, "Salinan selesai dalam $seconds dtk (video ${source.durationMs / 1_000} dtk)")
                if (part.renameTo(source.target)) {
                    onDone(Uri.fromFile(source.target))
                } else {
                    part.discard()
                    onFailed("Salinan tidak bisa disimpan")
                }
            }

            override fun onError(composition: Composition, exportResult: ExportResult, exportException: ExportException) {
                handle?.finished = true
                part.discard()
                Log.w(TAG, "Salinan 1080p gagal: ${exportException.errorCodeName}", exportException)
                onFailed("Gagal membuat salinan: ${exportException.errorCodeName}")
            }
        }
        val encoder = DefaultEncoderFactory.Builder(context)
            .setRequestedVideoEncoderSettings(VideoEncoderSettings.Builder().setBitrate(VIDEO_BITRATE).build())
            .build()
        // Decoder chip menolak sebagian video UHD; tanpa fallback ekspor langsung gagal
        // padahal decoder software sanggup membacanya.
        val decoder = DefaultDecoderFactory.Builder(context)
            .setEnableDecoderFallback(true)
            .setListener { name, errors -> Log.i(TAG, "Decoder salinan: $name (ditolak sebelumnya: ${errors.size})") }
            .build()
        val transformer = Transformer.Builder(context)
            .setAssetLoaderFactory(DefaultAssetLoaderFactory(context, decoder, Clock.DEFAULT))
            .setVideoMimeType(MimeTypes.VIDEO_H264)
            .setEncoderFactory(encoder)
            .addListener(listener)
            .build()
        // Matriks identitas: tidak mengubah gambar, hanya mencatat bingkai yang sudah diolah.
        val processedUs = AtomicLong()
        var firstUs = -1L
        val meter = RgbMatrix { timeUs, _ ->
            if (firstUs < 0) firstUs = timeUs
            processedUs.set(timeUs - firstUs)
            IDENTITY
        }
        val item = EditedMediaItem.Builder(Media3MediaItem.fromUri(uri))
            .setEffects(Effects(emptyList<AudioProcessor>(), listOf(
                FrameDropEffect.createDefaultFrameDropEffect(TARGET_FPS),
                Presentation.createForHeight(targetHeight),
                meter
            )))
            .build()
        val export = Export(transformer, part, processedUs, source.durationMs * 1_000)
        handle = export
        transformer.start(item, part.path)
        return export
    }
}
