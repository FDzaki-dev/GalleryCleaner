package com.example.gallerycleaner

import android.content.ContentValues
import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.os.storage.StorageManager
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.util.Log
import androidx.media3.common.MediaItem as Media3MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.util.Clock
import androidx.media3.common.util.UnstableApi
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
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

private const val TAG = "VideoProxy"
private const val DIR = "video_proxy"
private const val MB = 1024L * 1024L
private const val SPARE_BYTES = 500 * MB
private const val VIDEO_BITRATE = 6_000_000
private const val AUDIO_BYTES_PER_SECOND = 32_000L
private const val SHORT_SIDE = 1080
private val GALLERY_PATH = "${Environment.DIRECTORY_MOVIES}/Snaply/"
private const val COPY_BUFFER_BYTES = 1024 * 1024
private val IDENTITY = floatArrayOf(1f, 0f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 0f, 1f)

private fun File.discard() {
    if (exists() && !delete()) Log.w(TAG, "Berkas cache tidak terhapus: $name")
}

/**
 * Konversi permanen ke 1080p HEVC untuk video di atas kemampuan chip. Hasilnya
 * disimpan di Galeri (Movies/Snaply); video asli tidak diubah.
 */
@androidx.annotation.OptIn(UnstableApi::class)
object VideoProxy {

    data class Source(
        val width: Int,
        val height: Int,
        val durationMs: Long,
        val target: File,
        val outputName: String,
        /** Hasil konversi video ini yang sudah ada di Galeri. */
        val existing: Uri?,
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
        internal val cancelled = AtomicBoolean(false)

        /** Dihitung dari bingkai yang sudah diolah, bukan dari bagian berkas yang sudah dibaca. */
        fun percent(): Int? {
            val done = processedUs.get()
            return if (durationUs > 0 && done > 0) (done * 100 / durationUs).toInt().coerceAtMost(99) else null
        }

        fun cancel() {
            cancelled.set(true)
            if (finished) return
            finished = true
            transformer.cancel()
            part.discard()
        }
    }

    /** Panggil dari Dispatchers.IO. Null bila berkas tidak terbaca. */
    fun inspect(context: Context, uri: Uri): Source? = runCatching {
        val size = context.contentResolver.openFileDescriptor(uri, "r")?.use { it.statSize } ?: 0L
        val target = File(File(context.cacheDir, DIR), "${uri.lastPathSegment}_$size.mp4")
        val title = context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { if (it.moveToFirst()) it.getString(0) else null }
        val outputName = "${title?.substringBeforeLast('.') ?: "video"}_1080p_${uri.lastPathSegment}.mp4"
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, uri)
            fun number(key: Int) = retriever.extractMetadata(key)?.toLongOrNull() ?: 0L
            val rotated = number(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION) % 180L != 0L
            val w = number(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH).toInt()
            val h = number(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT).toInt()
            val storage = context.getSystemService(StorageManager::class.java)
            val free = runCatching { storage.getAllocatableBytes(storage.getUuidForPath(context.cacheDir)) }
                .getOrDefault(Long.MAX_VALUE)
            Source(
                width = if (rotated) h else w,
                height = if (rotated) w else h,
                durationMs = number(MediaMetadataRetriever.METADATA_KEY_DURATION),
                target = target,
                outputName = outputName,
                existing = findSaved(context, outputName),
                freeBytes = free
            )
        } finally {
            retriever.release()
        }
    }.onFailure { Log.w(TAG, "Video tidak bisa diperiksa", it) }.getOrNull()

    /** Membuang sisa berkas sementara. Mengembalikan alasan bila tidak bisa mulai. */
    fun prepare(source: Source): String? {
        val dir = source.target.parentFile ?: return "Cache tidak tersedia"
        if (!dir.isDirectory && !dir.mkdirs()) return "Cache tidak tersedia"
        dir.listFiles().orEmpty().forEach { it.discard() }
        // Dua kali: berkas sementara dan hasil di Galeri ada bersamaan saat menyimpan.
        return if (source.freeBytes < source.estimatedBytes * 2 + SPARE_BYTES) "Ruang simpan tidak cukup" else null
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
                val cancelled = handle?.cancelled ?: return
                val main = Handler(Looper.getMainLooper())
                Thread {
                    val saved = runCatching { saveToGallery(context, part, source.outputName, cancelled) }
                    part.discard()
                    main.post {
                        saved.fold(
                            onSuccess = {
                                if (cancelled.get()) context.contentResolver.delete(it, null, null) else onDone(it)
                            },
                            onFailure = {
                                Log.w(TAG, "Hasil tidak bisa disimpan", it)
                                if (!cancelled.get()) onFailed("Hasil tidak bisa disimpan ke Galeri")
                            }
                        )
                    }
                }.start()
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
            .setVideoMimeType(MimeTypes.VIDEO_H265)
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
            .setEffects(Effects(emptyList<AudioProcessor>(), listOf(Presentation.createForHeight(targetHeight), meter)))
            .build()
        val export = Export(transformer, part, processedUs, source.durationMs * 1_000)
        handle = export
        transformer.start(item, part.path)
        return export
    }
}

private fun findSaved(context: Context, name: String): Uri? {
    val collection = MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
    return context.contentResolver.query(
        collection,
        arrayOf(MediaStore.MediaColumns._ID),
        "${MediaStore.MediaColumns.DISPLAY_NAME} = ? AND ${MediaStore.MediaColumns.RELATIVE_PATH} = ?",
        arrayOf(name, GALLERY_PATH),
        null
    )?.use { if (it.moveToFirst()) Uri.withAppendedPath(collection, it.getLong(0).toString()) else null }
}

/** Jangan di utas utama. Baris yang setengah jadi dihapus bila gagal atau dibatalkan. */
private fun saveToGallery(context: Context, file: File, name: String, cancelled: AtomicBoolean): Uri {
    val resolver = context.contentResolver
    val values = ContentValues().apply {
        put(MediaStore.MediaColumns.DISPLAY_NAME, name)
        put(MediaStore.MediaColumns.MIME_TYPE, MimeTypes.VIDEO_MP4)
        put(MediaStore.MediaColumns.RELATIVE_PATH, GALLERY_PATH)
        put(MediaStore.MediaColumns.IS_PENDING, 1)
    }
    val collection = MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
    val target = checkNotNull(resolver.insert(collection, values)) { "Galeri menolak berkas baru" }
    var complete = false
    try {
        checkNotNull(resolver.openOutputStream(target)) { "Galeri tidak bisa ditulis" }.use { out ->
            file.inputStream().use { input ->
                val buffer = ByteArray(COPY_BUFFER_BYTES)
                var count = input.read(buffer)
                while (count >= 0) {
                    check(!cancelled.get()) { "Dibatalkan" }
                    out.write(buffer, 0, count)
                    count = input.read(buffer)
                }
            }
        }
        val published = ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }
        check(resolver.update(target, published, null, null) == 1) { "Berkas tidak terbit di Galeri" }
        complete = true
    } finally {
        if (!complete) resolver.delete(target, null, null)
    }
    return target
}
