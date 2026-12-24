package com.example.gallerycleaner.ui.components

import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.shape.RoundedCornerShape
import com.example.gallerycleaner.ui.theme.LocalMaterialStyle
import com.example.gallerycleaner.ui.theme.MaterialStyle
import com.example.gallerycleaner.ui.theme.MangroveEdge
import com.example.gallerycleaner.ui.theme.softened
import com.example.gallerycleaner.ui.theme.NeumorphShape
import com.example.gallerycleaner.ui.theme.PaintedShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp

/** Token mesin relief 3D untuk tema aktif: warna kedalaman, siluet, dan tebal. */
@Immutable
data class ReliefTokens(
    val cavity: Color,
    val recessed: Color,
    val canvas: Color,
    val raised: Color,
    val bevel: Color,
    val rim: Color,
    val wall: Color,
    val accent: Color,
    val accentWall: Color,
    val accentRim: Color,
    val card: Shape,
    val button: Shape,
    val chip: Shape,
    val depth: Int,
    val bevelWidth: Float,
    val frame: Color = Color.Unspecified,
    val edge: Brush? = null,
    val motif: MaterialStyle = MaterialStyle.GLASS
)

private class Ladder(
    val cavity: Color,
    val recessed: Color,
    val canvas: Color,
    val raised: Color,
    val bevel: Color,
    val rim: Color,
    val wall: Color
)

private class ReliefProfile(
    val dark: Ladder,
    val light: Ladder,
    val card: Shape,
    val button: Shape,
    val chip: Shape,
    val depth: Int,
    val bevelWidth: Float,
    val frame: Color = Color.Unspecified,
    val edge: Brush? = null
)

private val Glass = ReliefProfile(
    dark = Ladder(Color(0xFF02040B), Color(0xFF080E1F), Color(0xFF101A36), Color(0xFF1B2A52), Color(0xFF5C7FE0), Color(0xFF30457F), Color(0xFF050914)),
    light = Ladder(Color(0xFFA9B6D8), Color(0xFFD3DCF2), Color(0xFFE5EBFB), Color(0xFFF8FAFF), Color(0xFFFFFFFF), Color(0xFFAEBDE6), Color(0xFF8D9CC4)),
    card = RoundedCornerShape(22.dp),
    button = RoundedCornerShape(18.dp),
    chip = RoundedCornerShape(12.dp),
    depth = 5,
    bevelWidth = 1.5f
)

private val Amber = ReliefProfile(
    dark = Ladder(Color(0xFF070306), Color(0xFF190A14), Color(0xFF101C27), Color(0xFF3B1C31), Color(0xFF39E0EF), Color(0xFF7A3A63), Color(0xFF12070E)),
    light = Ladder(Color(0xFFB9AAB4), Color(0xFFE4D3DD), Color(0xFFF1F5F9), Color(0xFFFBEAF3), Color(0xFFFFFFFF), Color(0xFFC98BAE), Color(0xFF9F7A90)),
    card = NeumorphShape.Card,
    button = NeumorphShape.Button,
    chip = NeumorphShape.Chip,
    depth = 6,
    bevelWidth = 2.5f
)

private val Indigo = ReliefProfile(
    dark = Ladder(Color(0xFF06060A), Color(0xFF0E0E16), Color(0xFF181824), Color(0xFF26263A), Color(0xFF55556F), Color(0xFF3A3A52), Color(0xFF0B0B12)),
    light = Ladder(Color(0xFFBAB7CF), Color(0xFFDEDCEB), Color(0xFFECEAF5), Color(0xFFFFFFFF), Color(0xFFFFFFFF), Color(0xFFCFCCE2), Color(0xFFB4B1CB)),
    card = RoundedCornerShape(10.dp),
    button = RoundedCornerShape(10.dp),
    chip = RoundedCornerShape(6.dp),
    depth = 2,
    bevelWidth = 1f
)

