package com.example.gallerycleaner

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest

/**
 * Renders a photo, GIF, or video thumbnail with one consistent API, via
 * Coil (the video frame decoder is registered once, app-wide, in
 * GalleryCleanerApp's shared ImageLoader — this function doesn't need to
 * know the difference between a photo URI and a video URI to load either).
 *
 * Every screen that shows a MediaItem — home covers, trash grid, filmstrip,
 * swipe card, fullscreen viewer — goes through this one function, which is
 * why the play-badge added below for [MediaType.VIDEO] (Batch40, Audit Gap
 * P0 #1) shows up everywhere a video thumbnail can appear without needing
 * to touch each of those screens individually.
 *
 * Gambar tampil langsung tanpa crossfade, supaya tidak ada yang beranimasi saat digulir.
 *
 * @param lowMemory Dekode RGB_565 tanpa bitmap perangkat keras untuk daftar besar
 *   (sampul, kisi Sampah, filmstrip). Keduanya harus dipasang bersama, sebab bitmap
 *   perangkat keras mengabaikan `bitmapConfig`.
 */
@Composable
fun MediaPreview(
    item: MediaItem,
    contentScale: ContentScale,
    decodeSize: Int,
    modifier: Modifier = Modifier,
    lowMemory: Boolean = false
) {
    val context = LocalContext.current
    // Previously built inline (no remember) — a fresh ImageRequest was
    // allocated on every recomposition of this function even when the image
    // itself hadn't changed, which is wasted allocation + Coil pipeline work
    // in every scrolling grid/row/filmstrip that calls this. Keyed on the
    // actual inputs, so it only rebuilds when the image, its decode size, or
    // its memory mode genuinely change — same request, computed less often.
    val request = remember(item.uri, decodeSize, lowMemory) {
        ImageRequest.Builder(context)
            .data(item.uri)
            .size(decodeSize)
            .apply {
                if (lowMemory) {
                    allowHardware(false)
                    bitmapConfig(Bitmap.Config.RGB_565)
                }
            }
            .build()
    }
    Box(modifier = modifier) {
        AsyncImage(
            model = request,
            contentDescription = item.displayName,
            contentScale = contentScale,
            modifier = Modifier.matchParentSize()
        )
        // Batch40 (Audit Gap P0 #1): the only visual cue that an item is a
        // video rather than a still photo — MediaPreview otherwise renders
        // both identically (a static decoded frame). Duration label / tap-
        // to-play are deliberately NOT part of this batch's scope; see
        // PROJECT_STATE.md Batch40 for what's deferred and why.
        if (item.mediaType == MediaType.VIDEO) {
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(28.dp)
                    .background(Color.Black.copy(alpha = 0.45f), CircleShape)
            ) {
                Icon(
                    imageVector = Icons.Filled.PlayArrow,
                    contentDescription = "Video",
                    tint = Color.White,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(18.dp)
                )
            }
        }
    }
}
