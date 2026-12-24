package com.example.gallerycleaner.ui.components

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.example.gallerycleaner.ui.theme.LocalMangroveColors
import com.example.gallerycleaner.ui.theme.LocalMaterialStyle
import com.example.gallerycleaner.ui.theme.MaterialStyle

/** Wadah utama Synthwave: ceruk berisi matahari terbelah di atas kisi cakrawala. Tema lain: kosong. */
@Composable
fun HorizonWell(modifier: Modifier = Modifier) {
    if (LocalMaterialStyle.current != MaterialStyle.SYNTHWAVE) return
    val tokens = rememberReliefTokens()
    Spacer(
        modifier
            .fillMaxWidth()
            .height(128.dp)
            .reliefRecessed(tokens.card, tokens, inset = 4)
            .padding(5.dp)
            .clip(tokens.card)
            .themeScenery(MaterialStyle.SYNTHWAVE, tokens, LocalMangroveColors.current)
    )
}
