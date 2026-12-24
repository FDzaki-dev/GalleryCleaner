package com.example.gallerycleaner.ui.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Done
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.gallerycleaner.ui.theme.readableOn

private const val DISABLED_ALPHA = 0.4f

/** Sakelar relief: jalur cekung (beraksen saat aktif), kenop timbul. */
@Composable
fun ReliefSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val tokens = rememberReliefTokens()
    val source = remember { MutableInteractionSource() }
    val position = animateDpAsState(if (checked) 28.dp else 4.dp, label = "reliefSwitch")
    Box(
        modifier = modifier
            .alpha(if (enabled) 1f else DISABLED_ALPHA)
            .size(width = 56.dp, height = 48.dp)
            .toggleable(
                value = checked,
                interactionSource = source,
                indication = null,
                enabled = enabled,
                role = Role.Switch,
                onValueChange = onCheckedChange
            ),
        contentAlignment = Alignment.CenterStart
    ) {
        Box(Modifier.size(56.dp, 32.dp).reliefRecessed(CircleShape, tokens, inset = 3, accent = checked))
        Box(
            Modifier
                .offset { IntOffset(position.value.roundToPx(), 0) }
                .size(24.dp)
                .reliefRaised(CircleShape, tokens, depth = 2)
        )
    }
}

/** Tombol beraksen: diam timbul, ditekan cekung. */
@Composable
fun ReliefButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit
) {
    val tokens = rememberReliefTokens()
    val source = remember { MutableInteractionSource() }
    val press = rememberPressAction(source, onClick)
    val relief = if (press.pressed) {
        Modifier.reliefRecessed(tokens.button, tokens, inset = 3, accent = true)
    } else {
        Modifier.reliefRaised(tokens.button, tokens, depth = tokens.depth.coerceAtMost(4), accent = true)
    }
    Row(
        modifier = modifier
            .heightIn(min = 48.dp)
            .then(relief)
            .clickable(source, indication = null, role = Role.Button, onClick = press.onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onPrimary) {
            ProvideTextStyle(MaterialTheme.typography.labelLarge) { content() }
        }
    }
}

/** Chip pilihan: timbul bila bebas, cekung beraksen dan bercentang bila terpilih. */
@Composable
fun ReliefChip(
    selected: Boolean,
    onClick: () -> Unit,
    label: String,
    modifier: Modifier = Modifier
) {
    val tokens = rememberReliefTokens()
    val source = remember { MutableInteractionSource() }
    val relief = if (selected) {
        Modifier.reliefRecessed(tokens.chip, tokens, inset = 2, accent = true)
    } else {
        Modifier.reliefRaised(tokens.chip, tokens, depth = 2)
    }
    val color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
    Row(
        modifier = modifier
            .heightIn(min = 48.dp)
            .then(relief)
            .selectable(
                selected = selected,
                interactionSource = source,
                indication = null,
                role = Role.RadioButton,
                onClick = onClick
            )
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (selected) {
            Icon(Icons.Filled.Done, contentDescription = "Terpilih", tint = color, modifier = Modifier.size(18.dp))
        }
        Text(
            label,
            color = color,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
        )
    }
}

/** Tombol sekunder: timbul tipis, ditekan cekung. */
@Composable
fun ReliefTextButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    contentColor: Color = MaterialTheme.colorScheme.primary,
    content: @Composable RowScope.() -> Unit
) {
    val tokens = rememberReliefTokens()
    val source = remember { MutableInteractionSource() }
    val press = rememberPressAction(source, onClick)
    val relief = if (press.pressed) {
        Modifier.reliefRecessed(tokens.chip, tokens, inset = 2)
    } else {
        Modifier.reliefRaised(tokens.chip, tokens, depth = 2)
    }
    val ink = MaterialTheme.colorScheme.onSurface
    val readable = remember(contentColor, tokens.raised, ink) {
        readableOn(contentColor, tokens.raised.compositeOver(tokens.canvas), ink)
    }
    Row(
        modifier = modifier
            .alpha(if (enabled) 1f else DISABLED_ALPHA)
            .padding(4.dp)
            .heightIn(min = 48.dp)
            .then(relief)
            .clickable(source, indication = null, enabled = enabled, role = Role.Button, onClick = press.onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        CompositionLocalProvider(LocalContentColor provides readable) {
            ProvideTextStyle(MaterialTheme.typography.labelLarge) { content() }
        }
    }
}

/** Dialog dengan badan lempeng timbul mengikuti siluet tema. */
@Composable
fun ReliefDialog(
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    dismissButton: (@Composable () -> Unit)? = null,
    title: @Composable () -> Unit,
    text: @Composable () -> Unit
) {
    val tokens = rememberReliefTokens()
    AlertDialog(
        onDismissRequest = onDismissRequest,
        confirmButton = confirmButton,
        dismissButton = dismissButton,
        title = title,
        text = text,
        modifier = Modifier.padding(8.dp).reliefRaised(tokens.card, tokens, tokens.depth),
        shape = tokens.card,
        containerColor = Color.Transparent
    )
}
