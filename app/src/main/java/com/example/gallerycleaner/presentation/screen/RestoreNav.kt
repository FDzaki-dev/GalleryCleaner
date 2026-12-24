package com.example.gallerycleaner

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.platform.LocalContext
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filterNotNull

/**
 * Posisi terakhir semua layar dan tab. Dimuat sekali sebelum layar pertama digambar,
 * supaya tiap layar langsung mulai di posisi itu tanpa menampilkan bawaan dulu.
 */
internal object NavCache {
    private val values = mutableMapOf<String, String>()
    private val filled = AtomicBoolean()
    val loaded: Boolean get() = filled.get()

    operator fun get(name: String): String = values[name].orEmpty()

    fun put(name: String, value: String) {
        values[name] = value
    }

    fun fill(saved: Map<String, String>) {
        values.putAll(saved)
        filled.set(true)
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

/** Posisi daftar tersimpan sebagai "indeks,geseran". */
private fun savedIndexOffset(name: String): Pair<Int, Int> {
    val parts = NavCache[name].split(',')
    return (parts.getOrNull(0)?.toIntOrNull() ?: 0) to (parts.getOrNull(1)?.toIntOrNull() ?: 0)
}

/** Simpan hanya saat gulir berhenti, agar DataStore tidak ditulis tiap bingkai. */
@Composable
private fun SavePosition(name: String, state: ScrollableState, position: () -> String) {
    val context = LocalContext.current.applicationContext
    LaunchedEffect(name, state) {
        val store = SettingsStore(context)
        snapshotFlow { if (state.isScrollInProgress) null else position() }
            .filterNotNull()
            .distinctUntilChanged()
            // Nilai pertama adalah posisi yang baru dipulihkan.
            .drop(1)
            .collect {
                NavCache.put(name, it)
                store.setNav(name, it)
            }
    }
}

@Composable
internal fun rememberSavedScrollState(name: String): ScrollState {
    val state = remember(name) { ScrollState(savedIndexOffset(name).first) }
    SavePosition(name, state) { state.value.toString() }
    return state
}

@Composable
internal fun rememberSavedLazyListState(name: String): LazyListState {
    val state = remember(name) { savedIndexOffset(name).let { LazyListState(it.first, it.second) } }
    SavePosition(name, state) { "${state.firstVisibleItemIndex},${state.firstVisibleItemScrollOffset}" }
    return state
}

@Composable
internal fun rememberSavedLazyGridState(name: String): LazyGridState {
    val state = remember(name) { savedIndexOffset(name).let { LazyGridState(it.first, it.second) } }
    SavePosition(name, state) { "${state.firstVisibleItemIndex},${state.firstVisibleItemScrollOffset}" }
    return state
}
