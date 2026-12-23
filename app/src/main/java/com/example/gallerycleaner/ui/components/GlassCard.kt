package com.example.gallerycleaner.ui.components

import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Kartu bersama semua tema, digambar oleh mesin relief. Bentuk tetap milik tiap tema. */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    shape: Shape? = null,
    elevation: Dp = 12.dp,
    contentPadding: Dp = 16.dp,
    onClick: (() -> Unit)? = null,
    enabled: Boolean = true,
    content: @Composable BoxScope.() -> Unit
) {
    val tokens = rememberReliefTokens()
    val themedShape = shape ?: tokens.card
    val source = remember { MutableInteractionSource() }
    val press = rememberPressAction(source) { onClick?.invoke() }
    val pressed = press.pressed
    val depth = if (elevation >= 8.dp) tokens.depth else (tokens.depth - 2).coerceAtLeast(2)
    val relief = if (pressed) {
        Modifier.reliefRecessed(themedShape, tokens)
    } else {
        Modifier.reliefRaised(themedShape, tokens, depth)
    }
    val click = if (onClick != null) {
        Modifier.clickable(source, indication = null, enabled = enabled, onClick = press.onClick)
    } else {
        Modifier
    }
    val sink = Modifier.graphicsLayer {
        val scale = if (pressed) 0.97f else 1f
        scaleX = scale
        scaleY = scale
    }
    Box(modifier = modifier.then(sink).then(relief).then(click).padding(contentPadding)) {
        CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
            content()
        }
    }
}
