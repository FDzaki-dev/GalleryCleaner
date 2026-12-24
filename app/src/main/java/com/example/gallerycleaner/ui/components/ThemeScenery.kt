package com.example.gallerycleaner.ui.components

import android.util.LruCache
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.CacheDrawScope
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.gallerycleaner.ui.theme.MangroveColors
import com.example.gallerycleaner.ui.theme.MaterialStyle

private data class SceneryKey(
    val style: MaterialStyle,
    val tokens: ReliefTokens,
    val mangrove: MangroveColors,
    val width: Int,
    val density: Float
)

/** Latar berkontras rendah, jadi cukup dipanggang setengah resolusi: seperempat memori dan waktu. */
private const val BAKE_SCALE = 0.5f
private const val CACHE_BYTES = 24 * 1024 * 1024
private const val BYTES_PER_PIXEL = 4

/**
 * Cukup untuk semua tema dalam satu mode, sehingga ganti tema bolak-balik tidak
 * memanggang ulang. Hanya diakses dari utas utama saat menggambar.
 */
private val baked = object : LruCache<SceneryKey, ImageBitmap>(CACHE_BYTES) {
    override fun sizeOf(key: SceneryKey, value: ImageBitmap): Int = value.width * value.height * BYTES_PER_PIXEL
}

/**
 * Latar tiap tema, dirender sekali ke bitmap lalu cukup disalin. Area yang menyusut
 * memakai bitmap yang sama, jadi perubahan tinggi tidak memanggang ulang.
 * Sengaja berkontras rendah agar teks di atasnya tetap terbaca.
 */
internal fun Modifier.themeScenery(
    style: MaterialStyle,
    tokens: ReliefTokens,
    mangrove: MangroveColors
): Modifier = drawWithCache {
    val width = size.width.toInt()
    val height = size.height.toInt()
    if (width <= 0 || height <= 0) return@drawWithCache onDrawBehind {}
    val key = SceneryKey(style, tokens, mangrove, width, density)
    val needed = (height * BAKE_SCALE).toInt().coerceAtLeast(1)
    // Dipakai ulang bila tingginya hanya menyusut sedikit; area jauh lebih pendek dipanggang sendiri.
    val bitmap = baked[key]?.takeIf { it.height >= needed && needed * 2 >= it.height }
        ?: bake(key, needed).also { baked.put(key, it) }
    val target = IntSize(width, height)
    onDrawBehind { drawImage(bitmap, dstSize = target) }
}

private fun CacheDrawScope.bake(key: SceneryKey, height: Int): ImageBitmap {
    val width = (key.width * BAKE_SCALE).toInt().coerceAtLeast(1)
    val bitmap = ImageBitmap(width, height)
    val area = Size(width.toFloat(), height.toFloat())
    val scaled = Density(density * BAKE_SCALE, fontScale)
    CanvasDrawScope().draw(scaled, layoutDirection, Canvas(bitmap), area) {
        drawRect(key.tokens.canvas)
        when (key.style) {
            MaterialStyle.MANGROVE -> mangroveScene(key.tokens, key.mangrove)
            MaterialStyle.SYNTHWAVE -> horizonScene(key.tokens)
            MaterialStyle.HERITAGE -> arcadeScene(key.tokens)
            MaterialStyle.NEUMORPH -> facetScene(key.tokens)
            MaterialStyle.CUPERTINO -> orbitScene(key.tokens)
            MaterialStyle.PAINTED -> hillScene(key.tokens)
            MaterialStyle.GLASS, MaterialStyle.SKEUO_LITE -> nightScene(key.tokens)
        }
    }
    bitmap.prepareToDraw()
    return bitmap
}

private fun DrawScope.glow(color: Color, x: Float, y: Float, radius: Float): Brush = Brush.radialGradient(
    listOf(color, Color.Transparent),
    center = Offset(size.width * x, size.height * y),
    radius = (size.width * radius).coerceAtLeast(1f)
)

