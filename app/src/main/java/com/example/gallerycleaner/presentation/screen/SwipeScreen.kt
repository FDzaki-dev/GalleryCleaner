package com.example.gallerycleaner

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animate
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.imageLoader
import coil.request.ImageRequest
import com.example.gallerycleaner.ui.components.AdaptiveTopBar
import com.example.gallerycleaner.ui.components.GlassCard
import com.example.gallerycleaner.ui.components.ReliefChip
import com.example.gallerycleaner.ui.components.ReliefDialog
import com.example.gallerycleaner.ui.components.ReliefIconButton
import com.example.gallerycleaner.ui.components.ReliefSpinner
import com.example.gallerycleaner.ui.components.ReliefTextButton
import com.example.gallerycleaner.ui.components.reliefRaised
import com.example.gallerycleaner.ui.components.rememberReliefTokens
import com.example.gallerycleaner.ui.theme.themedHeading
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

// Shared between the prefetch pass above and SwipeCard's own MediaPreview
// call below — both MUST request the same decode size, since Coil's cache
// key includes it. A mismatch here means prefetching does nothing useful.
internal const val SWIPE_CARD_DECODE_SIZE = 600

/** Two ways to review the same folder: one photo at a time (Swipe), or
 *  several at once via checkboxes in a grid (Grid) — see the view-mode
 *  toggle in SwipeScreen's top bar. */
