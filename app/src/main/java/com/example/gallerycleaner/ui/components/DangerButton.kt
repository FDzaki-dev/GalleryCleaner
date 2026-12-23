package com.example.gallerycleaner.ui.components

import androidx.compose.ui.unit.dp
import androidx.compose.ui.Alignment
import androidx.compose.runtime.remember
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.clickable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign

/** Tombol aksi hapus: relief pekat berwarna `secondary` agar tak tertukar dengan tombol aman. */
@Composable
fun DangerButton(
    text: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val tokens = rememberReliefTokens().withAccent(MaterialTheme.colorScheme.secondary)
    val source = remember { MutableInteractionSource() }
    val press = rememberPressAction(source, onClick)
    val relief = if (press.pressed) {
        Modifier.reliefRecessed(tokens.button, tokens, inset = 3, accent = true)
    } else {
        Modifier.reliefRaised(tokens.button, tokens, depth = 3, accent = true)
    }
    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .then(relief)
            .clickable(source, indication = null, onClick = press.onClick)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text, color = Color(0xFF1A0E0C), textAlign = TextAlign.Center)
    }
}