/** Bukit selebar layar: tepi atas bergelombang, isi sampai dasar. */
private fun DrawScope.ridge(left: Float, peak: Float, dip: Float, right: Float): Path = Path().apply {
    val w = size.width
    val h = size.height
    moveTo(0f, h * left)
    cubicTo(w * 0.22f, h * peak, w * 0.38f, h * peak, w * 0.55f, h * (peak + dip) / 2f)
    cubicTo(w * 0.72f, h * dip, w * 0.86f, h * dip, w, h * right)
    lineTo(w, h)
    lineTo(0f, h)
    close()
}

/** Bulan, pantulannya, pohon bakau berakar tunjang, air, dan kunang-kunang. */
private fun DrawScope.mangroveScene(tokens: ReliefTokens, colors: MangroveColors) {
    val w = size.width
    val h = size.height
    val water = Brush.verticalGradient(listOf(colors.waterTop, colors.waterBottom, colors.waterTop))
    val halo = glow(tokens.accent.copy(alpha = 0.16f), 0.76f, 0.40f, 0.6f)
    val moon = Offset(w * 0.76f, h * 0.40f)
    val shore = h * 0.76f
    val far = ridge(0.70f, 0.64f, 0.73f, 0.66f)
    val trunks = Path()
    val crowns = Path()
    // x, tinggi batang, lebar tajuk (semua pecahan dari layar).
    for ((x, rise, spread) in listOf(Triple(0.14f, 0.20f, 0.30f), Triple(0.88f, 0.15f, 0.26f), Triple(0.40f, 0.09f, 0.18f))) {
        val cx = w * x
        val top = shore - h * rise
        val knee = shore - h * rise * 0.35f
        trunks.moveTo(cx, top)
        trunks.quadraticBezierTo(cx - w * 0.02f, (top + knee) / 2f, cx, knee)
        for (reach in floatArrayOf(-0.5f, -0.25f, 0.25f, 0.5f)) {
            trunks.moveTo(cx, knee)
            trunks.quadraticBezierTo(cx + w * spread * reach * 0.9f, knee, cx + w * spread * reach, shore + h * 0.03f)
        }
        val s = w * spread
        crowns.addOval(Rect(cx - s * 0.55f, top - s * 0.22f, cx + s * 0.15f, top + s * 0.18f))
        crowns.addOval(Rect(cx - s * 0.20f, top - s * 0.36f, cx + s * 0.40f, top + s * 0.08f))
        crowns.addOval(Rect(cx - s * 0.05f, top - s * 0.16f, cx + s * 0.58f, top + s * 0.20f))
    }
    val ripples = Path()
    for (i in 0..7) {
        val y = shore + h * (0.035f + i * 0.027f)
        val start = w * (0.08f + (i * 37 % 50) / 100f)
        ripples.moveTo(start, y)
        ripples.quadraticBezierTo(start + w * 0.18f, y - h * 0.008f, start + w * 0.36f, y)
    }
    val fireflies = List(14) { Offset(w * ((it * 61 + 13) % 97) / 100f, h * (0.34f + ((it * 29) % 40) / 100f)) }
    val trunkStroke = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
    val thin = Stroke(width = 1.5.dp.toPx(), cap = StrokeCap.Round)
    val leaf = tokens.accent.copy(alpha = 0.14f)
    val wood = tokens.accent.copy(alpha = 0.26f)
    drawRect(water)
    drawRect(halo)
    drawCircle(tokens.accent.copy(alpha = 0.30f), w * 0.085f, moon)
    drawPath(far, colors.rootSilhouette.copy(alpha = 0.55f))
    drawPath(crowns, leaf)
    drawPath(trunks, wood, style = trunkStroke)
    drawRect(colors.rootSilhouette.copy(alpha = 0.6f), Offset(0f, shore), size.copy(height = h - shore))
    drawPath(ripples, wood, style = thin)
    fireflies.forEach { drawCircle(tokens.accent.copy(alpha = 0.45f), 1.8.dp.toPx(), it) }
}

