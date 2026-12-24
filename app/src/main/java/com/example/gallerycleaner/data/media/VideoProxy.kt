package com.example.gallerycleaner

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.storage.StorageManager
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
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import androidx.media3.transformer.VideoEncoderSettings
import java.io.File
import java.nio.ByteBuffer
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLongArray

private const val TAG = "VideoProxy"
private const val DIR = "video_proxy"
private const val MB = 1024L * 1024L
private const val CACHE_LIMIT_BYTES = 500 * MB
private const val SPARE_BYTES = 500 * MB
private const val VIDEO_BITRATE = 8_000_000
private const val AUDIO_BYTES_PER_SECOND = 32_000L
private const val SHORT_SIDE = 1080
private const val SPLIT_MIN_DURATION_MS = 8_000L
private const val SPLIT_MIN_CORES = 8
private const val SPLIT_SCAN_SAMPLES = 32
private const val SAMPLE_BUFFER_BYTES = 4 * 1024 * 1024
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

    /** Titik potong di bingkai kunci; [secondStartUs] adalah waktu bingkai pertama bagian kedua. */
    data class Split(val cutMs: Long, val firstStartUs: Long, val secondStartUs: Long)

    data class Source(
        val width: Int,
        val height: Int,
        val durationMs: Long,
        val target: File,
        val ready: Boolean,
        val freeBytes: Long,
        val split: Split?
    ) {
        val needsCopy: Boolean get() = minOf(width, height) > SHORT_SIDE
        val estimatedBytes: Long get() = durationMs * (VIDEO_BITRATE / 8 + AUDIO_BYTES_PER_SECOND) / 1_000
    }

    /** Panggil dari Dispatchers.IO. Null bila berkas tidak terbaca. */
    fun inspect(context: Context, uri: Uri): Source? = runCatching {
        val size = context.contentResolver.openFileDescriptor(uri, "r")?.use { it.statSize } ?: 0L
        val target = File(File(context.cacheDir, DIR), "${uri.lastPathSegment}_$size.mp4")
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
                freeBytes = free,
                split = if (ready) null else planSplit(context, uri, number(MediaMetadataRetriever.METADATA_KEY_DURATION))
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
    ): Export = Export(context, uri, source, onDone, onFailed).also { it.start() }

    /**
     * Pegangan ekspor yang berjalan. Dipakai hanya dari utas utama.
     * Bila [Source.split] ada, dua bagian video disalin bersamaan lalu disambung;
     * kalau jalur itu gagal, diulang sekali dengan satu jalur biasa.
     */
    class Export internal constructor(
        private val context: Context,
        private val uri: Uri,
        private val source: Source,
        private val onDone: (Uri) -> Unit,
        private val onFailed: (String) -> Unit
    ) {
        private val part = File(source.target.path + ".part")
        private val segments = listOf(File(source.target.path + ".0.part"), File(source.target.path + ".1.part"))
        private val transformers = mutableListOf<Transformer>()
        private val processedUs = AtomicLongArray(segments.size)
        private val main = Handler(Looper.getMainLooper())
        private var cancelled = AtomicBoolean(false)
        private var completed = 0
        private var finished = false

        /** Dihitung dari bingkai yang sudah diolah, bukan dari bagian berkas yang sudah dibaca. */
        fun percent(): Int? {
            val totalUs = source.durationMs * 1_000
            val doneUs = processedUs.get(0) + processedUs.get(1)
            return if (totalUs > 0 && doneUs > 0) (doneUs * 100 / totalUs).toInt().coerceAtMost(99) else null
        }

        fun cancel() {
            if (finished) return
            finished = true
            release()
        }

        internal fun start() {
            val split = source.split
            if (split == null) {
                startSingle()
                return
            }
            val durationUs = source.durationMs * 1_000
            val clips = listOf(
                Media3MediaItem.ClippingConfiguration.Builder().setEndPositionMs(split.cutMs).build(),
                Media3MediaItem.ClippingConfiguration.Builder().setStartPositionMs(split.cutMs).build()
            )
            val lengthsUs = listOf(split.cutMs * 1_000, durationUs - split.cutMs * 1_000)
            clips.forEachIndexed { index, clip ->
                val media = Media3MediaItem.Builder().setUri(uri).setClippingConfiguration(clip).build()
                transcode(
                    media = media,
                    output = segments[index],
                    removeAudio = true,
                    slot = index,
                    lengthUs = lengthsUs[index],
                    whenDone = {
                        completed++
                        if (completed == segments.size) joinSegments(split)
                    },
                    whenFailed = { fallBack(it) }
                )
            }
        }

        private fun startSingle() {
            transcode(
                media = Media3MediaItem.fromUri(uri),
                output = part,
                removeAudio = false,
                slot = 0,
                lengthUs = source.durationMs * 1_000,
                whenDone = { publish() },
                whenFailed = { fail("Gagal membuat salinan: ${it.errorCodeName}", it) }
            )
        }

        private fun transcode(
            media: Media3MediaItem,
            output: File,
            removeAudio: Boolean,
            slot: Int,
            lengthUs: Long,
            whenDone: () -> Unit,
            whenFailed: (ExportException) -> Unit
        ) {
            val listener = object : Transformer.Listener {
                override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                    if (finished) return
                    processedUs.set(slot, lengthUs)
                    whenDone()
                }

                override fun onError(composition: Composition, exportResult: ExportResult, exportException: ExportException) {
                    if (!finished) whenFailed(exportException)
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
            val targetHeight = if (source.height > source.width) {
                SHORT_SIDE * source.height / source.width / 2 * 2
            } else {
                SHORT_SIDE
            }
            // Matriks identitas: tidak mengubah gambar, hanya mencatat bingkai yang sudah diolah.
            var firstUs = -1L
            val meter = RgbMatrix { timeUs, _ ->
                if (firstUs < 0) firstUs = timeUs
                processedUs.set(slot, (timeUs - firstUs).coerceIn(0L, lengthUs))
                IDENTITY
            }
            val item = EditedMediaItem.Builder(media)
                .setRemoveAudio(removeAudio)
                .setEffects(Effects(emptyList<AudioProcessor>(), listOf(Presentation.createForHeight(targetHeight), meter)))
                .build()
            transformers.add(transformer)
            transformer.start(item, output.path)
        }

        private fun joinSegments(split: Split) {
            val stop = cancelled
            val offsetsUs = listOf(split.firstStartUs, split.secondStartUs)
            Thread {
                val result = runCatching { join(context, uri, segments, offsetsUs, part, stop) }
                main.post {
                    if (finished) {
                        part.discard()
                    } else {
                        result.fold(onSuccess = { publish() }, onFailure = { fallBack(it) })
                    }
                }
            }.start()
        }

        private fun fallBack(error: Throwable) {
            Log.w(TAG, "Salinan paralel gagal, diulang satu jalur", error)
            release()
            cancelled = AtomicBoolean(false)
            processedUs.set(0, 0L)
            processedUs.set(1, 0L)
            startSingle()
        }

        private fun publish() {
            finished = true
            segments.forEach { it.discard() }
            if (part.renameTo(source.target)) {
                onDone(Uri.fromFile(source.target))
            } else {
                part.discard()
                onFailed("Salinan tidak bisa disimpan")
            }
        }

        private fun fail(message: String, error: Throwable) {
            finished = true
            Log.w(TAG, "Salinan 1080p gagal", error)
            release()
            onFailed(message)
        }

        private fun release() {
            cancelled.set(true)
            transformers.forEach { it.cancel() }
            transformers.clear()
            segments.forEach { it.discard() }
            part.discard()
        }
    }
}

