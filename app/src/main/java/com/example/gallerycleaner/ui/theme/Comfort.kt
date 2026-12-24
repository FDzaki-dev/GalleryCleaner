package com.example.gallerycleaner.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance

private val SoftInk = Color(0xFF23222B)
private const val SOFTEN = 0.12f
private const val MIN_CONTRAST = 4.5f
private const val STEPS = 5

/** Redam permukaan mode Terang agar tidak menyilaukan; rona tema tetap terbaca. */
internal fun Color.softened(): Color = lerp(this, SoftInk, SOFTEN)

/** Hanya permukaan yang diredam; aksen dan warna teks dibiarkan. */
internal fun ColorScheme.softened(): ColorScheme = copy(
    background = background.softened(),
    surface = surface.softened(),
    surfaceVariant = surfaceVariant.softened(),
    surfaceBright = surfaceBright.softened(),
    surfaceDim = surfaceDim.softened(),
    surfaceContainerLowest = surfaceContainerLowest.softened(),
    surfaceContainerLow = surfaceContainerLow.softened(),
    surfaceContainer = surfaceContainer.softened(),
    surfaceContainerHigh = surfaceContainerHigh.softened(),
    surfaceContainerHighest = surfaceContainerHighest.softened()
)

private fun contrast(a: Color, b: Color): Float {
    val x = a.luminance() + 0.05f
    val y = b.luminance() + 0.05f
    return if (x > y) x / y else y / x
}

/** Geser [color] ke arah [ink] secukupnya sampai terbaca di atas [background]. */
internal fun readableOn(color: Color, background: Color, ink: Color): Color {
    for (step in 0 until STEPS) {
        val candidate = lerp(color, ink, step / STEPS.toFloat())
        if (contrast(candidate, background) >= MIN_CONTRAST) return candidate
    }
    return ink
}
