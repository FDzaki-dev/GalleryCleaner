package com.example.gallerycleaner

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.platform.LocalContext

/**
 * Posisi terakhir semua layar dan tab. Dimuat sekali sebelum layar pertama digambar,
 * supaya tiap layar langsung mulai di posisi itu tanpa menampilkan bawaan dulu.
 */
internal class NavMemory {
    private val values = mutableMapOf<String, String>()
    var loaded = false
        private set

    operator fun get(name: String): String = values[name].orEmpty()

    fun put(name: String, value: String) {
        values[name] = value
    }

    fun fill(saved: Map<String, String>) {
        values.putAll(saved)
        loaded = true
    }
}

/** Satu memori untuk seluruh proses. */
internal val NavCache = NavMemory()

/** Simpan setiap perubahan posisi. */
@Composable
internal fun SaveNav(name: String, current: String) {
    val context = LocalContext.current.applicationContext
    val latest by rememberUpdatedState(current)
    LaunchedEffect(name) {
        val store = SettingsStore(context)
        snapshotFlow { latest }.collect {
            NavCache.put(name, it)
            store.setNav(name, it)
        }
    }
}
