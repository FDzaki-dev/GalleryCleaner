package com.example.gallerycleaner

import com.example.gallerycleaner.ui.components.ReliefTextButton
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.example.gallerycleaner.ui.components.DangerButton
import com.example.gallerycleaner.ui.components.GlassButton
import com.example.gallerycleaner.ui.components.GlassCard

/** Multi-select alternative to swiping one photo at a time: tap thumbnails
 *  to select several, then bulk-delete them in one action. Selected items
 *  are handed off through [onDeleteSelected] into the same `pendingDeletes`
 *  list the swipe flow uses — nothing is permanently removed until the
 *  screen is exited (see finishAndExit in SwipeScreen), so this is exactly
 *  as safe/reversible as a normal swipe session, just faster for clearing
 *  out many photos at once. */
@Composable
internal fun GridSelectContent(
    items: List<MediaItem>,
    pendingDeleteIds: Set<Long>,
    selected: List<Long>,
    onToggleSelect: (Long) -> Unit,
    onDeleteSelected: () -> Unit,
    onCompressSelected: () -> Unit,
    pendingOrganizedIds: Set<Long> = emptySet(),
    onOrganizeSelected: (() -> Unit)? = null,
    // Batch126: was internal `zoomedItem` state + a direct FullscreenViewer
    // call at the bottom of this composable. FullscreenViewer dropped its
    // Dialog wrapper this batch (see SwipeScreenCard.kt's Batch126 comment
    // — Dialog's separate Window had broken insets + rotation), which means
    // it now needs to be a top-level sibling of SwipeScreen's own Scaffold
    // to actually cover the full screen — GridSelectContent itself is
    // composed INSIDE that Scaffold's content slot, too deep for a plain
    // (non-Dialog) fillMaxSize() box here to reach past it. Handing the tap
    // up as a callback lets SwipeScreen.kt own the single top-level
    // FullscreenViewer call for both view modes.
    onZoomRequest: (MediaItem) -> Unit
) {
    // Items already handled (via this grid or a prior swipe decision) drop
    // out of view immediately — visible, immediate confirmation that a
    // bulk-delete action actually took effect.
    val visibleItems = remember(items, pendingDeleteIds, pendingOrganizedIds) {
        items.filterNot { it.id in pendingDeleteIds || it.id in pendingOrganizedIds }
    }
    val allSelected = visibleItems.isNotEmpty() && selected.size == visibleItems.size

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                if (selected.isEmpty()) "${visibleItems.size} foto" else "${selected.size} dipilih",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            ReliefTextButton(onClick = {
                if (allSelected) {
                    // `selected` is owned by the caller (SwipeScreen) as a
                    // SnapshotStateList; toggle each one off individually
                    // through the same callback rather than assuming direct
                    // mutation access to it here.
                    selected.toList().forEach(onToggleSelect)
                } else {
                    visibleItems.map { it.id }.filterNot { it in selected }.forEach(onToggleSelect)
                }
            }) {
                Text(if (allSelected) "Batalkan pilihan" else "Pilih semua")
            }
        }

        LazyVerticalGrid(
            columns = GridCells.Fixed(3),
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(4.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            items(visibleItems, key = { it.id }) { item ->
                // Same fix as TrashScreen.kt's grid: `selected` is a shared
                // SnapshotStateList, so checking membership directly here would
                // recompose every visible cell on any toggle, not just this one.
                // derivedStateOf narrows the invalidation to just the cell whose
                // membership actually changed.
                val isSelected by remember(item.id) { derivedStateOf { item.id in selected } }
                Box(
                    modifier = Modifier
                        .aspectRatio(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onToggleSelect(item.id) }
                ) {
                    MediaPreview(
                        item = item,
                        contentScale = ContentScale.Crop,
                        decodeSize = 200,
                        lowMemory = true,
                        modifier = Modifier.fillMaxSize()
                    )
                    // Own clickable, nested inside the cell's clickable Box —
                    // Compose resolves the tap to whichever one is actually
                    // under the finger, so tapping this icon zooms without
                    // also toggling selection underneath it.
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .size(48.dp)
                            .clickable { onZoomRequest(item) }
                    ) {
                        Icon(
                            painterResource(id = R.drawable.ic_zoom_in),
                            contentDescription = "Lihat ukuran penuh",
                            tint = Color.White,
                            modifier = Modifier
                                .padding(4.dp)
                                .size(32.dp)
                                .background(Color.Black.copy(alpha = 0.45f), CircleShape)
                                .padding(6.dp)
                        )
                    }
                    if (isSelected) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.Black.copy(alpha = 0.45f))
                        )
                        Icon(
                            Icons.Filled.Check,
                            contentDescription = "Terpilih",
                            tint = Color.White,
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(4.dp)
                                .size(20.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary)
                                .padding(2.dp)
                        )
                    }
                }
            }
        }

        if (selected.isNotEmpty()) {
            GlassCard(modifier = Modifier.fillMaxWidth(), contentPadding = 0.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    horizontalArrangement = Arrangement.Center
                ) {
                    GlassButton(text = "Kompres ${selected.size}", onClick = onCompressSelected)
                    if (onOrganizeSelected != null) {
                        Spacer(Modifier.width(12.dp))
                        GlassButton(text = "Pindahkan ${selected.size}", onClick = onOrganizeSelected)
                    }
                    Spacer(Modifier.width(12.dp))
                    DangerButton(text = "Hapus ${selected.size} yang dipilih", onClick = onDeleteSelected)
                }
            }
        }
    }
}

@Composable
internal fun Filmstrip(
    items: List<MediaItem>,
    currentIndex: Int,
    onSelect: (Int) -> Unit,
    organizedIds: Set<Long> = emptySet(),
    deletedIds: Set<Long> = emptySet()
) {
    val listState = rememberLazyListState()
    LaunchedEffect(currentIndex) {
        listState.animateScrollToItem(currentIndex.coerceIn(0, (items.size - 1).coerceAtLeast(0)))
    }
    LazyRow(
        state = listState,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        items(items.size, key = { i -> items[i].id }) { i ->
            val item = items[i]
            val isCurrent = i == currentIndex
            // i < currentIndex alone only catches items passed sequentially
            // in swipe order. Both organizedIds (Batch93) and deletedIds
            // (Batch94, same root cause found during Batch93's investigation
            // — SwipeScreen.kt keeps pending-deleted items in `sortedItems`
            // too, at their original position) can sit AHEAD of currentIndex
            // via a Grid-mode bulk action, so position alone isn't enough —
            // same dim+check overlay below, now 3 reasons to trigger it.
            val isReviewed = i < currentIndex || item.id in organizedIds || item.id in deletedIds
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .then(
                        if (isCurrent) Modifier.background(MaterialTheme.colorScheme.primary)
                        else Modifier
                    )
                    .padding(if (isCurrent) 2.dp else 0.dp)
                    .clickable(onClick = { onSelect(i) })
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(8.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                    contentAlignment = Alignment.Center
                ) {
                    MediaPreview(
                        item = item,
                        contentScale = ContentScale.Fit,
                        decodeSize = 100,
                        lowMemory = true, // the whole strip can be scrolled through rapidly
                        modifier = Modifier.fillMaxSize()
                    )
                }
                if (isReviewed) {
                    Box(
                        modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.5f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("✓", color = Color.White, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}

