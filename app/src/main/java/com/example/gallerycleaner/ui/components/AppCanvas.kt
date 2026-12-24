package com.example.gallerycleaner.ui.components

import androidx.compose.foundation.background
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.example.gallerycleaner.ui.theme.LocalMangroveColors
import com.example.gallerycleaner.ui.theme.LocalMaterialStyle
import com.example.gallerycleaner.ui.theme.MangroveColors
import com.example.gallerycleaner.ui.theme.MaterialStyle

/** Kanvas halaman: warna dasar tema, atau pemandangan statis untuk Mangrove. */
@Composable
fun AppCanvas(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val canvas = rememberReliefTokens().canvas
    val colors = LocalMangroveColors.current
    val backdrop = if (LocalMaterialStyle.current == MaterialStyle.MANGROVE) {
        Modifier.mangroveBackdrop(colors)
    } else {
        Modifier.background(canvas)
    }
    Surface(
        modifier = modifier.then(backdrop),
        color = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onBackground,
        content = content
    )
}

/** Semua kuas dan jalur dihitung sekali per ukuran layar. */
private fun Modifier.mangroveBackdrop(colors: MangroveColors): Modifier = drawWithCache {
    val w = size.width
    val h = size.height
    val water = Brush.verticalGradient(listOf(colors.waterTop, colors.waterBottom, colors.waterTop))
    val moon = Brush.radialGradient(
        listOf(colors.subtleGlow, Color.Transparent),
        center = Offset(w * 0.85f, h * 0.15f),
        radius = (w * 0.7f).coerceAtLeast(1f)
    )
    val roots = Path().apply {
        moveTo(0f, h * 0.78f)
        cubicTo(w * 0.12f, h * 0.82f, w * 0.18f, h * 0.92f, w * 0.22f, h)
        lineTo(0f, h)
        close()
        moveTo(0f, h * 0.86f)
        cubicTo(w * 0.20f, h * 0.88f, w * 0.30f, h * 0.95f, w * 0.36f, h)
        lineTo(0f, h)
        close()
    }
    val ripples = Path().apply {
        moveTo(w * 0.45f, h * 0.92f)
        quadraticBezierTo(w * 0.65f, h * 0.90f, w * 0.85f, h * 0.92f)
        moveTo(w * 0.55f, h * 0.95f)
        quadraticBezierTo(w * 0.75f, h * 0.93f, w * 0.95f, h * 0.95f)
    }
    val stroke = Stroke(width = 1.5.dp.toPx(), cap = StrokeCap.Round)
    onDrawBehind {
        drawRect(water)
        drawRect(moon)
        drawPath(roots, colors.rootSilhouette)
        drawPath(ripples, colors.ripple, style = stroke)
    }
}
