package com.example.gallerycleaner

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.filled.Check
import com.example.gallerycleaner.ui.components.reliefRaised
import com.example.gallerycleaner.ui.components.reliefRecessed
import com.example.gallerycleaner.ui.components.rememberReliefTokens
import com.example.gallerycleaner.ui.components.ReliefIconButton
import com.example.gallerycleaner.ui.components.ReliefTextField
import com.example.gallerycleaner.ui.components.ReliefDialog
import com.example.gallerycleaner.ui.components.ReliefTextButton
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.gallerycleaner.ui.components.GlassCard
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import java.util.Calendar

@Composable
internal fun GroupRow(
    group: MediaGroup,
    progressStore: ProgressStore?,
    label: String?,
    onClick: () -> Unit,
    onRename: ((String) -> Unit)?
) {
    var reviewed by remember(group.key) { mutableIntStateOf(0) }
    // Batch98: rememberSaveable, same reasoning as Batch97's HomeScreen
    // search fix — MainActivity has no configChanges override, so a
    // rotation while this dialog is open used to just silently close it
    // (Boolean resets to false on Activity recreate), discarding
    // whatever rename the person was mid-typing with 0 warning.
    var showRenameDialog by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(group.key, progressStore) {
        if (progressStore != null) {
            reviewed = progressStore.progressFlow(group.key).first()
        }
    }

    // Clamped here, on every recomposition, rather than only once inside the
    // LaunchedEffect above. `group.items.size` can shrink after the effect
    // already cached `reviewed` — e.g. the user swipes 4 of 10 photos
    // (progress saved as 4), one of those 4 lands in Trash, and Home's
    // LazyColumn keeps this same GroupRow alive (same `group.key`) instead
    // of remounting it. The effect never reruns since its keys didn't
    // change, so a stale, un-clamped `reviewed` against the now-smaller item
    // count could push the fraction past 1.0 — showing a still-partial
    // folder as "done" (full ring + checkmark) even though photos in it
    // haven't actually all been swiped.
    val clampedReviewed = reviewed.coerceIn(0, group.items.size)
    val fraction = if (group.items.isEmpty()) 0f else clampedReviewed / group.items.size.toFloat()
    val done = fraction >= 1f && group.items.isNotEmpty()
    val displayName = label ?: displayGroupName(group.key)

    // Folder-summary line — only shown when the group actually spans more
    // than one folder. In Album mode this is always exactly 1 (the row's
    // own title IS the folder), so it's naturally skipped there — nothing
    // extra to render. In Month mode a row routinely pools photos from
    // several folders (Camera, WhatsApp, Screenshots, ...) with no single
    // folder to name, which is exactly what made a Month row look
    // unexplained next to "Biggest space hogs" (that card lists individual
    // files, each with its own one true folder) — a person unfamiliar with
    // the app had no way to tell why one screen shows folder names and the
    // other doesn't. Surfacing which folders actually contributed makes
    // that difference legible without needing to already understand
    // Month-vs-Album as a concept.
    val distinctFolders = remember(group.items) { group.items.map { it.bucketName }.distinct() }

    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = 0.dp,
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.padding(16.dp).fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CoverThumbnail(items = group.items)

            Spacer(Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    displayName,
                    fontWeight = FontWeight.SemiBold,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    "${group.items.size} item",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (distinctFolders.size > 1) {
                    Spacer(Modifier.height(2.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            painterResource(id = R.drawable.ic_folder),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                            modifier = Modifier.size(12.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            folderSummaryText(distinctFolders),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Custom in-app name, independent of whatever the device's own
            // Gallery app calls this folder — see FolderLabelStore for why
            // that's necessary rather than just reading the OS name. Not
            // offered for search-result rows (onRename == null) — renaming
            // from a filtered, possibly-partial view of a folder's contents
            // would be a confusing place to do it.
            if (onRename != null) {
                ReliefIconButton(onClick = { showRenameDialog = true }) {
                    Icon(
                        Icons.Filled.Edit,
                        contentDescription = "Ubah nama folder",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            if (progressStore != null) {
                Spacer(Modifier.width(8.dp))
                ProgressRing(fraction = fraction, done = done)
            }
        }
    }

    if (showRenameDialog && onRename != null) {
        RenameFolderDialog(
            currentName = displayName,
            hasCustomLabel = label != null,
            onDismiss = { showRenameDialog = false },
            onConfirm = { newName ->
                onRename(newName)
                showRenameDialog = false
            },
            onResetToOriginal = {
                onRename("")
                showRenameDialog = false
            }
        )
    }
}

/** "Camera, WhatsApp Images" for 2, "Camera, WhatsApp Images +3 more" for
 *  more than 2 — short enough to fit a single line next to the folder icon
 *  without needing the row to grow taller for a long list of names. */
private fun folderSummaryText(folders: List<String>): String =
    if (folders.size <= 2) {
        folders.joinToString(", ")
    } else {
        "${folders.take(2).joinToString(", ")} +${folders.size - 2} lainnya"
    }

@Composable
internal fun RenameFolderDialog(
    currentName: String,
    hasCustomLabel: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
    onResetToOriginal: () -> Unit
) {
    // Paired with GroupRow's showRenameDialog fix above — without this one
    // too, the dialog would survive rotation now but reopen with the
    // *original* name instead of whatever the person had already typed.
    var text by rememberSaveable { mutableStateOf(currentName) }
    ReliefDialog(
        onDismissRequest = onDismiss,
        title = { Text("Ubah Nama Folder") },
        text = {
            Column {
                Text(
                    "Tindakan ini hanya mengubah nama yang tampil di aplikasi ini — tidak mengubah " +
                        "nama folder aslinya dan tidak memengaruhi aplikasi Galeri di ponsel Anda.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(12.dp))
                ReliefTextField(
                    value = text,
                    onValueChange = { text = it },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            ReliefTextButton(
                onClick = { onConfirm(text) },
                enabled = text.isNotBlank()
            ) { Text("Simpan") }
        },
        dismissButton = {
            Row {
                if (hasCustomLabel) {
                    ReliefTextButton(onClick = onResetToOriginal) { Text("Setel ulang") }
                }
                ReliefTextButton(onClick = onDismiss) { Text("Batal") }
            }
        }
    )
}

/** A single, clear cover thumbnail — replaces the earlier 3-photo overlapping
 *  stack, which read as visually messy and tripled the image-decode work per
 *  row for little benefit. One crisp image loads faster and looks cleaner. */
@Composable
internal fun CoverThumbnail(items: List<MediaItem>) {
    val cover = items.firstOrNull()
    Box(
        modifier = Modifier
            .size(56.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
    ) {
        if (cover != null) {
            MediaPreview(
                item = cover,
                contentScale = ContentScale.Crop,
                decodeSize = 160, // small, exact decode target — keeps list scrolling smooth
                lowMemory = true, // dozens of these can be alive on screen at once
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

/** Small circular progress indicator drawn by hand for a tighter, calmer look than the default. */
@Composable
internal fun ProgressRing(fraction: Float, done: Boolean) {
    val tokens = rememberReliefTokens()
    val arcColor = MaterialTheme.colorScheme.primary
    val trackColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)

    // Selesai: lempeng beraksen bercentang. Belum: cekungan dengan rel yang tetap terlihat.
    val relief = if (done) {
        Modifier.reliefRaised(CircleShape, tokens, depth = 2, accent = true)
    } else {
        Modifier.reliefRecessed(CircleShape, tokens, inset = 2)
    }
    Box(modifier = Modifier.size(40.dp).then(relief), contentAlignment = Alignment.Center) {
        if (done) {
            Icon(
                Icons.Filled.Check,
                contentDescription = "Selesai diperiksa",
                tint = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.size(22.dp)
            )
        } else {
            androidx.compose.foundation.Canvas(modifier = Modifier.size(24.dp)) {
                val stroke = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                drawArc(trackColor, startAngle = -90f, sweepAngle = 360f, useCenter = false, style = stroke)
                drawArc(arcColor, startAngle = -90f, sweepAngle = 360f * fraction, useCenter = false, style = stroke)
            }
        }
    }
}

