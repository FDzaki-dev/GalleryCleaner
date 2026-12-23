package com.example.gallerycleaner.ui.components

import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.sp
import com.example.gallerycleaner.SettingsStore
import com.example.gallerycleaner.ui.theme.LocalMaterialStyle
import com.example.gallerycleaner.ui.theme.MaterialStyle
import com.example.gallerycleaner.ui.theme.NeumorphShape
import com.example.gallerycleaner.ui.theme.PaintedShape

/**
 * Tombol utama bersama semua tema, digambar mesin relief: diam timbul, ditekan cekung.
 * Skala tekan mengikuti setelan "Animate on buttons".
 */
@Composable
fun GlassButton(
    text: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val style = LocalMaterialStyle.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    // [Batch138] See doc comment above. Local SettingsStore, same pattern
    // as VideoPlayerSurface (SwipeScreenCard.kt) — 0 of this composable's
    // 6 call sites need a new parameter threaded through.
    val context = LocalContext.current
    val settingsStore = remember { SettingsStore(context) }
    val animateButtonsEnabled by settingsStore.animateButtonsEnabledFlow.collectAsStateWithLifecycle(initialValue = true)
    val pressScale by animateFloatAsState(
        targetValue = if (isPressed && animateButtonsEnabled) 0.96f else 1f,
        label = "glassButtonPressScale"
    )
    @Suppress("NAME_SHADOWING")
    val modifier = modifier.scale(pressScale)

    val shape = when (style) {
        MaterialStyle.NEUMORPH -> NeumorphShape.Button
        MaterialStyle.PAINTED -> PaintedShape.Button
        else -> RoundedCornerShape(14.dp)
    }
    val tokens = rememberReliefTokens()
    val relief = if (isPressed) {
        Modifier.reliefRecessed(shape, tokens, inset = 3, accent = true)
    } else {
        Modifier.reliefRaised(shape, tokens, depth = 4, accent = true)
    }
    Box(
        modifier = modifier
            .height(52.dp)
            .then(relief)
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = MaterialTheme.colorScheme.onPrimary,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.4.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 12.dp)
        )
    }
}