/** Old Money: deret lengkung klasik berbingkai ganda dan wajik emas. */
private fun DrawScope.arcadeScene(tokens: ReliefTokens) {
    val w = size.width
    val h = size.height
    val halo = glow(tokens.bevel.copy(alpha = 0.12f), 0.5f, 0.62f, 0.9f)
    val arches = Path()
    val span = w / 3f
    val spring = h * 0.68f
    for (i in 0..2) {
        for (inset in floatArrayOf(span * 0.08f, span * 0.16f)) {
            val left = i * span + inset
            val right = (i + 1) * span - inset
            arches.moveTo(left, h)
            arches.lineTo(left, spring)
            arches.arcTo(Rect(left, spring - (right - left) / 2f, right, spring + (right - left) / 2f), 180f, 180f, false)
            arches.lineTo(right, h)
        }
    }
    val gems = Path()
    val r = 5.dp.toPx()
    val step = w / 6f
    for (row in 0..4) {
        for (col in 0..6) {
            val x = col * step + if (row % 2 == 0) 0f else step / 2f
            val y = h * 0.30f + row * step * 0.8f
            gems.moveTo(x, y - r)
            gems.lineTo(x + r, y)
            gems.lineTo(x, y + r)
            gems.lineTo(x - r, y)
            gems.close()
        }
    }
    val stroke = Stroke(1.dp.toPx())
    drawRect(halo)
    drawPath(gems, tokens.bevel.copy(alpha = 0.14f))
    drawPath(arches, tokens.bevel.copy(alpha = 0.28f), style = stroke)
}

/** Amber Reserve: bidang potong bersudut dan garis miring berjenjang. */
private fun DrawScope.facetScene(tokens: ReliefTokens) {
    val w = size.width
    val h = size.height
    val halo = glow(tokens.accent.copy(alpha = 0.14f), 0.85f, 0.55f, 0.8f)
    fun facet(a: Float, b: Float, c: Float) = Path().apply {
        moveTo(0f, h * a)
        lineTo(w * 0.62f, h * b)
        lineTo(w, h * c)
        lineTo(w, h)
        lineTo(0f, h)
        close()
    }
    val back = facet(0.66f, 0.52f, 0.62f)
    val middle = facet(0.74f, 0.72f, 0.64f)
    val front = facet(0.90f, 0.80f, 0.86f)
    val lines = Path()
    for (i in 0..5) {
        val y = h * (0.30f + i * 0.035f)
        lines.moveTo(w * (0.55f + i * 0.04f), y)
        lines.lineTo(w, y - h * 0.09f)
    }
    val stroke = Stroke(1.5.dp.toPx())
    drawRect(halo)
    drawPath(lines, tokens.bevel.copy(alpha = 0.22f), style = stroke)
    drawPath(back, tokens.raised.copy(alpha = 0.45f))
    drawPath(back, tokens.bevel.copy(alpha = 0.30f), style = stroke)
    drawPath(middle, tokens.rim.copy(alpha = 0.22f))
    drawPath(front, tokens.accent.copy(alpha = 0.10f))
    drawPath(front, tokens.accent.copy(alpha = 0.35f), style = stroke)
}

/** Indigo Noir: orbit konsentris tipis dengan beberapa benda kecil. */
private fun DrawScope.orbitScene(tokens: ReliefTokens) {
    val w = size.width
    val h = size.height
    val center = Offset(w * 0.82f, h * 0.74f)
    val halo = glow(tokens.accent.copy(alpha = 0.16f), 0.82f, 0.74f, 0.75f)
    val rings = List(6) { w * (0.16f + it * 0.17f) }
    // Sudut tetap, ditulis sebagai arah satuan agar tanpa trigonometri.
    val bodies = listOf(-0.8f to -0.6f, -0.96f to 0.28f, -0.28f to -0.96f, -0.6f to -0.8f)
        .mapIndexed { i, (x, y) -> center + Offset(x, y) * rings[i + 1] }
    val stroke = Stroke(1.dp.toPx())
    drawRect(halo)
    rings.forEach { drawCircle(tokens.bevel.copy(alpha = 0.30f), it, center, style = stroke) }
    drawCircle(tokens.accent.copy(alpha = 0.28f), w * 0.09f, center)
    bodies.forEach { drawCircle(tokens.accent.copy(alpha = 0.45f), 4.dp.toPx(), it) }
}

