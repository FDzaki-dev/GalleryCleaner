package com.example.gallerycleaner.ui.components

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderColors
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.gallerycleaner.ui.theme.LocalMaterialStyle

/** Di atas foto/video (latar hitam) selalu pakai tangga gelap agar ikon putih terbaca. */
@Composable
private fun controlTokens(onMedia: Boolean): ReliefTokens {
    val themed = rememberReliefTokens()
    val style = LocalMaterialStyle.current
    val accent = MaterialTheme.colorScheme.primary
    val dark = remember(style, accent) { reliefTokensFor(style, accent, true) }
    return if (onMedia) dark else themed
}

/** Tombol ikon bundar: timbul, ditekan cekung. */
@Composable
fun ReliefIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onMedia: Boolean = false,
    content: @Composable () -> Unit
) {
    val tokens = controlTokens(onMedia)
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val relief = if (pressed) {
        Modifier.reliefRecessed(CircleShape, tokens, inset = 3)
    } else {
        Modifier.reliefRaised(CircleShape, tokens, depth = 2)
    }
    IconButton(
        onClick = onClick,
        modifier = modifier.padding(2.dp).then(relief),
        enabled = enabled,
        interactionSource = source,
        content = content
    )
}

/** Slider dengan jalur cekung di belakang rel bawaan. */
@Composable
fun ReliefSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    modifier: Modifier = Modifier,
    onValueChangeFinished: (() -> Unit)? = null,
    colors: SliderColors = SliderDefaults.colors(),
    onMedia: Boolean = false
) {
    val tokens = controlTokens(onMedia)
    Box(modifier, contentAlignment = Alignment.Center) {
        Box(Modifier.matchParentSize().padding(vertical = 12.dp).reliefRecessed(CircleShape, tokens, inset = 3))
        Slider(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier.padding(horizontal = 6.dp),
            valueRange = valueRange,
            onValueChangeFinished = onValueChangeFinished,
            colors = colors
        )
    }
}

/** Indikator garis tak tentu di dalam jalur cekung. */
@Composable
fun ReliefLinearProgress(modifier: Modifier = Modifier) {
    val tokens = rememberReliefTokens()
    LinearProgressIndicator(
        modifier = modifier.reliefRecessed(CircleShape, tokens, inset = 2).padding(3.dp),
        trackColor = Color.Transparent
    )
}

/** Indikator putar di atas lempeng bundar timbul. */
@Composable
fun ReliefSpinner(
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
    size: Dp = 48.dp,
    onMedia: Boolean = false
) {
    val tokens = controlTokens(onMedia)
    Box(modifier.size(size).reliefRaised(CircleShape, tokens, depth = 2), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(
            modifier = Modifier.size(size * 0.65f),
            color = color,
            strokeWidth = if (size < 32.dp) 2.dp else 4.dp
        )
    }
}

/** Kolom teks satu baris di dalam cekungan. */
@Composable
fun ReliefTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: (@Composable () -> Unit)? = null
) {
    val tokens = rememberReliefTokens()
    TextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.reliefRecessed(tokens.chip, tokens, inset = 3),
        singleLine = true,
        placeholder = placeholder,
        colors = TextFieldDefaults.colors(
            focusedContainerColor = Color.Transparent,
            unfocusedContainerColor = Color.Transparent,
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent
        )
    )
}

/** Tombol radio: cekungan bundar dengan titik timbul beraksen. */
@Composable
fun ReliefRadio(selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val tokens = rememberReliefTokens()
    Box(
        modifier.size(48.dp).selectable(selected = selected, role = Role.RadioButton, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Box(Modifier.size(24.dp).reliefRecessed(CircleShape, tokens, inset = 2))
        if (selected) Box(Modifier.size(14.dp).reliefRaised(CircleShape, tokens, depth = 1, accent = true))
    }
}
