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
internal object NavCache {
    private val values = mutableMapOf<String, String>()
    private var loaded = false

    operator fun get(name: String): String = values[name].orEmpty()

    fun put(name: String, value: String) {
        values[name] = value
    }

    suspend fun load(store: SettingsStore) {
        if (loaded) return
        values.putAll(store.navSnapshot())
        loaded = true
    }
}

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