/** Sage Wash: tiga lapis bukit dengan matahari terakota. */
private fun DrawScope.hillScene(tokens: ReliefTokens) {
    val w = size.width
    val h = size.height
    val sun = Offset(w * 0.74f, h * 0.48f)
    val halo = glow(tokens.rim.copy(alpha = 0.30f), 0.74f, 0.48f, 0.55f)
    val back = ridge(0.62f, 0.50f, 0.70f, 0.56f)
    val middle = ridge(0.68f, 0.78f, 0.62f, 0.74f)
    val front = ridge(0.86f, 0.76f, 0.92f, 0.82f)
    drawRect(halo)
    drawCircle(tokens.rim.copy(alpha = 0.55f), w * 0.11f, sun)
    drawPath(back, tokens.accent.copy(alpha = 0.10f))
    drawPath(middle, tokens.accent.copy(alpha = 0.14f))
    drawPath(front, tokens.rim.copy(alpha = 0.24f))
}

/** Signature: langit malam berbintang, bulan, dan pegunungan berlapis. */
private fun DrawScope.nightScene(tokens: ReliefTokens) {
    val w = size.width
    val h = size.height
    val halo = glow(tokens.bevel.copy(alpha = 0.18f), 0.22f, 0.46f, 0.7f)
    val moon = Offset(w * 0.22f, h * 0.46f)
    val back = ridge(0.74f, 0.58f, 0.72f, 0.62f)
    val front = ridge(0.82f, 0.88f, 0.72f, 0.80f)
    val stars = List(36) { Offset(w * ((it * 53 + 7) % 101) / 101f, h * (0.12f + ((it * 31) % 53) / 100f)) }
    val stroke = Stroke(1.dp.toPx())
    drawRect(halo)
    stars.forEachIndexed { i, star ->
        drawCircle(tokens.bevel.copy(alpha = 0.45f), (1 + i % 3 / 2f).dp.toPx(), star)
    }
    drawCircle(tokens.bevel.copy(alpha = 0.28f), w * 0.08f, moon)
    drawPath(back, tokens.raised.copy(alpha = 0.55f))
    drawPath(back, tokens.bevel.copy(alpha = 0.30f), style = stroke)
    drawPath(front, tokens.rim.copy(alpha = 0.32f))
}

/** Synthwave Noir: matahari terbelah di atas kisi perspektif yang dipahat. */
private fun DrawScope.horizonScene(tokens: ReliefTokens) {
    val w = size.width
    val h = size.height
    val horizon = h * 0.68f
    val radius = minOf(w * 0.24f, h * 0.36f)
    val sun = Offset(w * 0.5f, horizon - radius * 0.75f)
    drawRect(glow(tokens.accent.copy(alpha = 0.18f), 0.5f, 0.68f, 0.8f))
    // Cakram utuh di atas, lalu irisan yang makin tipis ke bawah.
    var top = sun.y - radius
    var band = radius * 1.05f
    val gap = 4.dp.toPx()
    while (top < horizon && band > 1f) {
        val bottom = minOf(top + band, horizon)
        clipRect(top = top, bottom = bottom) { drawCircle(tokens.accent.copy(alpha = 0.38f), radius, sun) }
        top = bottom + gap
        band = if (band > radius * 0.5f) radius * 0.2f else band * 0.82f
    }
    val grid = Path()
    for (k in -8..8) {
        grid.moveTo(w * 0.5f + w * 0.03f * k, horizon)
        grid.lineTo(w * 0.5f + w * 0.22f * k, h)
    }
    for (k in 0..9) {
        val y = horizon + (h - horizon) * (k * k) / 81f
        grid.moveTo(0f, y)
        grid.lineTo(w, y)
    }
    val line = Stroke(1.dp.toPx())
    drawPath(grid, tokens.cavity.copy(alpha = 0.9f), style = line)
    translate(top = 1.dp.toPx()) { drawPath(grid, tokens.bevel.copy(alpha = 0.55f), style = line) }
}
