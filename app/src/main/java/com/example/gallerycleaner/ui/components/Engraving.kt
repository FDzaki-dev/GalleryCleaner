package com.example.gallerycleaner.ui.components

import android.util.LruCache
import androidx.compose.ui.draw.CacheDrawScope
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.example.gallerycleaner.ui.theme.MaterialStyle

private data class CarvingKey(val style: MaterialStyle, val width: Float, val height: Float, val density: Float)

/** Jalur ukiran dipakai ulang antar kartu seukuran. Hanya diakses dari utas utama. */
private val carvings = LruCache<CarvingKey, Path>(64)

/**
 * Ukiran tipis pada permukaan kartu dan panel: satu garis gelap dan satu garis
 * terang yang bergeser, sehingga terbaca terpahat. Null untuk tombol beraksen
 * dan permukaan yang terlalu kecil. Jalur dibuat sekali per ukuran lalu disimpan.
 */
internal fun CacheDrawScope.carvingFor(tokens: ReliefTokens, accent: Boolean): (DrawScope.() -> Unit)? {
    if (accent || size.width < 120.dp.toPx() || size.height < 56.dp.toPx()) return null
    val key = CarvingKey(tokens.motif, size.width, size.height, density)
    val path = carvings[key] ?: engraving(tokens.motif, size).also { carvings.put(key, it) }
    val stroke = Stroke(1.dp.toPx())
    val shift = 1.dp.toPx()
    val groove = tokens.cavity.copy(alpha = 0.8f)
    val catchLight = tokens.bevel.copy(alpha = 0.34f)
    return {
        translate(shift, shift) { drawPath(path, catchLight, style = stroke) }
        drawPath(path, groove, style = stroke)
    }
}

/** Motif khas tiap tema, ditaruh di tepi dan sudut agar tidak menimpa isi. */
private fun Density.engraving(style: MaterialStyle, size: Size): Path {
    val w = size.width
    val h = size.height
    val i = 6.dp.toPx()
    val r = minOf(h * 0.55f, 44.dp.toPx())
    val path = Path()
    when (style) {
        MaterialStyle.GLASS, MaterialStyle.SKEUO_LITE -> {
            path.innerFrame(size, i, 16.dp.toPx())
            path.corner(w - i, i, r * 0.7f, 90f)
            path.corner(w - i, i, r, 90f)
            path.sparkle(w - i - r * 1.35f, i + r * 0.4f, 5.dp.toPx())
        }
        MaterialStyle.NEUMORPH -> {
            val cut = 10.dp.toPx()
            path.moveTo(i + cut, i)
            path.lineTo(w - i - cut, i)
            path.lineTo(w - i, i + cut)
            path.lineTo(w - i, h - i - cut)
            path.lineTo(w - i - cut, h - i)
            path.lineTo(i + cut, h - i)
            path.lineTo(i, h - i - cut)
            path.lineTo(i, i + cut)
            path.close()
            for (k in 1..3) {
                val d = r * 0.3f * k
                path.moveTo(w - i - d, h - i)
                path.lineTo(w - i, h - i - d)
            }
        }
        MaterialStyle.CUPERTINO -> {
            path.innerFrame(size, i, 6.dp.toPx())
            for (k in 1..3) path.corner(w - i, i, r * k / 3f, 90f)
        }
        MaterialStyle.PAINTED -> {
            for (k in 0..2) {
                val d = r * (1f - k * 0.28f)
                path.moveTo(w - i - d * 2f, h - i)
                path.cubicTo(w - i - d * 1.4f, h - i - d * 0.9f, w - i - d * 0.7f, h - i - d * 0.2f, w - i, h - i - d)
            }
            path.moveTo(i, i + r * 0.6f)
            path.quadraticBezierTo(i + r * 0.1f, i + r * 0.1f, i + r, i)
        }
        MaterialStyle.HERITAGE -> {
            val at = i + 4.dp.toPx()
            val s = r * 0.45f
            for ((x, dx) in listOf(at to 1f, w - at to -1f)) {
                for ((y, dy) in listOf(at to 1f, h - at to -1f)) {
                    path.moveTo(x, y + s * dy)
                    path.quadraticBezierTo(x + s * 0.6f * dx, y + s * 0.6f * dy, x + s * dx, y)
                    path.moveTo(x, y)
                    path.lineTo(x + s * 0.4f * dx, y + s * 0.4f * dy)
                }
            }
        }
        MaterialStyle.SYNTHWAVE -> {
            path.innerFrame(size, i, 2.dp.toPx())
            // Matahari terbelah di sudut atas, kisi cakrawala di sudut bawah.
            path.corner(w - i, i, r * 0.8f, 90f)
            for (k in 1..3) {
                val y = i + r * 0.16f * k
                path.moveTo(w - i - r * 0.7f, y)
                path.lineTo(w - i, y)
                val x = w - i - r * 0.55f * k
                path.moveTo(w - i, h - i - r * 0.6f)
                path.lineTo(x, h - i)
            }
        }
        MaterialStyle.MANGROVE -> {
            path.innerFrame(size, i, 12.dp.toPx())
            val tip = Offset(w - i - r * 1.3f, i + r * 0.85f)
            path.moveTo(w - i, i)
            path.quadraticBezierTo(w - i - r, i, tip.x, tip.y)
            path.quadraticBezierTo(w - i - r * 0.2f, i + r * 0.9f, w - i, i)
            path.lineTo(tip.x, tip.y)
            for (k in 1..2) {
                val y = h - i - 5.dp.toPx() * k
                path.moveTo(i * 2f, y)
                path.quadraticBezierTo(i * 2f + r * 0.5f, y - 4.dp.toPx(), i * 2f + r, y)
                path.quadraticBezierTo(i * 2f + r * 1.5f, y + 4.dp.toPx(), i * 2f + r * 2f, y)
            }
        }
    }
    return path
}

private fun Path.innerFrame(size: Size, inset: Float, radius: Float) {
    addRoundRect(RoundRect(inset, inset, size.width - inset, size.height - inset, CornerRadius(radius)))
}

/** Seperempat lingkaran berpusat di sudut, mulai dari [start] derajat. */
private fun Path.corner(x: Float, y: Float, radius: Float, start: Float) {
    arcTo(Rect(x - radius, y - radius, x + radius, y + radius), start, 90f, true)
}

private fun Path.sparkle(x: Float, y: Float, radius: Float) {
    moveTo(x, y - radius)
    lineTo(x, y + radius)
    moveTo(x - radius, y)
    lineTo(x + radius, y)
}
