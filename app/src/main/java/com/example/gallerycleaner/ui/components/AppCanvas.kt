package com.example.gallerycleaner.ui.components

import androidx.compose.foundation.background
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.example.gallerycleaner.ui.theme.LocalMangroveColors
import com.example.gallerycleaner.ui.theme.LocalMaterialStyle

/** Kanvas halaman: warna dasar tema plus pemandangan statis yang memenuhi ruang kosong. */
@Composable
fun AppCanvas(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val tokens = rememberReliefTokens()
    val style = LocalMaterialStyle.current
    val mangrove = LocalMangroveColors.current
    Surface(
        modifier = modifier.background(tokens.canvas).themeScenery(style, tokens, mangrove),
        color = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onBackground,
        content = content
    )
}
