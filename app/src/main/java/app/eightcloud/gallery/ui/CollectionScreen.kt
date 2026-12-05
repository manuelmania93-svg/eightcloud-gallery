package app.eightcloud.gallery.ui

import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.background
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.layout.onSizeChanged
import kotlinx.coroutines.launch
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.eightcloud.gallery.data.MediaItem
import coil.compose.AsyncImage
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private sealed class CollectionEntry(val key: String) {
    class Header(val title: String, val monthLabel: String, val year: Int) : CollectionEntry("h-$title")
    class Media(val item: MediaItem, val index: Int) : CollectionEntry("m-${item.id}")
}

/**
 * View mode like Gallery Elite: tight square grid with month group headers, no badges on the
 * thumbnails, pinch to change the column count. Reads the same media list as Photos and opens
 * the same viewer; nothing here modifies media.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun CollectionScreen(viewModel: GalleryViewModel) {
    val items by viewModel.items.collectAsState()
    var columns by rememberSaveable { mutableIntStateOf(4) }
    var zoom by remember { mutableIntStateOf(0) }
    val entries = remember(items) {
        val zone = ZoneId.systemDefault()
        val thisMonth = YearMonth.now(zone)
        val fmt = DateTimeFormatter.ofPattern("MMMM yyyy")
        val indexed = items.mapIndexed { i, m -> m to i }.sortedByDescending { it.first.dateMillis }
        val out = ArrayList<CollectionEntry>(indexed.size + 48)
        var last: YearMonth? = null
        for ((m, i) in indexed) {
            val ym = YearMonth.from(Instant.ofEpochMilli(m.dateMillis).atZone(zone))
            if (ym != last) {
                out.add(CollectionEntry.Header(if (ym == thisMonth) "This month" else ym.format(fmt), ym.format(fmt), ym.year))
                last = ym
            }
            out.add(CollectionEntry.Media(m, i))
        }
        out as List<CollectionEntry>
    }
    var acc by remember { mutableIntStateOf(100) }
    val gridState = androidx.compose.foundation.lazy.grid.rememberLazyGridState()
    Box(Modifier.fillMaxSize()) {
        LazyVerticalGrid(
            state = gridState,
            columns = GridCells.Fixed(columns),
            modifier = Modifier
                .fillMaxSize()
                .testTag("collectionGrid")
                .pointerInput(columns) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        while (true) {
                            val event = awaitPointerEvent()
                            if (event.changes.none { it.pressed }) break
                            if (event.changes.count { it.pressed } > 1) {
                                acc = (acc * event.calculateZoom()).toInt()
                                if (acc > 130 && columns > 2) { columns -= 1; acc = 100 }
                                else if (acc < 77 && columns < 7) { columns += 1; acc = 100 }
                                event.changes.forEach { if (it.position != it.previousPosition) it.consume() }
                            }
                        }
                    }
                },
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            item(span = { GridItemSpan(maxLineSpan) }, key = "title") {
                CloudSky(Modifier.statusBarsPadding()) {
                    Text(
                        "Collection",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = androidx.compose.ui.graphics.Color(0xFF0A3A66),
                        modifier = Modifier.padding(start = 16.dp, top = 20.dp, bottom = 16.dp)
                    )
                }
            }
            items(
                entries,
                key = { it.key },
                span = { if (it is CollectionEntry.Header) GridItemSpan(maxLineSpan) else GridItemSpan(1) }
            ) { entry ->
                when (entry) {
                    is CollectionEntry.Header -> Text(
                        entry.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, top = 14.dp, bottom = 6.dp)
                    )
                    is CollectionEntry.Media -> Box(
                        Modifier.aspectRatio(1f).clickable { viewModel.openViewer(entry.index) }
                    ) {
                        AsyncImage(
                            model = coil.request.ImageRequest.Builder(androidx.compose.ui.platform.LocalContext.current)
                                .data(entry.item.uri)
                                .size(384, 384)
                                .build(),
                            contentDescription = entry.item.name,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        if (entry.item.isVideo) {
                            Row(
                                Modifier.align(Alignment.BottomStart).padding(4.dp)
                                    .background(androidx.compose.ui.graphics.Color(0x99000000), androidx.compose.foundation.shape.RoundedCornerShape(6.dp))
                                    .padding(horizontal = 4.dp, vertical = 1.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                androidx.compose.material3.Icon(
                                    androidx.compose.material.icons.Icons.Filled.PlayArrow, contentDescription = "Video",
                                    tint = androidx.compose.ui.graphics.Color.White, modifier = Modifier.size(14.dp)
                                )
                                if (entry.item.durationMs > 0) Text(
                                    app.eightcloud.gallery.data.DetailsLoader.formatDuration(entry.item.durationMs),
                                    color = androidx.compose.ui.graphics.Color.White,
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        }
                    }
                }
            }
        }
        FastScrollSlider(entries, gridState, Modifier.align(Alignment.CenterEnd))
    }
}


/**
 * Right-edge fast scroll like the reference gallery: drag the handle to jump through the whole
 * list, a big month bubble shows where you are, and year chips jump to the first month of a year.
 * Positions are item indexes (the title item is index 0, entries follow).
 */
