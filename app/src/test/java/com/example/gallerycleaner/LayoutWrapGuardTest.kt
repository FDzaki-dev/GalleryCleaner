package com.example.gallerycleaner

import com.example.gallerycleaner.ui.components.adaptiveColumns
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class LayoutWrapGuardTest {

    @Test
    fun `tombol panjang turun baris, bukan diperas`() {
        assertEquals(3, adaptiveColumns(listOf(90, 100, 80), 360, 12, Int.MAX_VALUE))
        assertEquals(2, adaptiveColumns(listOf(120, 140, 100), 360, 12, Int.MAX_VALUE))
        assertEquals(1, adaptiveColumns(listOf(120, 220, 100), 360, 12, Int.MAX_VALUE))
        assertEquals(1, adaptiveColumns(listOf(500), 360, 12, Int.MAX_VALUE))
        assertEquals(2, adaptiveColumns(listOf(40, 40, 40, 40), 360, 12, 2))
    }

    /** Dua tombol teks atau lebih dalam `Row` biasa pasti terperas pada fon besar. */
    @Test
    fun `tidak ada Row berisi beberapa tombol teks`() {
        val root = File("src/main/java")
        assertTrue("Folder sumber tidak ditemukan", root.isDirectory)
        val opening = Regex("""^(\s*)Row\s*[({].*""")
        val button = Regex("""\b(ReliefButton|ReliefTextButton|GlassButton|DangerButton|SheetAction)\(""")
        val offenders = root.walk().filter { it.extension == "kt" }.flatMap { file ->
            val lines = file.readLines()
            lines.indices.mapNotNull { start ->
                val indent = opening.find(lines[start])?.groupValues?.get(1) ?: return@mapNotNull null
                val block = lines.drop(start + 1).takeWhile { !it.startsWith("$indent}") }
                if (block.sumOf { button.findAll(it).count() } > 1) "${file.name}:${start + 1}" else null
            }
        }.toList()
        assertEquals("Pakai AdaptiveRow atau FlowRow", emptyList<String>(), offenders)
    }
}