private fun MediaExtractor.trackOf(prefix: String): Int? = (0 until trackCount)
    .firstOrNull { getTrackFormat(it).getString(MediaFormat.KEY_MIME)?.startsWith(prefix) == true }

/** Null berarti satu jalur: video pendek, chip kurang dari 8 inti, audio bukan AAC, atau tanpa bingkai kunci di tengah. */
private fun planSplit(context: Context, uri: Uri, durationMs: Long): VideoProxy.Split? = runCatching {
    if (durationMs < SPLIT_MIN_DURATION_MS || Runtime.getRuntime().availableProcessors() < SPLIT_MIN_CORES) {
        return@runCatching null
    }
    val extractor = MediaExtractor()
    try {
        extractor.setDataSource(context, uri, null)
        val audio = extractor.trackOf("audio/")
        val aac = audio == null ||
            extractor.getTrackFormat(audio).getString(MediaFormat.KEY_MIME) == MimeTypes.AUDIO_AAC
        val video = extractor.trackOf("video/")
        if (video == null || !aac) return@runCatching null
        extractor.selectTrack(video)
        val firstUs = extractor.sampleTime
        val durationUs = durationMs * 1_000
        extractor.seekTo(durationUs / 2, MediaExtractor.SEEK_TO_CLOSEST_SYNC)
        val keyUs = extractor.sampleTime
        if (keyUs !in durationUs / 4..durationUs * 3 / 4) return@runCatching null
        // Dibulatkan ke atas: bingkai kunci ikut bagian pertama, tidak ada bingkai hilang atau ganda.
        val cutMs = (keyUs + 999) / 1_000
        var secondUs = Long.MAX_VALUE
        var scanned = 0
        while (scanned < SPLIT_SCAN_SAMPLES && extractor.advance()) {
            val timeUs = extractor.sampleTime
            if (timeUs >= cutMs * 1_000) secondUs = minOf(secondUs, timeUs)
            scanned++
        }
        if (secondUs == Long.MAX_VALUE) null else VideoProxy.Split(cutMs, firstUs, secondUs)
    } finally {
        extractor.release()
    }
}.onFailure { Log.w(TAG, "Titik potong tidak ditemukan", it) }.getOrNull()

