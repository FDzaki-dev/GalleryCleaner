package com.example.gallerycleaner.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.dp

/** Kolom terbanyak yang masih memberi setiap anak selebar [natural] (kata terpanjangnya). Minimal satu. */
internal fun adaptiveColumns(natural: List<Int>, width: Int, gap: Int, maxColumns: Int): Int {
    val widest = natural.maxOrNull() ?: return 1
    var columns = minOf(natural.size, maxColumns)
    while (columns > 1 && (width - gap * (columns - 1)) / columns < widest) columns--
    return columns.coerceAtLeast(1)
}

/**
 * Deret tombol atau ubin sama lebar yang turun baris hanya bila ada kata yang akan terbelah;
 * label berisi beberapa kata boleh dua baris, supaya menu tidak memanjang ke bawah.
 * Baris terakhir yang tidak penuh dilebarkan; tinggi dalam satu baris disamakan.
 * Anak tidak boleh memakai SubcomposeLayout karena lebarnya diukur lewat intrinsik.
 */
@Composable
fun AdaptiveRow(
    modifier: Modifier = Modifier,
    gap: Dp = 12.dp,
    maxColumns: Int = Int.MAX_VALUE,
    content: @Composable () -> Unit
) {
    Layout(content = content, modifier = modifier) { measurables, constraints ->
        val gapPx = gap.roundToPx()
        val natural = measurables.map { it.minIntrinsicWidth(Constraints.Infinity) }
        val width = if (constraints.hasBoundedWidth) {
            constraints.maxWidth
        } else {
            natural.sum() + gapPx * (natural.size - 1).coerceAtLeast(0)
        }
        val columns = adaptiveColumns(natural, width, gapPx, maxColumns)
        val rows = measurables.chunked(columns).map { row ->
            val cell = ((width - gapPx * (row.size - 1)) / row.size).coerceAtLeast(0)
            val height = row.maxOf { it.minIntrinsicHeight(cell) }
            row.map { it.measure(Constraints.fixed(cell, height)) }
        }
        val total = rows.sumOf { it.first().height } + gapPx * (rows.size - 1).coerceAtLeast(0)
        layout(width, constraints.constrainHeight(total)) {
            var y = 0
            rows.forEach { row ->
                var x = 0
                row.forEach {
                    it.placeRelative(x, y)
                    x += it.width + gapPx
                }
                y += row.first().height + gapPx
            }
        }
    }
}
