package com.example.gallerycleaner

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.flow.first

/**
 * Satu mekanisme untuk semua layar dan tab: pulihkan nilai terakhir saat masuk,
 * lalu simpan setiap perubahan. [restore] hanya menerapkan nilai yang masih dikenal.
 */
@Composable
internal fun RestoreNav(name: String, current: String, restore: (String) -> Unit) {
    val context = LocalContext.current.applicationContext
    val latest by rememberUpdatedState(current)
    val onRestore by rememberUpdatedState(restore)
    LaunchedEffect(name) {
        val store = SettingsStore(context)
        val saved = store.navFlow(name).first()
        if (saved.isNotEmpty()) onRestore(saved)
        // Tunggu satu frame agar nilai hasil pemulihan tidak tertimpa nilai bawaan.
        withFrameNanos {}
        snapshotFlow { latest }.collect { store.setNav(name, it) }
    }
}
