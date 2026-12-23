package com.example.gallerycleaner

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import com.example.gallerycleaner.ui.components.GlassCard

internal enum class HomeSection(val titleRes: Int) {
    QUICK_CLEAN(R.string.home_section_quick_clean),
    SCANS(R.string.home_section_smart_detection),
    ALL_PHOTOS(R.string.home_section_all_photos),
}

/** Bertahan saat Beranda ditinggal ke layar geser, jadi pengguna kembali ke tempat semula. */
internal class HomeNavViewModel : ViewModel() {
    var section by mutableStateOf(HomeSection.values().firstOrNull { it.name == NavCache["home_section"] })
    val photosListState = LazyListState()
}

/** Ringkasan di atas, lalu satu ubin per tujuan. Gulir hanya terpakai bila layar tidak cukup tinggi. */
@Composable
internal fun HomeHub(
    modifier: Modifier,
    albumCount: Int,
    onSelect: (HomeSection) -> Unit,
    header: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        header()
        Row(
            modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            HubTile(
                title = stringResource(HomeSection.QUICK_CLEAN.titleRes),
                icon = rememberVectorPainter(Icons.Filled.Delete),
                modifier = Modifier.weight(1f).fillMaxHeight(),
                onClick = { onSelect(HomeSection.QUICK_CLEAN) }
            )
            HubTile(
                title = stringResource(HomeSection.SCANS.titleRes),
                icon = rememberVectorPainter(Icons.Filled.Search),
                modifier = Modifier.weight(1f).fillMaxHeight(),
                onClick = { onSelect(HomeSection.SCANS) }
            )
        }
        HubTile(
            title = stringResource(HomeSection.ALL_PHOTOS.titleRes) + " ($albumCount)",
            icon = painterResource(R.drawable.ic_folder),
            modifier = Modifier.fillMaxWidth(),
            onClick = { onSelect(HomeSection.ALL_PHOTOS) }
        )
    }
}

@Composable
private fun HubTile(title: String, icon: Painter, modifier: Modifier, onClick: () -> Unit) {
    GlassCard(modifier = modifier.heightIn(min = 112.dp), onClick = onClick) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Text(title, style = MaterialTheme.typography.titleSmall)
        }
    }
}
