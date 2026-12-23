package com.example.gallerycleaner.ui.components

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp

/** Token mesin relief 3D. Netral dari spesifikasi, diberi sedikit rona aksen tema aktif. */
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
    val accentRim: Color
)

private val DarkBase = ReliefTokens(
    Color(0xFF050608), Color(0xFF0C0E12), Color(0xFF14171F), Color(0xFF1D222D), Color(0xFF3C4454),
    Color(0xFF2C3340), Color(0xFF080A0E), Color(0xFF3B82F6), Color(0xFF1D4ED8), Color(0xFF93C5FD)
)

private val LightBase = ReliefTokens(
    Color(0xFFAEB3BD), Color(0xFFD6D9DF), Color(0xFFE6E8EC), Color(0xFFF6F7F9), Color(0xFFFFFFFF),
    Color(0xFFB9BEC8), Color(0xFF9CA1AC), Color(0xFF3B82F6), Color(0xFF1D4ED8), Color(0xFF93C5FD)
)

private const val TINT = 0.05f
private const val WALL_SHADE = 0.35f
private const val RIM_TINT = 0.45f

private fun ReliefTokens.tinted(tone: Color): ReliefTokens {
    fun mix(base: Color) = lerp(base, tone, TINT)
    return ReliefTokens(
        cavity = mix(cavity), recessed = mix(recessed), canvas = mix(canvas), raised = mix(raised),
        bevel = mix(bevel), rim = mix(rim), wall = mix(wall),
        accent = tone,
        accentWall = lerp(tone, Color.Black, WALL_SHADE),
        accentRim = lerp(tone, Color.White, RIM_TINT)
    )
}

@Composable
fun rememberReliefTokens(): ReliefTokens {
    val scheme = MaterialTheme.colorScheme
    val dark = scheme.background.luminance() < 0.5f
    return remember(scheme.primary, dark) { (if (dark) DarkBase else LightBase).tinted(scheme.primary) }
}

/** +Z: ekstrusi padat, bevel atas-kiri, tanpa blur. */
fun Modifier.reliefRaised(
    shape: Shape,
    tokens: ReliefTokens,
    depth: Int = 5,
    accent: Boolean = false
): Modifier = drawWithCache {
    val outline = shape.createOutline(size, layoutDirection, this)
    val clip = Path().apply { addOutline(outline) }
    val fill = if (accent) tokens.accent else tokens.raised
    val wall = if (accent) tokens.accentWall else tokens.wall
    val light = if (accent) tokens.accentRim else tokens.bevel
    val dark = if (accent) tokens.accentWall else tokens.cavity
    val edge = Brush.linearGradient(
        0.5f to light, 0.5f to dark,
        start = Offset.Zero, end = Offset(size.width, size.height)
    )
    val stroke = Stroke(3.dp.toPx())
    val step = 1.dp.toPx()
    onDrawBehind {
        for (i in depth downTo 1) {
            translate(i * step, i * step) { drawOutline(outline, if (i == depth) tokens.rim else wall) }
        }
        drawOutline(outline, fill)
        clipPath(clip) { drawOutline(outline, edge, style = stroke) }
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
    val edge = Brush.linearGradient(
        0.5f to dark, 0.5f to light,
        start = Offset.Zero, end = Offset(size.width, size.height)
    )
    val stroke = Stroke(3.5.dp.toPx())
    onDrawBehind {
        drawOutline(outline, fill)
        drawPath(shadow, dark)
        clipPath(clip) { drawOutline(outline, edge, style = stroke) }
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