private val Sage = ReliefProfile(
    dark = Ladder(Color(0xFF060805), Color(0xFF0E130C), Color(0xFF1A2116), Color(0xFF2A3522), Color(0xFFA9B98A), Color(0xFF6B4A35), Color(0xFF3A2317)),
    light = Ladder(Color(0xFFB7B7A0), Color(0xFFDCDCC8), Color(0xFFEBEADB), Color(0xFFF8F6EA), Color(0xFFFFFFFF), Color(0xFFC9A58C), Color(0xFFA8765C)),
    card = PaintedShape.Card,
    button = PaintedShape.Button,
    chip = PaintedShape.Chip,
    depth = 4,
    bevelWidth = 2f
)

private val Heritage = ReliefProfile(
    dark = Ladder(Color(0xFF080304), Color(0xFF1A0D11), Color(0xFF120B0D), Color(0xFF25161A), Color(0xFFC5A059), Color(0xFF5A4326), Color(0xFF210509)),
    light = Ladder(Color(0xFFC9BCA8), Color(0xFFF2ECE1), Color(0xFFFAF7F2), Color(0xFFFFFFFF), Color(0xFFD6B672), Color(0xFFC5A059), Color(0xFFD8CBB5)),
    card = RoundedCornerShape(12.dp),
    button = RoundedCornerShape(4.dp),
    chip = RoundedCornerShape(4.dp),
    depth = 6,
    bevelWidth = 2f,
    frame = Color(0xFFC5A059)
)

private val Mangrove = ReliefProfile(
    dark = Ladder(
        Color(0xFF040B10), Color(0xFF06111A), Color(0xFF06111A), Color(0xE00B1C26),
        Color(0xFF1F5A60), Color(0xFF193847), Color(0xFF040B10)
    ),
    light = Ladder(
        Color(0xFFA9C4C0), Color(0xFFD6E7E4), Color(0xFFE9F3F1), Color(0xFFF8FCFB),
        Color(0xFFFFFFFF), Color(0xFFA8CBC4), Color(0xFF8FB3AC)
    ),
    card = RoundedCornerShape(16.dp),
    button = RoundedCornerShape(12.dp),
    chip = RoundedCornerShape(8.dp),
    depth = 0,
    bevelWidth = 0.5f,
    edge = MangroveEdge
)

private val Synthwave = ReliefProfile(
    dark = Ladder(
        Color(0xFF05060A), Color(0xFF08090E), Color(0xFF0F1119), Color(0xFF181C2A),
        Color(0xFF353D59), Color(0xFF353D59), Color(0xFF131622)
    ),
    light = Ladder(
        Color(0xFFB9BCCF), Color(0xFFDDDFEC), Color(0xFFECEDF5), Color(0xFFFBFBFF),
        Color(0xFFFFFFFF), Color(0xFFB7BBD3), Color(0xFF9CA0BC)
    ),
    card = RoundedCornerShape(2.dp),
    button = RoundedCornerShape(2.dp),
    chip = RoundedCornerShape(2.dp),
    depth = 3,
    bevelWidth = 1f
)

private const val WALL_SHADE = 0.35f
private const val RIM_TINT = 0.45f

private fun ReliefProfile.tokens(accent: Color, isDark: Boolean): ReliefTokens {
    val l = if (isDark) dark else light
    // Tangga Terang diredam di satu tempat untuk semua tema.
    fun tone(color: Color) = if (isDark) color else color.softened()
    return ReliefTokens(
        tone(l.cavity), tone(l.recessed), tone(l.canvas), tone(l.raised), tone(l.bevel), tone(l.rim), l.wall,
        accent = accent,
        accentWall = lerp(accent, Color.Black, WALL_SHADE),
        accentRim = lerp(accent, Color.White, RIM_TINT),
        card = card, button = button, chip = chip, depth = depth, bevelWidth = bevelWidth,
        frame = frame,
        edge = edge
    )
}

fun reliefTokensFor(style: MaterialStyle, accent: Color, dark: Boolean): ReliefTokens {
    val profile = when (style) {
        MaterialStyle.NEUMORPH -> Amber
        MaterialStyle.CUPERTINO -> Indigo
        MaterialStyle.PAINTED -> Sage
        MaterialStyle.HERITAGE -> Heritage
        MaterialStyle.MANGROVE -> Mangrove
        MaterialStyle.SYNTHWAVE -> Synthwave
        MaterialStyle.GLASS, MaterialStyle.SKEUO_LITE -> Glass
    }
    return profile.tokens(accent, dark).copy(motif = style)
}

