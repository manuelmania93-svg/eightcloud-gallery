package app.eightcloud.gallery.ui

import androidx.compose.foundation.background
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.platform.testTag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.TextButton
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.eightcloud.gallery.data.DetailsLoader
import app.eightcloud.gallery.data.MediaItem
import app.eightcloud.gallery.data.UpdateState
import app.eightcloud.gallery.data.MediaSort
import app.eightcloud.gallery.backup.BackupEntry
import app.eightcloud.gallery.data.SortField
import coil.compose.AsyncImage
import kotlinx.coroutines.launch
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

internal sealed class GridEntry(val key: String) {
    class Header(val title: String, var count: Int = 0) : GridEntry("header-$title")
    class Media(val item: MediaItem) : GridEntry("media-${item.id}")
    class Memories(val items: List<MediaItem>) : GridEntry("memories")
}

internal fun buildEntries(items: List<MediaItem>, field: SortField): List<GridEntry> {
    val entries = ArrayList<GridEntry>(items.size + 64)
    var lastLabel: String? = null
    var currentHeader: GridEntry.Header? = null
    val zone = ZoneId.systemDefault()
    val today = LocalDate.now(zone)
    val dayFormatter = DateTimeFormatter.ofPattern("d MMM yyyy")
    for (item in items) {
        val label: String? = when (field) {
            SortField.DATE -> {
                val day = Instant.ofEpochMilli(item.dateMillis).atZone(zone).toLocalDate()
                when (day) {
                    today -> "Today"
                    today.minusDays(1) -> "Yesterday"
                    else -> day.format(dayFormatter)
                }
            }
            SortField.NAME -> MediaSort.letterLabel(item.name)
            SortField.SIZE -> null
        }
        if (label != null && label != lastLabel) {
            currentHeader = GridEntry.Header(label)
            entries.add(currentHeader)
            lastLabel = label
        }
        if (label != null) currentHeader?.let { it.count++ }
        entries.add(GridEntry.Media(item))
    }
    return entries
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun GridScreen(viewModel: GalleryViewModel) {
    val items by viewModel.items.collectAsState()
    val loading by viewModel.loading.collectAsState()
    val columns by viewModel.columns.collectAsState()
    val sortField by viewModel.sortField.collectAsState()
    val sortAscending by viewModel.sortAscending.collectAsState()
    val favoritesOnly by viewModel.favoritesOnly.collectAsState()
    val statusFilter by viewModel.statusFilter.collectAsState()
    val selection by viewModel.selection.collectAsState()
    val sectionCounts by viewModel.sectionCounts.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    val videosOnly by viewModel.videosOnly.collectAsState()
    var searchActive by remember { mutableStateOf(false) }
    val context = LocalContext.current
    var showDeleteDialog by remember { mutableStateOf(false) }
    val deleteLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) {
        viewModel.clearSelection()
        viewModel.loadMedia()
    }
    val favorites by viewModel.favorites.collectAsState()
    val statusById by viewModel.statusById.collectAsState()
    val updateState by viewModel.updateState.collectAsState()
    val splitIds by viewModel.splitIds.collectAsState()
    val bucketFilter by viewModel.bucketFilter.collectAsState()
    val smartFilter by viewModel.smartFilter.collectAsState()

    androidx.compose.runtime.LaunchedEffect(Unit) { viewModel.refreshBackupStatus() }
    var sortMenuOpen by remember { mutableStateOf(false) }
    var sliderDragging by remember { mutableStateOf(false) }
    var showJumpPicker by remember { mutableStateOf(false) }
    val jumpToEntryIndex = remember { mutableStateOf<Int?>(null) }
    var zoomAccumulator by remember { mutableStateOf(1f) }

    val entries by viewModel.entries.collectAsState()
    val gridState = rememberLazyGridState()

    // Restore the last grid position (anchored by item id) once entries are
    // available - after process death, app restart, or returning from the viewer.
    var anchorApplied = remember { mutableStateOf(false) }
    androidx.compose.runtime.LaunchedEffect(entries.size) {
        if (!anchorApplied.value && entries.isNotEmpty()) {
            anchorApplied.value = true
            val anchorId = viewModel.gridAnchorId
            if (anchorId != null) {
                val target = entries.indexOfFirst { it is GridEntry.Media && it.item.id == anchorId }
                if (target >= 0) gridState.scrollToItem(target, viewModel.gridAnchorOffset)
            }
        }
    }
    // Track the visible position so it can be restored later. Throttled so
    // scrolling does not write to prefs on every frame.
    androidx.compose.runtime.LaunchedEffect(gridState, entries) {
        androidx.compose.runtime.snapshotFlow {
            gridState.firstVisibleItemIndex to gridState.firstVisibleItemScrollOffset
        }.collect { pos ->
            kotlinx.coroutines.delay(250)
            val entry = entries.getOrNull(pos.first)
            val id = (entry as? GridEntry.Media)?.item?.id
            viewModel.saveGridAnchor(id, pos.second)
        }
    }

    androidx.compose.runtime.LaunchedEffect(jumpToEntryIndex.value) {
        jumpToEntryIndex.value?.let { target ->
            jumpToEntryIndex.value = null
            gridState.scrollToItem(target)
        }
    }
    val monthJumps = remember(entries) {
        // "yyyy-MM" -> first entry index to count, for the jump picker.
        val zone = ZoneId.systemDefault()
        val firstIndex = LinkedHashMap<String, Int>()
        val counts = HashMap<String, Int>()
        entries.forEachIndexed { index, entry ->
            if (entry is GridEntry.Media) {
                val ym = YearMonth.from(
                    Instant.ofEpochMilli(entry.item.dateMillis).atZone(zone)
                ).toString()
                if (!firstIndex.containsKey(ym)) firstIndex[ym] = index
                counts[ym] = (counts[ym] ?: 0) + 1
            }
        }
        firstIndex.map { (ym, index) -> Triple(ym, index, counts[ym] ?: 0) }
    }

    Scaffold(
        topBar = {
            if (selection.isNotEmpty()) {
                TopAppBar(
                    title = { Text("${selection.size} selected") },
                    navigationIcon = {
                        IconButton(onClick = { viewModel.clearSelection() }) {
                            Icon(Icons.Filled.Close, contentDescription = "Clear selection")
                        }
                    },
                    actions = {
                        IconButton(onClick = { viewModel.moveSelectionToSecure() }) {
                            Icon(Icons.Filled.Lock, contentDescription = "Move to secure folder")
                        }
                        IconButton(onClick = { viewModel.backUpSelection() }) {
                            Icon(Icons.Filled.CloudUpload, contentDescription = "Back up selected")
                        }
                        IconButton(onClick = {
                            val uris = items.filter { it.id in selection }.map { Uri.parse(it.uri) }
                            if (uris.isNotEmpty()) {
                                val intent = Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                                    type = "*/*"
                                    putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(uris))
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                context.startActivity(Intent.createChooser(intent, null))
                            }
                        }) {
                            Icon(Icons.Filled.Share, contentDescription = "Share selected")
                        }
                        if (smartFilter?.startsWith("cat_") == true) {
                            IconButton(onClick = {
                                val cat = smartFilter!!
                                selection.forEach { id ->
                                    viewModel.setCategoryOverride(id, cat, true)
                                }
                                viewModel.clearSelection()
                            }) {
                                Icon(
                                    Icons.Filled.Clear,
                                    contentDescription = "Not this category"
                                )
                            }
                        }
                        IconButton(onClick = { viewModel.trashSelection() }) {
                            Icon(Icons.Filled.DeleteOutline, contentDescription = "Move to trash")
                        }
                        IconButton(onClick = { showDeleteDialog = true }) {
                            Icon(Icons.Filled.Delete, contentDescription = "Delete permanently")
                        }
                    }
                )
            } else {
            val sortLabel = when (sortField) {
                SortField.DATE -> "Date"
                SortField.NAME -> "Name"
                SortField.SIZE -> "Size"
            }
            SkyHeader(
                sortLabel = sortLabel,
                searchActive = searchActive,
                searchQuery = searchQuery,
                onSearchChange = { viewModel.setSearchQuery(it) },
                onToggleSearch = {
                    if (searchActive) viewModel.setSearchQuery("")
                    searchActive = !searchActive
                },
                favoritesOnly = favoritesOnly,
                onToggleFavorites = { viewModel.toggleFavoritesOnly() },
                sortMenuOpen = sortMenuOpen,
                onSortMenuOpen = { sortMenuOpen = it },
                sortField = sortField,
                sortAscending = sortAscending,
                onSort = { f, a -> viewModel.setSort(f, a); sortMenuOpen = false }
            )
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (smartFilter != null) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(50),
                    modifier = Modifier
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                        .clickable { viewModel.setSmartFilter(null) }
                ) {
                    Text(
                        text = "Album: ${viewModel.smartTitle(smartFilter!!)}  ✕",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }
            if (bucketFilter != null) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(50),
                    modifier = Modifier
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                        .clickable { viewModel.setBucketFilter(null) }
                ) {
                    Text(
                        text = "Album: $bucketFilter  ✕",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }
            when (val state = updateState) {
                is UpdateState.Available -> updateBanner(
                    "Update available: ${state.info.versionName}. Tap to download.",
                    "update_banner_available"
                ) { viewModel.downloadUpdate() }
                is UpdateState.Downloading -> updateBanner(
                    "Downloading update... ${state.percent}%",
                    "update_banner_downloading"
                ) {}
                is UpdateState.ReadyToInstall -> updateBanner(
                    "Update ready. Tap to install.",
                    "update_banner_ready"
                ) { viewModel.installUpdate() }
                else -> {}
            }
            StatusFilterRow(
                selected = statusFilter,
                counts = sectionCounts,
                favoritesOnly = favoritesOnly,
                videosOnly = videosOnly,
                onSelect = { viewModel.setStatusFilter(it) },
                onToggleFavorites = { viewModel.toggleFavoritesOnly() },
                onToggleVideos = { viewModel.toggleVideosOnly() }
            )
            Box(modifier = Modifier.weight(1f)) {
            when {
                loading -> CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                items.isEmpty() -> Text(
                    text = if (favoritesOnly) "No favorites yet" else if (statusFilter != StatusFilter.ALL) "Nothing in this section" else "No photos or videos yet",
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(32.dp),
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                else -> LazyVerticalGrid(
                    state = gridState,
                    columns = GridCells.Fixed(columns),
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("mediaGrid")
                        .pointerInput(columns) {
                            // Pinch-to-zoom only: consume only when 2+ fingers are
                            // down, so single-finger scrolling is never eaten.
                            awaitEachGesture {
                                awaitFirstDown(requireUnconsumed = false)
                                while (true) {
                                    val event = awaitPointerEvent()
                                    if (event.changes.none { it.pressed }) break
                                    if (event.changes.count { it.pressed } > 1) {
                                        val zoom = event.calculateZoom()
                                        zoomAccumulator *= zoom
                                        if (zoomAccumulator > 1.3f && columns > MediaSort.MIN_COLUMNS) {
                                            viewModel.setColumns(columns - 1)
                                            zoomAccumulator = 1f
                                        } else if (zoomAccumulator < 0.77f && columns < MediaSort.MAX_COLUMNS) {
                                            viewModel.setColumns(columns + 1)
                                            zoomAccumulator = 1f
                                        }
                                        event.changes.forEach {
                                            if (it.position != it.previousPosition) it.consume()
                                        }
                                    }
                                }
                            }
                        },
                    contentPadding = PaddingValues(8.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(entries, key = { it.key }, contentType = {
                        when (it) {
                            is GridEntry.Header -> "header"
                            is GridEntry.Media -> "media"
                            is GridEntry.Memories -> "memories"
                        }
                    }, span = {
                        when (it) {
                            is GridEntry.Header -> GridItemSpan(maxLineSpan)
                            is GridEntry.Media -> GridItemSpan(1)
                            is GridEntry.Memories -> GridItemSpan(maxLineSpan)
                        }
                    }) { entry ->
                        when (entry) {
                            is GridEntry.Header -> Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = entry.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                                Text(
                                    text = "${entry.count} " + if (entry.count == 1) "item" else "items",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            is GridEntry.Media -> MediaThumb(
                                item = entry.item,
                                fastScrolling = sliderDragging,
                                isSplit = splitIds.contains(entry.item.id),
                                status = statusById[entry.item.id],
                                isFavorite = favorites.contains(entry.item.id),
                                isSelected = selection.contains(entry.item.id),
                                onClick = {
                                    if (selection.isNotEmpty()) {
                                        viewModel.toggleSelect(entry.item.id)
                                    } else {
                                        val index = items.indexOfFirst { it.id == entry.item.id }
                                        if (index >= 0) viewModel.openViewer(index)
                                    }
                                },
                                onLongClick = { viewModel.toggleSelect(entry.item.id) },
                                onToggleFavorite = { viewModel.toggleFavorite(entry.item.id) }
                            )
                            is GridEntry.Memories -> MemoriesCard(
                                memories = entry.items,
                                onOpen = { item ->
                                    val index = items.indexOfFirst { it.id == item.id }
                                    if (index >= 0) viewModel.openViewer(index)
                                }
                            )
                        }
                    }
                }
            }
            if (entries.size > 30) {
                FastScrollBar(gridState, entries, sortField, onDraggingChange = { sliderDragging = it })
            }
            if (sortField == SortField.DATE && entries.isNotEmpty()) {
                // Sticky month-year pill: always shows where the grid is.
                val firstIndex = gridState.firstVisibleItemIndex
                val stickyMedia = (0..3).asSequence()
                    .map { entries.getOrNull(firstIndex + it) }
                    .filterIsInstance<GridEntry.Media>()
                    .firstOrNull()
                if (stickyMedia != null) {
                    val stickyLabel = YearMonth.from(
                        Instant.ofEpochMilli(stickyMedia.item.dateMillis)
                            .atZone(ZoneId.systemDefault())
                    ).format(DateTimeFormatter.ofPattern("MMMM yyyy"))
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(50),
                        shadowElevation = 4.dp,
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 6.dp)
                            .clickable { showJumpPicker = true }
                    ) {
                        Text(
                            text = stickyLabel,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                        )
                    }
                }
            }
            }
        }
    }

    if (showJumpPicker) {
        AlertDialog(
            onDismissRequest = { showJumpPicker = false },
            title = { Text("Jump to month") },
            text = {
                androidx.compose.foundation.lazy.LazyColumn {
                    items(monthJumps.size) { index ->
                        val (ym, entryIndex, count) = monthJumps[index]
                        val label = YearMonth.parse(ym)
                            .format(DateTimeFormatter.ofPattern("MMMM yyyy"))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    showJumpPicker = false
                                    jumpToEntryIndex.value = entryIndex
                                }
                                .padding(vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(label, style = MaterialTheme.typography.titleMedium)
                            Text(
                                "$count",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showJumpPicker = false }) { Text("Close") }
            }
        )
    }

    if (showDeleteDialog) {
        val chosen = items.filter { it.id in selection }
        val notBackedUp = chosen.count { statusById[it.id] != BackupEntry.BACKED_UP }
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text("Delete permanently") },
            text = {
                Text(
                    "Delete ${chosen.size} selected items permanently?" +
                        (if (notBackedUp > 0)
                            " $notBackedUp of them are NOT backed up in the cloud and cannot be recovered."
                        else
                            " All of them are backed up in the cloud and can be restored from the Backup tab.") +
                        " To keep them recoverable for 30 days, cancel and use Move to trash instead."
                )
            },
            confirmButton = {
                TextButton(
                    enabled = chosen.isNotEmpty(),
                    onClick = {
                        showDeleteDialog = false
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                            val request = MediaStore.createDeleteRequest(
                                context.contentResolver,
                                chosen.map { Uri.parse(it.uri) }
                            )
                            deleteLauncher.launch(IntentSenderRequest.Builder(request.intentSender).build())
                        } else {
                            Toast.makeText(context, "Needs Android 11 or newer", Toast.LENGTH_LONG).show()
                        }
                    }
                ) { Text("Delete permanently") }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun androidx.compose.foundation.layout.BoxScope.FastScrollBar(
    gridState: LazyGridState,
    entries: List<GridEntry>,
    field: SortField,
    onDraggingChange: (Boolean) -> Unit
) {
    val scope = rememberCoroutineScope()
    BoxWithConstraints(
        modifier = Modifier
            .align(Alignment.CenterEnd)
            .fillMaxHeight()
            .width(32.dp)
    ) {
        val density = androidx.compose.ui.platform.LocalDensity.current
        val thumbHeight = 64.dp
        val thumbHeightPx = with(density) { thumbHeight.toPx() }
        val trackHeightPx = with(density) { (maxHeight - thumbHeight).toPx() }.coerceAtLeast(1f)
        val total = entries.size
        var dragOffsetPx by remember { mutableStateOf<Float?>(null) }
        var pendingIndex by remember { mutableStateOf<Int?>(null) }

        // Apply at most one jump per frame, latest target wins. Firing a
        // scrollToItem per pointer-move event thrashes the scroll state at
        // large library sizes.
        androidx.compose.runtime.LaunchedEffect(dragOffsetPx != null) {
            if (dragOffsetPx == null) return@LaunchedEffect
            while (dragOffsetPx != null) {
                val target = pendingIndex
                if (target != null) {
                    pendingIndex = null
                    gridState.scrollToItem(target.coerceIn(0, total - 1))
                }
                withFrameNanos { }
            }
        }

        val fraction: Float = dragOffsetPx?.let { (it / trackHeightPx).coerceIn(0f, 1f) }
            ?: if (total <= 1) 0f
            else (gridState.firstVisibleItemIndex.toFloat() / (total - 1)).coerceIn(0f, 1f)
        val thumbOffsetDp = with(density) { (fraction * trackHeightPx).toDp() }
        // Only while dragging: a bubble popping up on every fling looked
        // like a second scrollbar next to the thumb.
        val showBubble = dragOffsetPx != null

        // The whole strip is a jump zone: tap or drag anywhere on it to go
        // straight to that position, no matter how large the library is.
        Box(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .fillMaxHeight()
                .width(32.dp)
                .testTag("fastScrollStrip")
                .pointerInput(total, trackHeightPx) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        app.eightcloud.gallery.AppLog.log("slider", "drag start, total=" + total)
                        onDraggingChange(true)
                        dragOffsetPx = (down.position.y - thumbHeightPx / 2f).coerceIn(0f, trackHeightPx)
                        pendingIndex = ((dragOffsetPx!! / trackHeightPx) * (total - 1))
                            .roundToInt().coerceIn(0, total - 1)
                        while (true) {
                            val event = awaitPointerEvent()
                            if (event.changes.none { it.pressed }) break
                            event.changes.forEach { change ->
                                change.consume()
                                dragOffsetPx = (change.position.y - thumbHeightPx / 2f)
                                    .coerceIn(0f, trackHeightPx)
                                pendingIndex = ((dragOffsetPx!! / trackHeightPx) * (total - 1))
                                    .roundToInt().coerceIn(0, total - 1)
                            }
                        }
                        val finalIndex = pendingIndex
                        app.eightcloud.gallery.AppLog.log("slider", "drag end, target=" + finalIndex)
                        dragOffsetPx = null
                        pendingIndex = null
                        onDraggingChange(false)
                        if (finalIndex != null) {
                            scope.launch { gridState.scrollToItem(finalIndex.coerceIn(0, total - 1)) }
                        }
                    }
                }
        )

        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .offset(y = thumbOffsetDp)
                .padding(end = 4.dp)
                .width(10.dp)
                .height(thumbHeight)
                .clip(RoundedCornerShape(5.dp))
                .background(MaterialTheme.colorScheme.primary.copy(alpha = if (dragOffsetPx != null) 0.95f else 0.5f))
        )

        if (showBubble) {
            // Label the item at the exact drag position, not whatever happens
            // to be visible first - the visible window lags behind the thumb
            // while dragging, which showed a wrong/stale date.
            val labelIndex = dragOffsetPx
                ?.let { ((it / trackHeightPx) * (total - 1)).roundToInt().coerceIn(0, total - 1) }
                ?: gridState.firstVisibleItemIndex
            val label = bubbleLabelOf(entries.getOrNull(labelIndex), field)
            androidx.compose.material3.Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = RoundedCornerShape(12.dp),
                shadowElevation = 4.dp,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .offset(y = thumbOffsetDp)
                    .padding(end = 24.dp)
            ) {
                Text(
                    text = label,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
        }
    }
}

private val fullDateFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMM yyyy")

private fun bubbleLabelOf(entry: GridEntry?, field: SortField): String = when (entry) {
    is GridEntry.Header -> entry.title
    is GridEntry.Memories -> "On this day"
    is GridEntry.Media -> when (field) {
        SortField.DATE -> Instant.ofEpochMilli(entry.item.dateMillis)
            .atZone(ZoneId.systemDefault()).toLocalDate().format(fullDateFormatter)
        SortField.SIZE -> MediaSort.sizeLabel(entry.item.sizeBytes)
        SortField.NAME -> MediaSort.letterLabel(entry.item.name)
    }
    null -> ""
}
@Composable
private fun MemoriesCard(memories: List<MediaItem>, onOpen: (MediaItem) -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.primaryContainer,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .padding(4.dp)
            .fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Text(
                "On this day",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
            androidx.compose.foundation.lazy.LazyRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.padding(top = 8.dp)
            ) {
                items(memories.size) { i ->
                    val m = memories[i]
                    AsyncImage(
                        model = coil.request.ImageRequest.Builder(androidx.compose.ui.platform.LocalContext.current)
                            .data(m.uri)
                            .size(256, 256)
                            .build(),
                        contentDescription = m.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(76.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onOpen(m) }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MediaThumb(
    item: MediaItem,
    fastScrolling: Boolean,
    isSplit: Boolean,
    status: String?,
    isFavorite: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onToggleFavorite: () -> Unit
) {
    var thumbnailFailed by remember(item.uri) { mutableStateOf(false) }
    Box(
        modifier = Modifier
            .aspectRatio(1f)
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
    ) {
        if (!fastScrolling) {
            AsyncImage(
                model = coil.request.ImageRequest.Builder(androidx.compose.ui.platform.LocalContext.current)
                    .data(item.uri)
                    .size(512, 512)
                    .build(),
                contentDescription = item.name,
                contentScale = ContentScale.Crop,
                onError = { thumbnailFailed = true },
                onSuccess = { thumbnailFailed = false },
                modifier = Modifier.fillMaxSize()
            )
        }
        if (thumbnailFailed && !fastScrolling) {
            Text(
                "Preview unavailable",
                modifier = Modifier.align(Alignment.Center).padding(12.dp),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(6.dp)
                .size(26.dp)
                .background(Color.White, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            val (badgeIcon, badgeTint, badgeDesc) = when (status) {
                BackupEntry.BACKED_UP -> Triple(Icons.Filled.CloudDone, Color(0xFF2E86D4), "Backed up")
                BackupEntry.CLOUD_ONLY -> Triple(Icons.Filled.CloudDownload, Color(0xFF41719E), "Cloud only")
                BackupEntry.MISSING_IN_CLOUD -> Triple(Icons.Filled.Warning, Color(0xFFE2A455), "Missing in cloud")
                else -> Triple(Icons.Filled.Smartphone, Color(0xFF8AA0B4), "Local only")
            }
            Icon(
                imageVector = badgeIcon,
                contentDescription = badgeDesc,
                tint = badgeTint,
                modifier = Modifier.size(15.dp)
            )
        }
        if (isSelected) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.25f))
            )
            Icon(
                imageVector = Icons.Filled.CheckCircle,
                contentDescription = "Selected",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(5.dp)
                    .size(22.dp)
            )
        }
        if (isSplit) {
            Text(
                "Split",
                color = Color.White,
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(5.dp)
                    .background(Color(0x99000000), RoundedCornerShape(6.dp))
                    .padding(horizontal = 5.dp, vertical = 1.dp)
            )
        }
        IconButton(
            onClick = onToggleFavorite,
            modifier = Modifier.align(Alignment.TopStart).size(40.dp)
        ) {
            Icon(
                imageVector = if (isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                contentDescription = if (isFavorite) "Remove favorite" else "Add favorite",
                tint = if (isFavorite) Color(0xFFFF608A) else Color.White,
                modifier = Modifier.background(Color(0x99000000), CircleShape).padding(4.dp).size(20.dp)
            )
        }
        if (item.isVideo) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(5.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color.Black.copy(alpha = 0.45f))
                    .padding(horizontal = 5.dp, vertical = 2.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Filled.PlayArrow,
                        contentDescription = "Video",
                        tint = Color.White,
                        modifier = Modifier.size(12.dp)
                    )
                    Text(
                        text = if (item.durationMs > 0) DetailsLoader.formatDuration(item.durationMs) else "Video",
                        color = Color.White,
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            }
        }
    }
}

@Composable
private fun CloudPuff(modifier: Modifier = Modifier, alpha: Float = 0.85f) {
    val c = Color.White.copy(alpha = alpha)
    Row(modifier = modifier, verticalAlignment = Alignment.Bottom) {
        Box(modifier = Modifier.size(22.dp).background(c, CircleShape))
        Box(modifier = Modifier.size(34.dp).offset(y = (-10).dp).background(c, CircleShape))
        Box(modifier = Modifier.size(22.dp).background(c, CircleShape))
    }
}

@Composable
private fun SkyHeader(
    sortLabel: String,
    searchActive: Boolean,
    searchQuery: String,
    onSearchChange: (String) -> Unit,
    onToggleSearch: () -> Unit,
    favoritesOnly: Boolean,
    onToggleFavorites: () -> Unit,
    sortMenuOpen: Boolean,
    onSortMenuOpen: (Boolean) -> Unit,
    sortField: SortField,
    sortAscending: Boolean,
    onSort: (SortField, Boolean) -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF5FA9E8), Color(0xFF9CCDF3), Color(0xFFEDF7FF))
                )
            )
            .statusBarsPadding()
            .padding(bottom = 10.dp)
    ) {
        CloudPuff(
            modifier = Modifier.align(Alignment.TopEnd).padding(top = 6.dp, end = 12.dp),
            alpha = 0.55f
        )
        CloudPuff(
            modifier = Modifier.align(Alignment.CenterStart).padding(start = 120.dp, top = 2.dp),
            alpha = 0.35f
        )
        if (searchActive) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                androidx.compose.material3.OutlinedTextField(
                    value = searchQuery,
                    onValueChange = onSearchChange,
                    placeholder = { Text("Search name or date (2026-10)") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                    colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = Color.White,
                        unfocusedContainerColor = Color.White
                    )
                )
                IconButton(onClick = onToggleSearch) {
                    Icon(Icons.Filled.Close, contentDescription = "Close search", tint = Color(0xFF0A3A66))
                }
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Filled.Cloud,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(52.dp)
                    )
                    Text(
                        text = "8",
                        color = Color(0xFF2E86D4),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
                Text(
                    text = "8CloudGallery",
                    color = Color(0xFF0A3A66),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(start = 8.dp)
                )
                androidx.compose.foundation.layout.Spacer(modifier = Modifier.weight(1f))
                IconButton(onClick = onToggleSearch) {
                    Icon(Icons.Filled.Search, contentDescription = "Search", tint = Color(0xFF0A3A66))
                }
                IconButton(onClick = onToggleFavorites) {
                    Icon(
                        imageVector = if (favoritesOnly) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                        contentDescription = "Favorites filter",
                        tint = if (favoritesOnly) Color(0xFFE2557A) else Color(0xFF0A3A66)
                    )
                }
                Box {
                    Surface(
                        color = Color.White,
                        shape = RoundedCornerShape(50),
                        shadowElevation = 2.dp,
                        modifier = Modifier.clickable { onSortMenuOpen(true) }
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.SwapVert,
                                contentDescription = null,
                                tint = Color(0xFF2E86D4),
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Sort: $sortLabel",
                                color = Color(0xFF0A3A66),
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 4.dp)
                            )
                            Icon(
                                imageVector = Icons.Filled.KeyboardArrowDown,
                                contentDescription = "Sort options",
                                tint = Color(0xFF0A3A66),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                    DropdownMenu(expanded = sortMenuOpen, onDismissRequest = { onSortMenuOpen(false) }) {
                        SortOption("Date (newest first)", SortField.DATE, false, sortField, sortAscending) {
                            onSort(SortField.DATE, false)
                        }
                        SortOption("Date (oldest first)", SortField.DATE, true, sortField, sortAscending) {
                            onSort(SortField.DATE, true)
                        }
                        SortOption("Size (largest first)", SortField.SIZE, false, sortField, sortAscending) {
                            onSort(SortField.SIZE, false)
                        }
                        SortOption("Size (smallest first)", SortField.SIZE, true, sortField, sortAscending) {
                            onSort(SortField.SIZE, true)
                        }
                        SortOption("Name (A-Z)", SortField.NAME, true, sortField, sortAscending) {
                            onSort(SortField.NAME, true)
                        }
                        SortOption("Name (Z-A)", SortField.NAME, false, sortField, sortAscending) {
                            onSort(SortField.NAME, false)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SortOption(
    label: String,
    field: SortField,
    ascending: Boolean,
    currentField: SortField,
    currentAscending: Boolean,
    onClick: () -> Unit
) {
    DropdownMenuItem(
        text = {
            Text(if (field == currentField && ascending == currentAscending) "$label  ✓" else label)
        },
        onClick = onClick
    )
}

@Composable
private fun StatusFilterRow(
    selected: StatusFilter,
    counts: Map<StatusFilter, Int>,
    favoritesOnly: Boolean,
    videosOnly: Boolean,
    onSelect: (StatusFilter) -> Unit,
    onToggleFavorites: () -> Unit,
    onToggleVideos: () -> Unit
) {
    val options = listOf(
        StatusFilter.ALL to "All",
        StatusFilter.BACKED_UP to "Backed up",
        StatusFilter.PENDING to "Pending",
        StatusFilter.CLOUD_ONLY to "Cloud only"
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 8.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        for ((filter, label) in options) {
            val isSelected = filter == selected
            val count = counts[filter] ?: 0
            Surface(
                color = if (isSelected) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .clickable { onSelect(filter) }
            ) {
                Text(
                    text = "$label ($count)",
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    style = MaterialTheme.typography.labelMedium,
                    color = if (isSelected) MaterialTheme.colorScheme.onPrimary
                    else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        FilterChip(label = "Favorites", selected = favoritesOnly, onClick = onToggleFavorites)
        FilterChip(label = "Videos", selected = videosOnly, onClick = onToggleVideos)
    }
}

@Composable
private fun FilterChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Surface(
        color = if (selected) MaterialTheme.colorScheme.primary
        else MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
    ) {
        Text(
            text = label,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) MaterialTheme.colorScheme.onPrimary
            else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun updateBanner(text: String, tag: String, onClick: () -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.secondaryContainer,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag(tag)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSecondaryContainer,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
        )
    }
}