private enum class SwipeViewMode { Swipe, Grid }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SwipeScreen(
    group: MediaGroup,
    displayName: String,
    progressStore: ProgressStore,
    hapticsEnabled: Boolean = true,
    onBack: () -> Unit,
    onFinishWithDeletions: (List<MediaItem>) -> Unit,
    onCompressRequest: (List<MediaItem>) -> Unit = {},
    existingFolders: List<String> = emptyList(),
    onOrganizeRequest: (List<MediaItem>, String) -> Unit = { _, _ -> },
    sortOption: SortOption = SortOption.DATE,
    onSortChange: (SortOption) -> Unit = {},
    // ROADMAP Fase E "Default sort + arah" — same shared-state pattern as
    // sortOption/onSortChange just above (one source of truth with Home,
    // not a screen-local copy).
    sortAscending: Boolean = false,
    onSortDirectionChange: (Boolean) -> Unit = {}
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    // [Batch131] Same local-construction pattern as VideoPlayerSurface
    // (SwipeScreenCard.kt, Batch129) and same reasoning: this is the only
    // setting this screen reads, so a parameter threaded in from
    // MainActivity would widen this change's blast radius for no benefit.
    // See SettingsStore.kt's shareTextEnabledFlow doc for the off-by-
    // default reasoning.
    val settingsStore = remember { SettingsStore(context) }
    val shareTextEnabled by settingsStore.shareTextEnabledFlow.collectAsStateWithLifecycle(initialValue = false)
    // Batch144 "Manage move-to albums": pin/sembunyi folder tujuan di
    // OrganizeFolderDialog. Default kosong = dialog persis kayak sebelumnya.
    val pinnedMoveFolders by settingsStore.pinnedMoveFoldersFlow.collectAsStateWithLifecycle(initialValue = emptySet<String>())
    val hiddenMoveFolders by settingsStore.hiddenMoveFoldersFlow.collectAsStateWithLifecycle(initialValue = emptySet<String>())
    // [Batch146] "Personalize cleaning screen" (Fase E) — 4 toggle tampilan
    // dari Sponge 2.6.1. Initial = nilai default di SettingsStore biar frame
    // pertama nggak kedip beda dari kondisi yang disimpan.
    val showTopMediaStrip by settingsStore.showTopMediaStripFlow.collectAsStateWithLifecycle(initialValue = true)
    val showFileDetails by settingsStore.showFileDetailsFlow.collectAsStateWithLifecycle(initialValue = true)
    val showMoveFolders by settingsStore.showMoveFoldersFlow.collectAsStateWithLifecycle(initialValue = true)
    val proceedButtonOnTop by settingsStore.proceedButtonOnTopFlow.collectAsStateWithLifecycle(initialValue = false)
    var index by remember(group.key) { mutableIntStateOf(0) }
    // Re-sorted view of this folder's items — ROADMAP Fase A item 4.
    // Audit finding (Batch20): Sort already reached SwipeScreen correctly
    // even before this change, because MediaRepository.group() sorts items
    // BEFORE grouping, so group.items arrives here pre-sorted by whatever
    // sortOption was active on Home at the moment the folder was opened.
    // What was actually missing was the ability to CHANGE sort without
    // backing out to Home first — this menu + sortedItems is that.
    // MediaRepository.sortItems made public (was private) specifically so
    // this reuses the exact same sort logic Home uses, rather than a
    // second implementation that could silently drift from it.
    val sortedItems = remember(group.items, sortOption, sortAscending) {
        MediaRepository.sortItems(group.items, sortOption, sortAscending)
    }
    // Tracks the sort actually last applied to `index`/progress, separate
    // from the `sortOption` prop itself — lets the effect below tell "user
    // just changed sort mid-session" (reset position) apart from "prop
    // arrived already matching, nothing to reset" (initial composition,
    // must NOT clobber a restored resume position).
    var lastAppliedSort by remember(group.key) { mutableStateOf(sortOption) }
    // Same reasoning as lastAppliedSort above, extended to direction — a
    // direction flip reorders `sortedItems` exactly like a field change
    // does, so it needs the same index/undo reset below.
    var lastAppliedDirection by remember(group.key) { mutableStateOf(sortAscending) }
    val pendingDeletes = remember(group.key) { mutableStateListOf<MediaItem>() }
    // Items sent off to a different folder via "Organize" — kept separate
    // from pendingDeletes (they're not deleted, and onFinishWithDeletions'
    // contract is specifically about trash/deletion) but tracked the same
    // way so the swipe/grid flow skips past them just like a delete would.
    val pendingOrganized = remember(group.key) { mutableStateListOf<MediaItem>() }
    var organizeTarget by remember(group.key) { mutableStateOf<List<MediaItem>?>(null) }
    var restored by remember(group.key) { mutableStateOf(false) }
    // [Batch147] Prompt "cek ulang dari awal?" — dirujuk dari perilaku Sponge
    // 2.6.1 ("You have already reviewed all the items for this album...").
    // Cuma nyala SEKALI per pembukaan folder, tepat setelah progres lama
    // dipulihkan dan ternyata sudah mentok di ujung; nggak pernah nyala
    // gara-gara user baru selesai geser di sesi yang sama.
    var showReviewAgainPrompt by remember(group.key) { mutableStateOf(false) }
    var lastDecision by remember(group.key) { mutableStateOf<Pair<MediaItem, SwipeDecision>?>(null) }
    var buttonDecision by remember(group.key) { mutableStateOf<SwipeDecision?>(null) }
    // Batch99: rememberSaveable, same reasoning as Batch97/98 — rotation survival sweep
    var showFullscreen by rememberSaveable { mutableStateOf(false) }
    var showInfo by rememberSaveable { mutableStateOf(false) }
    // Blocks a NEW decision from starting until the current one has fully
    // resolved (animation finished, index advanced, progress saved). Without
    // this, spamming Delete/Keep rapidly could change `buttonDecision`
    // again while SwipeCard's animate-then-decide coroutine for the
    // PREVIOUS tap was still mid-flight — Compose cancels that coroutine
    // when its key changes, so `onDecision` (the index++ / pendingDeletes
    // update) could be skipped entirely for the cancelled tap, leaving
    // `index` and `pendingDeletes` out of sync with what actually got
    // reviewed. Enough of that compounding under sustained spam is what was
    // showing up as the app going unresponsive.
    var isTransitioning by remember(group.key) { mutableStateOf(false) }

    var viewMode by remember(group.key) {
        mutableStateOf(SwipeViewMode.values().firstOrNull { it.name == NavCache["swipe_view"] } ?: SwipeViewMode.Swipe)
    }
    SaveNav("swipe_view", viewMode.name)
    val gridSelected = remember(group.key) { mutableStateListOf<Long>() }
    // Batch126: grid-mode's zoom target, moved up from GridSelectContent's
    // own internal state — FullscreenViewer is no longer a Dialog, so it
    // needs to be called from here (top level, sibling to Scaffold below)
    // instead of from inside GridSelectContent (nested in Scaffold's
    // content slot) to actually cover the full screen. Same reset-per-group
    // behavior as before: GridSelectContent's old unkeyed `remember{}` got
    // a fresh instance whenever it re-entered composition for a new group
    // (viewMode itself resets to Swipe on group.key change) — remember(group.key)
    // here reproduces that directly.
    var zoomedGridItem by remember(group.key) { mutableStateOf<MediaItem?>(null) }

    LaunchedEffect(group.key) {
        val savedIndex = progressStore.progressFlow(group.key).first()
        index = savedIndex.coerceIn(0, sortedItems.size)
        // [Batch147] Folder yang kebuka dengan progres sudah penuh dulunya
        // langsung jatuh ke panel "selesai" tanpa jalan keluar selain Kembali.
        // Item kosong dikecualikan (nggak ada yang bisa dicek ulang).
        if (sortedItems.isNotEmpty() && savedIndex >= sortedItems.size) {
            showReviewAgainPrompt = true
        }
        restored = true
    }

    // Fires only on an actual mid-session sort change (see lastAppliedSort
    // doc comment above) — a resort invalidates what position `index`
    // pointed at (item N under DATE order isn't item N under SIZE order),
    // so position + the one-step undo are reset rather than left pointing
    // at the wrong photo. pendingDeletes/pendingOrganized are untouched:
    // those are id-based sets, not positional, so they stay correct
    // regardless of reordering.
    LaunchedEffect(sortOption, sortAscending) {
        if (sortOption != lastAppliedSort || sortAscending != lastAppliedDirection) {
            lastAppliedSort = sortOption
            lastAppliedDirection = sortAscending
            index = 0
            lastDecision = null
            progressStore.saveProgress(group.key, 0)
        }
    }

    // Quietly warm the image cache for the next couple of photos so the swipe
    // never has to wait on a fresh decode mid-gesture. This size MUST match
    // SwipeCard's own request size (see MediaPreview call below) — Coil's
    // cache key includes the requested size, so a mismatched prefetch size
    // creates a second, never-reused cache entry for the same photo instead
    // of warming the one the card will actually ask for. That used to be
    // 900 here vs 600 on the card: every prefetch was pure waste, decoding
    // and caching a bitmap nothing ever displayed.
    LaunchedEffect(index, group.key, sortOption, sortAscending) {
        val loader = context.imageLoader
        // [Batch150] detekt ForEachOnRange: forEach pada range -> for biasa (hasil sama).
        for (i in (index + 1)..(index + 2)) {
            sortedItems.getOrNull(i)?.let { item ->
                loader.enqueue(
                    ImageRequest.Builder(context)
                        .data(item.uri)
                        .size(SWIPE_CARD_DECODE_SIZE)
                        .build()
                )
            }
        }
    }

    fun finishAndExit() {
        scope.launch { progressStore.saveProgress(group.key, index) }
        onFinishWithDeletions(pendingDeletes.toList())
        onBack()
    }

    BackHandler { finishAndExit() }

    // Grid multi-select (below) can mark items for deletion out of sequence,
    // ahead of wherever `index` currently points. Without skipping past
    // those here, continuing to swipe afterward could show the user a photo
    // they already decided to delete via grid — plain `group.items.getOrNull(index)`
    // has no way to know that happened. Recomputed fresh every recomposition
    // rather than memoized, since pendingDeletes is small (one folder's worth)
    // and this keeps it trivially correct with no stale-cache risk.
    val pendingDeleteIds = pendingDeletes.map { it.id }.toSet()
    val pendingOrganizedIds = pendingOrganized.map { it.id }.toSet()
    val skipIds = pendingDeleteIds + pendingOrganizedIds
    val currentItem = run {
        var i = index
        while (i < sortedItems.size && sortedItems[i].id in skipIds) i++
        sortedItems.getOrNull(i)
    }
    // The raw `index` can undercount once items ahead of it have been
    // grid-deleted — find currentItem's real position for an accurate
    // "N of Total" label instead of just showing the stale pointer.
    val currentPosition = currentItem?.let { item ->
        sortedItems.indexOfFirst { it.id == item.id } + 1
    } ?: (index + 1)

    Scaffold(
        topBar = {
            AdaptiveTopBar(
                title = { Text(themedHeading(displayName)) },
                navigationIcon = {
                    ReliefIconButton(onClick = { finishAndExit() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali")
                    }
                },
                actions = {
                    if (viewMode == SwipeViewMode.Swipe) {
                        if (currentItem != null) {
                            ReliefIconButton(onClick = {
                                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = context.contentResolver.getType(currentItem.uri) ?: "image/*"
                                    putExtra(Intent.EXTRA_STREAM, currentItem.uri)
                                    if (shareTextEnabled) {
                                        putExtra(Intent.EXTRA_TEXT, currentItem.displayName)
                                    }
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                context.startActivity(Intent.createChooser(sendIntent, null))
                            }) {
                                Icon(Icons.Filled.Share, contentDescription = "Bagikan foto")
                            }
                        }
                        if (currentItem != null) {
                            ReliefIconButton(onClick = { showInfo = true }) {
                                Text("ⓘ", style = MaterialTheme.typography.titleMedium)
                            }
                        }
                        if (lastDecision != null) {
                            ReliefIconButton(
                                enabled = !isTransitioning,
                                onClick = {
                                    val (item, decision) = lastDecision ?: return@ReliefIconButton
                                    if (decision is SwipeDecision.Delete) pendingDeletes.remove(item)
                                    index = (index - 1).coerceAtLeast(0)
                                    lastDecision = null
                                    scope.launch { progressStore.saveProgress(group.key, index) }
                                }
                            ) {
                                Icon(painterResource(id = R.drawable.ic_undo), contentDescription = "Batalkan geseran terakhir")
                            }
                        }
                    }
                    // Sort control (ROADMAP Fase A item 4) — lets the current
                    // sortOption be changed without leaving to Home first.
                    // Available in both view modes (Grid benefits from it
                    // just as much as Swipe does).
                    // Batch99: rememberSaveable, same reasoning as Batch97/98 — rotation survival sweep
                    var showSortMenu by rememberSaveable { mutableStateOf(false) }
                    Box {
                        ReliefIconButton(onClick = { showSortMenu = true }) {
                            Icon(painterResource(id = R.drawable.ic_sort), contentDescription = "Urutan: ${sortOption.label}")
                        }
                        DropdownMenu(
                            expanded = showSortMenu,
                            onDismissRequest = { showSortMenu = false },
                            modifier = Modifier.reliefRaised(rememberReliefTokens().card, rememberReliefTokens(), 0)
                        ) {
                            SortOption.values().forEach { option ->
                                ReliefChip(
                                    selected = option == sortOption,
                                    label = option.label,
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
                                    onClick = {
                                        showSortMenu = false
                                        if (option != sortOption) onSortChange(option)
                                    }
                                )
                            }
                            // ROADMAP Fase E "Default sort + arah" — flips
                            // whichever order is natural for `sortOption`
                            // above (Newest->Oldest/Largest->Smallest/A-Z->Z-A)
                            // rather than a separate literal ascending
                            // concept, memakai chip relief yang sama
                            // dengan baris pilihan di atasnya.
                            ReliefChip(
                                selected = sortAscending,
                                label = if (sortAscending) "Urutan dibalikkan" else "Urutan bawaan",
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
                                onClick = {
                                    showSortMenu = false
                                    onSortDirectionChange(!sortAscending)
                                }
                            )
                        }
                    }
                    // Grid mode is an alternative to swiping one at a time —
                    // multi-select several photos and bulk-delete them.
                    // Deliberately independent of isTransitioning: grid
                    // actions are synchronous list mutations, not animated,
                    // so there's no analogous in-flight-animation race to
                    // guard against here.
                    ReliefIconButton(onClick = {
                        viewMode = if (viewMode == SwipeViewMode.Swipe) SwipeViewMode.Grid else SwipeViewMode.Swipe
                        gridSelected.clear()
                    }) {
                        Icon(
                            if (viewMode == SwipeViewMode.Swipe) painterResource(id = R.drawable.ic_grid_view) else painterResource(id = R.drawable.ic_view_carousel),
                            contentDescription = if (viewMode == SwipeViewMode.Swipe) "Beralih ke tampilan kisi" else "Beralih ke tampilan geser"
                        )
                    }
                    // [Batch146] "Move proceed button to top as checkmark"
                    // (Sponge 2.6.1). Jalur yang sama persis dengan tombol
                    // Kembali/BackHandler — finishAndExit() nyimpen progres,
                    // nyerahin pendingDeletes, lalu keluar — jadi 0 logic
                    // baru, cuma jalan pintas yang kelihatan. Digate
                    // !isTransitioning kayak tombol Undo biar keputusan yang
                    // lagi animasi nggak ketinggalan.
                    if (proceedButtonOnTop) {
                        ReliefIconButton(
                            enabled = !isTransitioning,
                            onClick = { finishAndExit() }
                        ) {
                            Icon(Icons.Filled.Check, contentDescription = "Proses item yang ditandai lalu keluar")
                        }
                    }
                },
                containerColor = MaterialTheme.colorScheme.background.copy(alpha = 0.72f)
            )
        },
        // Transparent (Batch22) — see matching comment in HomeScreen.kt.
        // contentColor (Batch24 fix) — see matching comment in HomeScreen.kt.
        containerColor = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onBackground
    ) { padding ->
        Column(
            modifier = Modifier.padding(padding).fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (!restored) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    ReliefSpinner()
                }
                return@Column
            }

            // Audit Gap P1 #7 (Batch54) + P1 #8 (Batch61): both
            // findNearDuplicates() and findBlurryPhotos() are local,
            // no-ML heuristics with a hardcoded cutoff (Hamming distance 5;
            // Laplacian variance 60.0 — see their doc comments in
            // MediaScanner.kt) — neither is calibrated per resolution,
            // low-light noise, or intentional soft-focus/bokeh, so both can
            // misjudge a photo. Unlike "Duplicate files" (exact byte-for-byte
            // hash, a real confirmation), these groups must never read as a
            // confirmed verdict — this banner is the one place that
            // distinction reaches the user, right where the delete decision
            // actually happens. Deliberately a UX reframing, not an
            // algorithm change: the audit's own conclusion for a heuristic
            // like this is "always suggestion, never fatal", not a specific
            // threshold/calibration fix — and tuning the actual pixel math
            // without a compiler/device to verify against real photos would
            // be a stab in the dark here. Keyed off group.key (the literal
            // strings HomeScreen.kt constructs these groups with, same
            // pattern every other synthetic group here already relies on),
            // not [displayName], since a custom folder label should never be
            // able to suppress this notice.
            val heuristicSuggestionText = when (group.key) {
                "Similar photos" ->
                    "Ini hanya saran kecocokan, bukan duplikat yang pasti — dikelompokkan berdasarkan kemiripan visual. Periksa setiap foto terlebih dahulu sebelum dihapus."
                "Blurry photos" ->
                    "Disarankan karena kemungkinan buram — hanya perkiraan otomatis, bukan jaminan. Foto berfokus lembut yang memang disengaja juga dapat ikut tertandai. Periksa setiap foto terlebih dahulu sebelum dihapus."
                else -> null
            }
            if (heuristicSuggestionText != null) {
                GlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .padding(top = 8.dp),
                    contentPadding = 12.dp
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Filled.Info,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            heuristicSuggestionText,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }

            if (viewMode == SwipeViewMode.Grid) {
                GridSelectContent(
                    positionKey = group.key,
                    items = sortedItems,
                    pendingDeleteIds = pendingDeleteIds,
                    selected = gridSelected,
                    onToggleSelect = { id ->
                        if (id in gridSelected) gridSelected.remove(id) else gridSelected.add(id)
                    },
                    onDeleteSelected = {
                        sortedItems
                            .filter { it.id in gridSelected && it.id !in pendingDeleteIds }
                            .forEach { pendingDeletes.add(it) }
                        gridSelected.clear()
                    },
                    onCompressSelected = {
                        val toCompress = sortedItems.filter { it.id in gridSelected }
                        onCompressRequest(toCompress)
                        gridSelected.clear()
                    },
                    pendingOrganizedIds = pendingOrganizedIds,
                    onOrganizeSelected = if (showMoveFolders) {
                        {
                            organizeTarget = sortedItems.filter { it.id in gridSelected }
                        }
                    } else null,
                    onZoomRequest = { zoomedGridItem = it }
                )
            } else {
                if (showTopMediaStrip) {
                    Filmstrip(
                        items = sortedItems,
                        currentIndex = index,
                        onSelect = { tapped ->
                            index = tapped
                            scope.launch { progressStore.saveProgress(group.key, index) }
                        },
                        organizedIds = pendingOrganizedIds,
                        deletedIds = pendingDeleteIds
                    )
                }

                if (currentItem != null) {
                    InfoBar(item = currentItem, position = currentPosition, total = sortedItems.size, showDetails = showFileDetails)
                }

                Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    if (currentItem == null) {
                        FinishedPanel(
                            deletedCount = pendingDeletes.size,
                            reviewedCount = sortedItems.size,
                            onDone = { finishAndExit() }
                        )
                    } else {
                        // FITUR PREVIEW BAYANGAN DI BELAKANG SUDAH DIHAPUS TOTAL DI SINI
                        // Hanya menyisakan satu kartu utama yang aktif dan responsif
                        SwipeCard(
                            item = currentItem,
                            enabled = !isTransitioning,
                            externalDecision = buttonDecision,
                            hapticsEnabled = hapticsEnabled,
                            onExternalDecisionHandled = { buttonDecision = null },
                            onZoomRequest = { showFullscreen = true },
                            onDecision = { decision ->
                                if (decision is SwipeDecision.Delete) pendingDeletes.add(currentItem)
                                lastDecision = currentItem to decision
                                index += 1
                                scope.launch { progressStore.saveProgress(group.key, index) }
                                isTransitioning = false
                            }
                        )
                    }
                }

                if (currentItem != null) {
                    ActionButtonRow(
                        enabled = !isTransitioning,
                        onDelete = {
                            if (!isTransitioning) {
                                isTransitioning = true
                                buttonDecision = SwipeDecision.Delete
                            }
                        },
                        onSkip = {
                            if (!isTransitioning) {
                                isTransitioning = true
                                lastDecision = currentItem to SwipeDecision.Keep
                                index += 1
                                scope.launch { progressStore.saveProgress(group.key, index) }
                                // Skip has no animation to wait on, but still goes
                                // through the same gate so a burst of rapid taps
                                // advances one item per tap instead of racing
                                // ahead of Compose's own recomposition.
                                isTransitioning = false
                            }
                        },
                        onKeep = {
                            if (!isTransitioning) {
                                isTransitioning = true
                                buttonDecision = SwipeDecision.Keep
                            }
                        },
                        onOrganize = if (showMoveFolders) {
                            {
                                if (!isTransitioning) {
                                    organizeTarget = listOf(currentItem)
                                }
                            }
                        } else null
                    )
                }
            }
        }
    }

    if (showFullscreen && currentItem != null) {
        FullscreenViewer(item = currentItem, onDismiss = { showFullscreen = false })
    }
    // Batch126: grid-mode's zoom viewer, now called from here instead of
    // from inside GridSelectContent — see that composable's Batch126
    // comment for why (Dialog removal means FullscreenViewer must be a
    // top-level sibling of Scaffold to cover the full screen).
    zoomedGridItem?.let { item ->
        FullscreenViewer(item = item, onDismiss = { zoomedGridItem = null })
    }
    if (showInfo && currentItem != null) {
        FileInfoDialog(item = currentItem, onDismiss = { showInfo = false })
    }
    // [Batch147] "Cek ulang dari awal?" — konfirmasi = persis efek ganti sort
    // di LaunchedEffect(sortOption, sortAscending): posisi ke 0, undo satu
    // langkah direset, progres tersimpan ikut 0. pendingDeletes/pendingOrganized
    // sengaja nggak disentuh (berbasis id, bukan posisi). "Nggak usah" cuma
    // nutup dialog; panel selesai di belakangnya tetap jadi tampilan awal.
    if (showReviewAgainPrompt) {
        ReliefDialog(
            onDismissRequest = { showReviewAgainPrompt = false },
            title = { Text("Semua sudah selesai") },
            text = { Text("Semua item di \"$displayName\" sudah pernah Anda periksa. Ingin memeriksa ulang dari awal?") },
            confirmButton = {
                ReliefTextButton(onClick = {
                    showReviewAgainPrompt = false
                    index = 0
                    lastDecision = null
                    scope.launch { progressStore.saveProgress(group.key, 0) }
                }) { Text("Periksa ulang") }
            },
            dismissButton = {
                ReliefTextButton(onClick = { showReviewAgainPrompt = false }) { Text("Tidak usah") }
            }
        )
    }
    organizeTarget?.let { itemsToOrganize ->
        OrganizeFolderDialog(
            itemCount = itemsToOrganize.size,
            suggestedFolders = existingFolders,
            pinnedFolders = pinnedMoveFolders,
            hiddenFolders = hiddenMoveFolders,
            onTogglePinned = { folder ->
                scope.launch { settingsStore.setMoveFolderPinned(folder, folder !in pinnedMoveFolders) }
            },
            onToggleHidden = { folder ->
                scope.launch { settingsStore.setMoveFolderHidden(folder, folder !in hiddenMoveFolders) }
            },
            onConfirm = { targetFolder ->
                pendingOrganized.addAll(itemsToOrganize.filterNot { it.id in pendingOrganizedIds })
                onOrganizeRequest(itemsToOrganize, targetFolder)
                gridSelected.removeAll(itemsToOrganize.map { it.id }.toSet())
                // Single-photo organize from the swipe button behaves like a
                // decision that isn't Keep/Delete: advance past it the same
                // way Skip does, so the flow doesn't get stuck re-showing a
                // photo that already left this folder.
                if (itemsToOrganize.size == 1 && itemsToOrganize.first().id == currentItem?.id) {
                    index += 1
                    scope.launch { progressStore.saveProgress(group.key, index) }
                }
                organizeTarget = null
            },
            onDismiss = { organizeTarget = null }
        )
    }
}

