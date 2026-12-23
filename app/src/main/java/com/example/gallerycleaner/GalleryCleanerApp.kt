package com.example.gallerycleaner

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.drawable.BitmapDrawable
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.MediaStore
import android.util.Log
import android.util.Size
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.decode.DataSource
import coil.decode.ImageDecoderDecoder
import coil.decode.VideoFrameDecoder
import coil.disk.DiskCache
import coil.fetch.DrawableResult
import coil.fetch.FetchResult
import coil.fetch.Fetcher
import coil.memory.MemoryCache
import coil.request.Options
import coil.size.Dimension
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import rikka.shizuku.Shizuku
import java.io.IOException
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Without this, Coil only knows how to decode still images — pointing it at
 * an animated GIF's content URI produces a garbled/frozen preview instead of
 * a real animated thumbnail. Registering the gif decoder here fixes that
 * everywhere in the app (home screen cover, swipe cards, trash grid) via the
 * one shared loader. VideoFrameDecoder (Batch40, Audit Gap P0 #1) does the
 * same job for video URIs — without it, Coil has no decoder that can handle
 * a video content URI at all, and every video thumbnail across the app
 * would fail to load silently.
 *
 * Memory cache is capped to an explicit percentage rather than left at
 * Coil's default. Coil's default sizes the cache off *available* app
 * memory (via ActivityManager) — which means turning on `largeHeap` in the
 * manifest doesn't just give the JVM more headroom, it also silently lets
 * this cache grow larger, since there's more "available memory" to take a
 * percentage of. That's exactly backwards for actually fixing a memory
 * problem: it masks per-bitmap waste (duplicate cache entries, bitmaps
 * decoded at the wrong config) behind a bigger budget instead of removing
 * the waste. Pinning this to a fixed, modest percentage keeps cache
 * behavior predictable regardless of largeHeap, so real fixes (matching
 * decode sizes, RGB_565 for grids — see MediaPreview.kt) are what actually
 * reduces memory pressure, not a bigger container to hide it in.
 *
 * The disk cache is new too: content URIs are local, so this isn't about
 * avoiding network cost — it's about not re-running the decode pipeline
 * (read + resample + color-convert) every single time the user scrolls back
 * to a photo already seen this session, which is where a lot of the
 * transient allocation churn during fast swiping was coming from.
 */
class GalleryCleanerApp : Application(), ImageLoaderFactory {

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val compileStarted = AtomicBoolean(false)

    override fun onCreate() {
        super.onCreate()
        // Built-in crash logger — installed first so it captures crashes
        // from anything that initializes after this point too.
        CrashLogger.install(this)
        // Binder Shizuku datang belakangan; pendengar "sticky" juga menangkap yang sudah ada.
        Shizuku.addBinderReceivedListenerSticky { compileAfterUpdate() }
    }

    /**
     * Mengompilasi app sekali setelah tiap pemasangan bila Shizuku sudah diizinkan.
     * Tidak pernah meminta izin sendiri. Bila gagal atau terputus, diulang pada pembukaan berikutnya.
     */
    private fun compileAfterUpdate() {
        if (!ShizukuShell.ready() || !compileStarted.compareAndSet(false, true)) return
        appScope.launch {
            val prefs = getSharedPreferences(ENGINE_PREFS, Context.MODE_PRIVATE)
            val installed = packageManager.getPackageInfo(packageName, 0).lastUpdateTime
            if (prefs.getLong(KEY_COMPILED_INSTALL, 0L) == installed) return@launch
            // Beri jalan bagi layar pertama sebelum pekerjaan berat dimulai.
            delay(COMPILE_DELAY_MS)
            try {
                val result = ShizukuShell.run(this@GalleryCleanerApp, ShellTask.COMPILE).trim()
                if (result.startsWith("Success")) {
                    prefs.edit().putLong(KEY_COMPILED_INSTALL, installed).apply()
                } else {
                    Log.w(ENGINE_TAG, "Kompilasi otomatis gagal: $result")
                }
            } catch (e: IOException) {
                Log.w(ENGINE_TAG, "Kompilasi otomatis gagal", e)
            }
        }
    }

    override fun newImageLoader(): ImageLoader =
        ImageLoader.Builder(this)
            .components {
                add(VideoThumbnailFetcher.Factory())
                add(ImageDecoderDecoder.Factory())
                add(VideoFrameDecoder.Factory())
            }
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizePercent(0.15) // fixed, not tied to largeHeap's bigger "available memory"
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("image_cache"))
                    .maxSizePercent(0.02)
                    .build()
            }
            .build()
}

private const val VIDEO_THUMB_FALLBACK_PX = 1024

