package com.example.gallerycleaner.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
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
import com.example.gallerycleaner.ui.theme.LocalMaterialStyle
import com.example.gallerycleaner.ui.theme.MaterialStyle
import com.example.gallerycleaner.ui.theme.NeumorphShape
import com.example.gallerycleaner.ui.theme.PaintedShape

/** Kartu bersama semua tema, digambar oleh mesin relief. Bentuk tetap milik tiap tema. */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(18.dp),
    elevation: Dp = 12.dp,
    contentPadding: Dp = 16.dp,
    onClick: (() -> Unit)? = null,
    enabled: Boolean = true,
    content: @Composable BoxScope.() -> Unit
) {
    val themedShape = when (LocalMaterialStyle.current) {
        MaterialStyle.NEUMORPH -> NeumorphShape.Card
        MaterialStyle.PAINTED -> PaintedShape.Card
        else -> shape
    }
    val tokens = rememberReliefTokens()
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val depth = if (elevation >= 8.dp) 5 else 3
    val relief = if (pressed) {
        Modifier.reliefRecessed(themedShape, tokens)
    } else {
        Modifier.reliefRaised(themedShape, tokens, depth)
    }
    val click = if (onClick != null) {
        Modifier.clickable(source, indication = null, enabled = enabled, onClick = onClick)
    } else {
        Modifier
    }
    Box(modifier = modifier.then(relief).then(click).padding(contentPadding)) {
        CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
            content()
        }
    }
}