fun ReliefTokens.withAccent(color: Color): ReliefTokens = copy(
    accent = color,
    accentWall = lerp(color, Color.Black, WALL_SHADE),
    accentRim = lerp(color, Color.White, RIM_TINT)
)

@Composable
fun rememberReliefTokens(): ReliefTokens {
    val scheme = MaterialTheme.colorScheme
    val style = LocalMaterialStyle.current
    val dark = scheme.background.luminance() < 0.5f
    return remember(style, scheme.primary, dark) { reliefTokensFor(style, scheme.primary, dark) }
}

@Immutable
data class PressAction(val pressed: Boolean, val onClick: () -> Unit)

private const val PRESS_HOLD_MS = 70L

/** Tahan tampilan tertekan sebentar sebelum aksi, agar ketukan cepat tetap terlihat. */
@Composable
fun rememberPressAction(source: InteractionSource, onClick: () -> Unit): PressAction {
    val touching by source.collectIsPressedAsState()
    var held by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val latest by rememberUpdatedState(onClick)
    val click: () -> Unit = remember(scope) {
        {
            if (!held) {
                held = true
                scope.launch {
                    delay(PRESS_HOLD_MS)
                    latest()
                    held = false
                }
            }
        }
    }
    return PressAction(touching || held, click)
}

/**
 * Batas terang/gelap tepat di diagonal kiri-bawah ke kanan-atas, sehingga sisi
 * atas dan kiri utuh satu warna pada bentuk selebar apa pun.
 */
private fun splitLight(topLeft: Color, bottomRight: Color, size: Size): Brush {
    val center = Offset(size.width / 2f, size.height / 2f)
    val normal = Offset(size.height / 2f, size.width / 2f)
    return Brush.linearGradient(
        0.5f to topLeft, 0.5f to bottomRight,
        start = center - normal, end = center + normal
    )
}

private fun CornerRadius.shrunk(by: Float) =
    CornerRadius((x - by).coerceAtLeast(0f), (y - by).coerceAtLeast(0f))

private fun RoundRect.shrunk(by: Float) = RoundRect(
    left + by, top + by, right - by, bottom - by,
    topLeftCornerRadius.shrunk(by), topRightCornerRadius.shrunk(by),
    bottomRightCornerRadius.shrunk(by), bottomLeftCornerRadius.shrunk(by)
)

/**
 * Separuh dalam garis setebal [width] di tepi bentuk. Persegi dan persegi bundar
 * digambar langsung pada garis yang digeser ke dalam, tanpa clipPath yang mahal
 * saat digulir. Bentuk bebas tetap dipotong dengan clipPath.
 */
private fun edgePainter(outline: Outline, edge: Brush, width: Float): DrawScope.() -> Unit {
    if (outline is Outline.Generic) {
        val full = Stroke(width)
        return { clipPath(outline.path) { drawOutline(outline, edge, style = full) } }
    }
    val inner = if (outline is Outline.Rounded) {
        Outline.Rounded(outline.roundRect.shrunk(width / 4f))
    } else {
        Outline.Rectangle(outline.bounds.deflate(width / 4f))
    }
    val half = Stroke(width / 2f)
    return { drawOutline(inner, edge, style = half) }
}

