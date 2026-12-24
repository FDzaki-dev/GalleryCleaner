package com.example.gallerycleaner.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.IntOffset

private val IosEasing = CubicBezierEasing(0.32f, 0.72f, 0f, 1f)
private const val DURATION_MS = 350
private const val PARALLAX = 0.3f
private const val DIMMED = 0.7f
private const val DISSOLVE_MS = 300
private val dissolve = tween<Float>(DISSOLVE_MS, easing = FastOutSlowInEasing)

/** Dorong/tarik ala iOS. [depth] tujuan menentukan lapisan: yang lebih dalam selalu di atas. */
fun iosTransition(forward: Boolean, depth: Int): ContentTransform {
    val slide = tween<IntOffset>(DURATION_MS, easing = IosEasing)
    val dim = tween<Float>(DURATION_MS, easing = IosEasing)
    val behind: (Int) -> Int = { -(it * PARALLAX).toInt() }
    val enter = if (forward) {
        slideInHorizontally(slide) { it }
    } else {
        slideInHorizontally(slide, behind) + fadeIn(dim, initialAlpha = DIMMED)
    }
    val exit = if (forward) {
        slideOutHorizontally(slide, behind) + fadeOut(dim, targetAlpha = DIMMED)
    } else {
        slideOutHorizontally(slide) { it }
    }
    return ContentTransform(enter, exit, targetContentZIndex = depth.toFloat(), sizeTransform = null)
}

/** Halaman buram dengan lapisan gambar sendiri, agar geser tidak tembus dan tidak menggambar ulang. */
@Composable
fun IosPage(content: @Composable () -> Unit) {
    AppCanvas(Modifier.fillMaxSize().graphicsLayer {}) {
        content()
    }
}

/** Cross-dissolve untuk tujuan tanpa hubungan urutan: hanya alpha lapisan yang berubah. */
fun dissolveTransition(): ContentTransform =
    ContentTransform(fadeIn(dissolve), fadeOut(dissolve), sizeTransform = null)

/**
 * Halaman modal yang larut masuk dan keluar (cross-dissolve).
 * Semua jalur tutup harus memanggil `close`; [onDismiss] dipanggil setelah animasi selesai.
 */
@Composable
fun DissolveModal(onDismiss: () -> Unit, modifier: Modifier = Modifier, content: @Composable (close: () -> Unit) -> Unit) {
    // Setelah layar diputar, halaman yang sudah terbuka tidak masuk ulang.
    var entered by rememberSaveable { mutableStateOf(false) }
    val state = remember { MutableTransitionState(entered).apply { targetState = true } }
    val close: () -> Unit = remember(state) { { state.targetState = false } }
    val latest by rememberUpdatedState(onDismiss)
    LaunchedEffect(Unit) { entered = true }
    LaunchedEffect(state.isIdle, state.currentState) {
        if (state.isIdle && !state.currentState && !state.targetState) latest()
    }
    BackHandler(onBack = close)
    AnimatedVisibility(
        visibleState = state,
        modifier = modifier,
        enter = fadeIn(dissolve),
        exit = fadeOut(dissolve)
    ) {
        content(close)
    }
}
