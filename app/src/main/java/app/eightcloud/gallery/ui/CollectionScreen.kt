package app.eightcloud.gallery.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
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
    class Header(val title: String) : CollectionEntry("h-$title")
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
                out.add(CollectionEntry.Header(if (ym == thisMonth) "This month" else ym.format(fmt)))
                last = ym
            }
            out.add(CollectionEntry.Media(m, i))
        }
        out as List<CollectionEntry>
    }
    var acc by remember { mutableIntStateOf(100) }
    Box(Modifier.fillMaxSize()) {
        LazyVerticalGrid(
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
                Text(
                    "Collection",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(start = 16.dp, top = 16.dp, bottom = 4.dp)
                )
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
                    is CollectionEntry.Media -> AsyncImage(
                        model = coil.request.ImageRequest.Builder(androidx.compose.ui.platform.LocalContext.current)
                            .data(entry.item.uri)
                            .size(384, 384)
                            .build(),
                        contentDescription = entry.item.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .aspectRatio(1f)
                            .clickable { viewModel.openViewer(entry.index) }
                    )
                }
            }
        }
    }
}