/** +Z: ekstrusi padat, bevel atas-kiri, tanpa blur. */
fun Modifier.reliefRaised(
    shape: Shape,
    tokens: ReliefTokens,
    depth: Int = 5,
    accent: Boolean = false
): Modifier = drawWithCache {
    val outline = shape.createOutline(size, layoutDirection, this)
    val fill = if (accent) tokens.accent else tokens.raised
    val wall = if (accent) tokens.accentWall else tokens.wall
    val light = if (accent) tokens.accentRim else tokens.bevel
    val dark = if (accent) tokens.accentWall else tokens.cavity
    val paintEdge = edgePainter(outline, splitLight(light, dark, size), (tokens.bevelWidth * 2).dp.toPx())
    val step = 1.dp.toPx()
    // Ornamen hanya untuk permukaan seukuran kartu; tombol dan chip tetap polos.
    val framed = !accent && tokens.frame != Color.Unspecified &&
        size.width >= 200.dp.toPx() && size.height >= 64.dp.toPx()
    val inset = 6.dp.toPx()
    val frameSize = Size((size.width - inset * 2).coerceAtLeast(0f), (size.height - inset * 2).coerceAtLeast(0f))
    val frameRadius = CornerRadius(7.dp.toPx())
    val frameStroke = Stroke(1.dp.toPx())
    val half = 4.dp.toPx()
    val diamonds = Path().apply {
        if (framed) {
            for (y in floatArrayOf(inset, size.height - inset)) {
                val x = size.width / 2f
                moveTo(x, y - half)
                lineTo(x + half, y)
                lineTo(x, y + half)
                lineTo(x - half, y)
                close()
            }
        }
    }
    val velvet = Brush.verticalGradient(
        listOf(
            lerp(tokens.raised, Color(0xFF6B1422), if (tokens.raised.luminance() < 0.5f) 0.55f else 0.09f),
            tokens.raised
        ),
        endY = size.height
    )
    val carving = carvingFor(tokens, accent)
    onDrawBehind {
        for (i in depth downTo 1) {
            translate(i * step, i * step) { drawOutline(outline, if (i == depth) tokens.rim else wall) }
        }
        if (framed) drawOutline(outline, velvet) else drawOutline(outline, fill)
        paintEdge()
        carving?.invoke(this)
        val edge = tokens.edge
        if (!accent && edge != null) drawOutline(outline, edge, style = frameStroke)
        if (framed) {
            drawOutline(outline, tokens.frame, style = frameStroke)
            drawPath(diamonds, tokens.frame)
            drawRoundRect(tokens.frame.copy(alpha = 0.6f), Offset(inset, inset), frameSize, frameRadius, frameStroke)
        }
    }
}

/** -Z: inset shadow padat di atas-kiri, rim terang di bawah-kanan. */
fun Modifier.reliefRecessed(
    shape: Shape,
    tokens: ReliefTokens,
    inset: Int = 5,
    accent: Boolean = false
): Modifier = drawWithCache {
    val outline = shape.createOutline(size, layoutDirection, this)
    val clip = Path().apply { addOutline(outline) }
    val moved = Path().apply { addPath(clip, Offset(inset.dp.toPx(), inset.dp.toPx())) }
    val shadow = Path().apply { op(clip, moved, PathOperation.Difference) }
    val fill = if (accent) tokens.accent else tokens.recessed
    val dark = if (accent) tokens.accentWall else tokens.cavity
    val light = if (accent) tokens.accentRim else tokens.rim
    val paintEdge = edgePainter(outline, splitLight(dark, light, size), (tokens.bevelWidth * 2 + 0.5f).dp.toPx())
    val carving = carvingFor(tokens, accent)
    onDrawBehind {
        drawOutline(outline, fill)
        drawPath(shadow, dark)
        paintEdge()
        carving?.invoke(this)
    }
}

/** -Z: parit pemisah; beri tinggi 3.dp pada pemanggil. */
fun Modifier.reliefGroove(tokens: ReliefTokens): Modifier = drawWithCache {
    val lip = 1.dp.toPx()
    onDrawBehind {
        drawRect(tokens.cavity, size = size.copy(height = size.height - lip))
        drawRect(tokens.rim, topLeft = Offset(0f, size.height - lip), size = size.copy(height = lip))
    }
}

/** Teks timbul (+Z). */
fun ReliefTokens.extrudedShadow(): Shadow = Shadow(accentWall, Offset(3f, 3f), 0.1f)

/** Teks pahat (-Z): highlight di kanan-bawah. */
fun ReliefTokens.etchedShadow(): Shadow = Shadow(bevel, Offset(2f, 2f), 0.1f)
