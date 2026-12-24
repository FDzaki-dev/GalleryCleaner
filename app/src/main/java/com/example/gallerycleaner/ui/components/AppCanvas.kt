package com.example.gallerycleaner.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.example.gallerycleaner.ui.theme.LocalMangroveColors
import com.example.gallerycleaner.ui.theme.LocalMaterialStyle
import com.example.gallerycleaner.ui.theme.MangroveColors
import com.example.gallerycleaner.ui.theme.MaterialStyle

/** Kanvas halaman: latar tema yang sudah dipanggang, lalu isinya. */
@Composable
fun AppCanvas(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Surface(
        modifier = modifier,
        color = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onBackground
    ) {
        Box(propagateMinConstraints = true) {
            Backdrop(
                style = LocalMaterialStyle.current,
                tokens = rememberReliefTokens(),
                mangrove = LocalMangroveColors.current,
                modifier = Modifier.matchParentSize()
            )
            content()
        }
    }
}

/**
 * Dekorasi terisolasi: semua parameternya stabil dan tidak membaca state dinamis,
 * sehingga Compose melewatinya saat isi halaman disusun ulang.
 */
@Composable
private fun Backdrop(style: MaterialStyle, tokens: ReliefTokens, mangrove: MangroveColors, modifier: Modifier) {
    Spacer(modifier.themeScenery(style, tokens, mangrove))
}