// Titik ambil bingkai (bagian dari durasi) bila thumbnail sistem gagal atau gelap.
private val VIDEO_THUMB_POSITIONS = floatArrayOf(0.1f, 0.35f, 0.6f)
private const val DARK_LUMA_LIMIT = 16
private const val LUMA_SAMPLES = 8
private const val ENGINE_TAG = "AppEngine"
private const val VIDEO_THUMB_TAG = "VideoThumbnail"
private const val ENGINE_PREFS = "engine"
private const val KEY_COMPILED_INSTALL = "compiled_install_time"
private const val COMPILE_DELAY_MS = 5_000L

/**
 * Thumbnail video dari cache sistem (MediaStore). Bila gagal atau nyaris hitam,
 * bingkai dicari di beberapa titik video. Mengembalikan null bila bukan video
 * atau semuanya gagal, sehingga Coil lanjut ke VideoFrameDecoder.
 */
private class VideoThumbnailFetcher(
    private val context: Context,
    private val uri: Uri,
    private val options: Options
) : Fetcher {

    override suspend fun fetch(): FetchResult? {
        if (context.contentResolver.getType(uri)?.startsWith("video/") != true) return null
        val width = (options.size.width as? Dimension.Pixels)?.px ?: VIDEO_THUMB_FALLBACK_PX
        val height = (options.size.height as? Dimension.Pixels)?.px ?: VIDEO_THUMB_FALLBACK_PX
        val system = systemThumbnail(width, height)
        val bitmap = system?.takeUnless { it.isNearlyBlack() }
            ?: frameFromVideo(width, height)
            // Video yang memang gelap tetap memakai thumbnail sistemnya.
            ?: system
        if (bitmap == null) {
            Log.w(VIDEO_THUMB_TAG, "Thumbnail video tidak bisa dibuat")
            return null
        }
        return DrawableResult(
            drawable = BitmapDrawable(context.resources, bitmap),
            isSampled = true,
            dataSource = DataSource.DISK
        )
    }

    private fun systemThumbnail(width: Int, height: Int): Bitmap? = try {
        context.contentResolver.loadThumbnail(uri, Size(width, height), null)
    } catch (e: IOException) {
        logFailure(e)
    } catch (e: SecurityException) {
        logFailure(e)
    } catch (e: IllegalArgumentException) {
        logFailure(e)
    }

    /** Bingkai pertama yang tidak gelap; bila semua gelap, bingkai pertama yang terbaca. */
    private fun frameFromVideo(width: Int, height: Int): Bitmap? {
        val retriever = MediaMetadataRetriever()
        return try {
            runCatching {
                retriever.setDataSource(context, uri)
                val durationUs = 1_000L *
                    (retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L)
                var firstReadable: Bitmap? = null
                var bright: Bitmap? = null
                for (position in VIDEO_THUMB_POSITIONS) {
                    val frame = retriever.getScaledFrameAtTime(
                        (durationUs * position).toLong(),
                        MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                        width,
                        height
                    ) ?: continue
                    if (firstReadable == null) firstReadable = frame
                    if (!frame.isNearlyBlack()) {
                        bright = frame
                        break
                    }
                }
                bright ?: firstReadable
            }.onFailure { Log.d(VIDEO_THUMB_TAG, "Bingkai video gagal dibaca", it) }.getOrNull()
        } finally {
            retriever.release()
        }
    }

    private fun Bitmap.isNearlyBlack(): Boolean {
        val readable = if (config == Bitmap.Config.HARDWARE) copy(Bitmap.Config.ARGB_8888, false) else this
        var total = 0
        for (x in 0 until LUMA_SAMPLES) {
            for (y in 0 until LUMA_SAMPLES) {
                val pixel = readable.getPixel(
                    (2 * x + 1) * readable.width / (2 * LUMA_SAMPLES),
                    (2 * y + 1) * readable.height / (2 * LUMA_SAMPLES)
                )
                total += maxOf(Color.red(pixel), Color.green(pixel), Color.blue(pixel))
            }
        }
        return total / (LUMA_SAMPLES * LUMA_SAMPLES) < DARK_LUMA_LIMIT
    }

    private fun logFailure(cause: Exception): Bitmap? {
        Log.d(VIDEO_THUMB_TAG, "Thumbnail sistem gagal", cause)
        return null
    }

    class Factory : Fetcher.Factory<Uri> {
        override fun create(data: Uri, options: Options, imageLoader: ImageLoader): Fetcher? =
            if (data.scheme == "content" && data.authority == MediaStore.AUTHORITY) {
                VideoThumbnailFetcher(options.context, data, options)
            } else null
    }
}
