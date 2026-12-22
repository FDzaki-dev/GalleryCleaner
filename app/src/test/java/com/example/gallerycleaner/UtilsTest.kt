package com.example.gallerycleaner

import org.junit.Assert.assertEquals
import org.junit.Test

class UtilsTest {

    @Test
    fun ukuranNolAtauNegatifDitampilkanNolByte() {
        assertEquals("0 B", formatBytes(0L))
        assertEquals("0 B", formatBytes(-1L))
    }

    @Test
    fun ukuranDiBawahSatuKilobyteTetapByte() {
        assertEquals("1023 B", formatBytes(1023L))
    }

    @Test
    fun keyGrupSintetisDiterjemahkan() {
        assertEquals("Berkas terbesar", displayGroupName("Largest files"))
        assertEquals("Foto mirip (2)", displayGroupName("Similar photos (2)"))
    }

    @Test
    fun namaAlbumBiasaTidakDiubah() {
        assertEquals("Camera", displayGroupName("Camera"))
    }
}