@Composable
private fun FastScrollSlider(
    entries: List<CollectionEntry>,
    gridState: androidx.compose.foundation.lazy.grid.LazyGridState,
    modifier: Modifier = Modifier
) {
    val total = entries.size + 1
    if (total < 3) return
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var dragging by remember { mutableStateOf(false) }
    var dragFrac by remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
    var heightPx by remember { mutableIntStateOf(1) }
    val density = androidx.compose.ui.platform.LocalDensity.current
    val handlePx = with(density) { 56.dp.toPx() }
    val headers = remember(entries) {
        entries.mapIndexedNotNull { i, e -> if (e is CollectionEntry.Header) Triple(i + 1, e.monthLabel, e.year) else null }
    }
    val yearStarts = remember(headers) { headers.distinctBy { it.third } }
    val first = gridState.firstVisibleItemIndex
    val frac = if (dragging) dragFrac else (first.toFloat() / (total - 1).coerceAtLeast(1)).coerceIn(0f, 1f)
    val shownIndex = if (dragging) (dragFrac * (total - 1)).toInt() else first
    val label = headers.lastOrNull { it.first <= shownIndex }?.second ?: headers.firstOrNull()?.second.orEmpty()

    Box(modifier.fillMaxHeight().width(56.dp).padding(vertical = 12.dp).onSizeChanged { heightPx = it.height }) {
        val travel = (heightPx - handlePx).coerceAtLeast(1f)
        val travelState = androidx.compose.runtime.rememberUpdatedState(travel)
        // Always-visible track so the slider can be found without touching the list.
        Box(
            Modifier
                .align(Alignment.TopEnd)
                .padding(end = 4.dp)
                .width(4.dp)
                .fillMaxHeight()
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.28f), androidx.compose.foundation.shape.RoundedCornerShape(50))
        )
        yearStarts.forEach { h ->
            val f = (h.first.toFloat() / (total - 1)).coerceIn(0f, 1f)
            androidx.compose.material3.Surface(
                shape = androidx.compose.foundation.shape.RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.9f),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset { androidx.compose.ui.unit.IntOffset(-with(density) { 52.dp.roundToPx() }, (f * travel + handlePx / 4).toInt()) }
                    .clickable { scope.launch { gridState.scrollToItem(h.first) } }
            ) { Text("${h.third}", modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp), style = MaterialTheme.typography.labelSmall) }
        }
        androidx.compose.material3.Surface(
            shape = androidx.compose.foundation.shape.RoundedCornerShape(topStart = 28.dp, bottomStart = 28.dp, topEnd = 6.dp, bottomEnd = 6.dp),
            color = androidx.compose.ui.graphics.Color(0xFF2E86D4),
            shadowElevation = 4.dp,
            border = androidx.compose.foundation.BorderStroke(2.dp, androidx.compose.ui.graphics.Color.White),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .offset { androidx.compose.ui.unit.IntOffset(0, (frac * travel).toInt()) }
                .width(if (dragging) 48.dp else 42.dp)
                .height(56.dp)
                .testTag("viewSliderHandle")
        ) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                androidx.compose.material3.Icon(
                    Icons.Filled.Cloud,
                    contentDescription = null,
                    tint = androidx.compose.ui.graphics.Color.White,
                    modifier = Modifier.size(26.dp)
                )
            }
        }
        // Wide invisible touch strip along the edge.
        Box(
            Modifier
                .align(Alignment.TopEnd)
                .fillMaxHeight()
                .width(56.dp)
                .testTag("viewSliderTrack")
                .pointerInput(total) {
                    var lastIdx = -1
                    fun jump(y: Float) {
                        val t = travelState.value
                        dragFrac = ((y - handlePx / 2) / t).coerceIn(0f, 1f)
                        val idx = (dragFrac * (total - 1)).toInt()
                        if (idx != lastIdx) { lastIdx = idx; scope.launch { gridState.scrollToItem(idx) } }
                    }
                    detectVerticalDragGestures(
                        onDragStart = { o -> dragging = true; lastIdx = -1; jump(o.y) },
                        onDragEnd = { dragging = false },
                        onDragCancel = { dragging = false },
                        onVerticalDrag = { change, _ -> change.consume(); jump(change.position.y) }
                    )
                }
        ) {}
    }
    if (dragging) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            androidx.compose.material3.Surface(
                shape = androidx.compose.foundation.shape.RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.inverseSurface.copy(alpha = 0.92f)
            ) {
                Text(
                    label,
                    modifier = Modifier.padding(horizontal = 28.dp, vertical = 16.dp).testTag("viewSliderBubble"),
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.inverseOnSurface
                )
            }
        }
    }
}