/** Menyambung video tiap bagian dan memakai audio asli utuh, tanpa encode ulang. Jangan di utas utama. */
private fun join(
    context: Context,
    uri: Uri,
    segments: List<File>,
    offsetsUs: List<Long>,
    output: File,
    cancelled: AtomicBoolean
) {
    val videos = segments.map { MediaExtractor() }
    val audio = MediaExtractor()
    var muxer: MediaMuxer? = null
    try {
        val formats = videos.mapIndexed { index, extractor ->
            extractor.setDataSource(segments[index].path)
            val track = checkNotNull(extractor.trackOf("video/")) { "Bagian tanpa video" }
            extractor.selectTrack(track)
            extractor.getTrackFormat(track)
        }
        // Satu trek hanya punya satu konfigurasi codec; bagian yang berbeda tidak boleh disambung.
        for (key in listOf("csd-0", "csd-1")) {
            check(formats.map { it.getByteBuffer(key) }.distinct().size == 1) { "Konfigurasi encoder berbeda" }
        }
        val rotation = MediaMetadataRetriever().let { retriever ->
            try {
                retriever.setDataSource(segments.first().path)
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
            } finally {
                retriever.release()
            }
        }
        val writer = MediaMuxer(output.path, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        muxer = writer
        writer.setOrientationHint(rotation)
        val videoTrack = writer.addTrack(formats.first())
        audio.setDataSource(context, uri, null)
        val audioTrack = audio.trackOf("audio/")?.let {
            audio.selectTrack(it)
            writer.addTrack(audio.getTrackFormat(it))
        }
        writer.start()
        videos.forEachIndexed { index, extractor ->
            copySamples(extractor, writer, videoTrack, offsetsUs[index] - extractor.sampleTime, cancelled)
        }
        if (audioTrack != null) copySamples(audio, writer, audioTrack, 0L, cancelled)
        writer.stop()
    } finally {
        muxer?.release()
        audio.release()
        videos.forEach { it.release() }
    }
}

private fun copySamples(
    from: MediaExtractor,
    to: MediaMuxer,
    track: Int,
    shiftUs: Long,
    cancelled: AtomicBoolean
) {
    val buffer = ByteBuffer.allocateDirect(SAMPLE_BUFFER_BYTES)
    val info = MediaCodec.BufferInfo()
    var size = from.readSampleData(buffer, 0)
    while (size >= 0) {
        check(!cancelled.get()) { "Dibatalkan" }
        val isKey = from.sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC != 0
        info.set(
            0,
            size,
            (from.sampleTime + shiftUs).coerceAtLeast(0L),
            if (isKey) MediaCodec.BUFFER_FLAG_KEY_FRAME else 0
        )
        to.writeSampleData(track, buffer, info)
        from.advance()
        size = from.readSampleData(buffer, 0)
    }
}
