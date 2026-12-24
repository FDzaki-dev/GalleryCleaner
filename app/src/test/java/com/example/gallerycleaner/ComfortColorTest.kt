package com.example.gallerycleaner

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.example.gallerycleaner.ui.theme.readableOn
import com.example.gallerycleaner.ui.theme.softened
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ComfortColorTest {

    @Test
    fun `putih mode Terang diredam tanpa menjadi gelap`() {
        val luminance = Color.White.softened().luminance()
        assertTrue("luminance=$luminance", luminance in 0.65f..0.85f)
    }

    @Test
    fun `aksen redup dinaikkan, aksen terbaca dibiarkan`() {
        val surface = Color(0xFF181C2A)
        val ink = Color(0xFFD5D9E8)
        val magenta = Color(0xFF9E2A6B)
        val result = readableOn(magenta, surface, ink)
        assertTrue((result.luminance() + 0.05f) / (surface.luminance() + 0.05f) >= 4.5f)
        assertEquals(Color.White, readableOn(Color.White, surface, ink))
    }
}
