package com.example.gallerycleaner.ui.components

import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.IntOffset

private val IosEasing = CubicBezierEasing(0.32f, 0.72f, 0f, 1f)
private const val DURATION_MS = 350
private const val PARALLAX = 0.3f
private const val DIMMED = 0.7f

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
    Box(Modifier.fillMaxSize().graphicsLayer {}.background(rememberReliefTokens().canvas)) {
        content()
    }
}
