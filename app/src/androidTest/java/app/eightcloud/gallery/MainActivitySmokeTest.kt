package app.eightcloud.gallery

import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.content.ContentValues
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.longClick
import androidx.lifecycle.ViewModelProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.rule.GrantPermissionRule
import app.eightcloud.gallery.ui.GalleryViewModel
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.rules.TestRule
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MainActivitySmokeTest {

    private val composeRule = createAndroidComposeRule<MainActivity>()

    private val mediaPermissions: Array<String> =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) arrayOf(
            android.Manifest.permission.READ_MEDIA_IMAGES,
            android.Manifest.permission.READ_MEDIA_VIDEO
        ) else arrayOf(android.Manifest.permission.READ_EXTERNAL_STORAGE)

    @get:Rule
    val chain: TestRule = RuleChain
        .outerRule(GrantPermissionRule.grant(*mediaPermissions))
        .around(composeRule)

    @org.junit.Before
    fun clearPrefs() {
        // Filters and grid position now persist; isolate each test. The
        // activity (and its ViewModel) is launched by the rule BEFORE this
        // runs, so the live ViewModel must be reset too - clearing prefs
        // alone leaves the stale filter active in memory.
        InstrumentationRegistry.getInstrumentation().targetContext
            .getSharedPreferences("settings", android.content.Context.MODE_PRIVATE)
            .edit().clear().commit()
        composeRule.activityRule.scenario.onActivity { activity ->
            ViewModelProvider(activity)[GalleryViewModel::class.java].resetViewStateForTest()
        }
    }

    @Test
    fun appStarts_showsTitleAndGrid() {
        composeRule.onNodeWithText("8CloudGallery").assertIsDisplayed()
        composeRule.waitUntil(timeoutMillis = 15000) {
            composeRule.onAllNodesWithText("No photos or videos yet")
                .fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test
    fun sortButtonOpensSortMenu() {
        composeRule.onNodeWithText("Sort: Date", substring = true).performClick()
        composeRule.waitUntil(timeoutMillis = 5000) {
            composeRule.onAllNodesWithText("Date (newest first)", substring = true)
                .fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("Size (largest first)", substring = true).assertIsDisplayed()
    }

    @Test
    fun viewerSwipesBetweenPhotos() {
        val resolver = InstrumentationRegistry.getInstrumentation().targetContext.contentResolver
        val now = System.currentTimeMillis()
        val uriA = insertTestImage("SwipeA.png", now - 60_000)
        val uriB = insertTestImage("SwipeB.png", now)
        try {
            composeRule.activityRule.scenario.onActivity { activity ->
                ViewModelProvider(activity)[GalleryViewModel::class.java].loadMedia()
            }
            composeRule.waitUntil(timeoutMillis = 15000) {
                composeRule.onAllNodesWithContentDescription("SwipeB.png")
                    .fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.onNodeWithContentDescription("SwipeB.png").performClick()
            composeRule.waitUntil(timeoutMillis = 5000) {
                composeRule.onAllNodesWithText("SwipeB.png").fetchSemanticsNodes().isNotEmpty()
            }
            // Swipe left on the photo: the pager must move to the next (older) image.
            composeRule.onNodeWithContentDescription("SwipeB.png")
                .performTouchInput { swipeLeft() }
            composeRule.waitUntil(timeoutMillis = 5000) {
                composeRule.onAllNodesWithText("SwipeA.png").fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.onNodeWithText("SwipeA.png").assertIsDisplayed()
        } finally {
            resolver.delete(uriA, null, null)
            resolver.delete(uriB, null, null)
        }
    }

    @Test
    fun statusFilterChips() {
        val resolver = InstrumentationRegistry.getInstrumentation().targetContext.contentResolver
        val uri = insertTestImage("FilterA.png", System.currentTimeMillis())
        try {
            composeRule.activityRule.scenario.onActivity { activity ->
                ViewModelProvider(activity)[GalleryViewModel::class.java].loadMedia()
            }
            composeRule.waitUntil(timeoutMillis = 15000) {
                composeRule.onAllNodesWithContentDescription("FilterA.png")
                    .fetchSemanticsNodes().isNotEmpty()
            }
            // Fresh image is not backed up: visible under Pending, hidden under Backed up.
            composeRule.onNodeWithText("Pending", substring = true).performClick()
            composeRule.waitUntil(timeoutMillis = 5000) {
                composeRule.onAllNodesWithContentDescription("FilterA.png")
                    .fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.onNodeWithText("Backed up", substring = true).performClick()
            composeRule.waitUntil(timeoutMillis = 5000) {
                composeRule.onAllNodesWithText("Nothing in this section")
                    .fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.onNodeWithText("All", substring = true).performClick()
            composeRule.waitUntil(timeoutMillis = 5000) {
                composeRule.onAllNodesWithContentDescription("FilterA.png")
                    .fetchSemanticsNodes().isNotEmpty()
            }
        } finally {
            resolver.delete(uri, null, null)
        }
    }

    @Test
    fun longPressSelectsPhoto() {
        val resolver = InstrumentationRegistry.getInstrumentation().targetContext.contentResolver
        val uri = insertTestImage("SelectA.png", System.currentTimeMillis())
        try {
            composeRule.activityRule.scenario.onActivity { activity ->
                ViewModelProvider(activity)[GalleryViewModel::class.java].loadMedia()
            }
            composeRule.waitUntil(timeoutMillis = 15000) {
                composeRule.onAllNodesWithContentDescription("SelectA.png")
                    .fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.onNodeWithContentDescription("SelectA.png")
                .performTouchInput { longClick() }
            composeRule.waitUntil(timeoutMillis = 5000) {
                composeRule.onAllNodesWithText("1 selected")
                    .fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.onNodeWithText("1 selected").assertIsDisplayed()
        } finally {
            resolver.delete(uri, null, null)
        }
    }

    @Test
    fun tileHeartTogglesFavoriteAndCapturesGrid() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val uri = insertTestImage("HeartTest.png", System.currentTimeMillis())
        try {
            composeRule.activityRule.scenario.onActivity { activity ->
                val vm = ViewModelProvider(activity)[GalleryViewModel::class.java]
                vm.setPrivacyScreen(false)
                vm.loadMedia()
            }
            composeRule.waitUntil(timeoutMillis = 15000) {
                composeRule.onAllNodesWithContentDescription("Add favorite").fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.onNodeWithContentDescription("Add favorite").performClick()
            composeRule.onNodeWithContentDescription("Remove favorite").assertIsDisplayed()
            // screencap to /sdcard/8cg-ui (.nomedia): a MediaStore screenshot here leaked into
            // later tests' grid and broke appStarts_showsTitleAndGrid depending on test order.
            val ua = androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().uiAutomation
            java.io.FileInputStream(ua.executeShellCommand("mkdir -p /sdcard/8cg-ui").fileDescriptor).use { it.readBytes() }
            java.io.FileInputStream(ua.executeShellCommand("touch /sdcard/8cg-ui/.nomedia").fileDescriptor).use { it.readBytes() }
            java.io.FileInputStream(ua.executeShellCommand("screencap -p /sdcard/8cg-ui/ui-favorite-grid.png").fileDescriptor).use { it.readBytes() }
            composeRule.onNodeWithContentDescription("Remove favorite").performClick()
            composeRule.onNodeWithContentDescription("Add favorite").assertIsDisplayed()
        } finally {
            context.contentResolver.delete(uri, null, null)
        }
    }

    @Test
    fun viewModeTabShowsMonthGroupedDenseGrid() {
        val resolver = InstrumentationRegistry.getInstrumentation().targetContext.contentResolver
        val now = System.currentTimeMillis()
        val a = insertTestImage("ViewModeA.png", now)
        val b = insertTestImage("ViewModeB.png", now - 1000)
        fun shot(name: String) {
            val ua = InstrumentationRegistry.getInstrumentation().uiAutomation
            ua.executeShellCommand("mkdir -p /sdcard/8cg-ui").close()
            java.io.FileInputStream(ua.executeShellCommand("touch /sdcard/8cg-ui/.nomedia").fileDescriptor).use { it.readBytes() }
            val pfd = ua.executeShellCommand("screencap -p /sdcard/8cg-ui/$name")
            java.io.FileInputStream(pfd.fileDescriptor).use { it.readBytes() }
            pfd.close()
        }
        try {
            composeRule.activityRule.scenario.onActivity { activity ->
                ViewModelProvider(activity)[GalleryViewModel::class.java].loadMedia()
            }
            Thread.sleep(3000)
            shot("ui-view-mode-start.png")
            composeRule.waitUntil(timeoutMillis = 15000) {
                composeRule.onAllNodesWithText("View").fetchSemanticsNodes().isNotEmpty()
            }
            shot("ui-view-mode-before-click.png")
            composeRule.onNodeWithText("View").performClick()
            Thread.sleep(1500)
            shot("ui-view-mode-after-click.png")
            composeRule.waitUntil(timeoutMillis = 10000) {
                composeRule.onAllNodesWithText("This month").fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.waitUntil(timeoutMillis = 15000) {
                composeRule.onAllNodesWithContentDescription("ViewModeA.png").fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.onNodeWithText("Collection").assertIsDisplayed()
            Thread.sleep(1500)
            shot("ui-view-mode.png")
        } finally {
            resolver.delete(a, null, null)
            resolver.delete(b, null, null)
        }
    }

    @Test
    fun viewModeSliderShowsDateBubble() {
        val resolver = InstrumentationRegistry.getInstrumentation().targetContext.contentResolver
        val now = System.currentTimeMillis()
        val uris = (0 until 14).map { insertTestImage("SliderImg$it.png", now - it * 1000L) }
        fun shot(name: String) {
            val ua = InstrumentationRegistry.getInstrumentation().uiAutomation
            ua.executeShellCommand("mkdir -p /sdcard/8cg-ui").close()
            java.io.FileInputStream(ua.executeShellCommand("touch /sdcard/8cg-ui/.nomedia").fileDescriptor).use { it.readBytes() }
            val pfd = ua.executeShellCommand("screencap -p /sdcard/8cg-ui/$name")
            java.io.FileInputStream(pfd.fileDescriptor).use { it.readBytes() }
            pfd.close()
        }
        try {
            composeRule.activityRule.scenario.onActivity { activity ->
                ViewModelProvider(activity)[GalleryViewModel::class.java].loadMedia()
            }
            composeRule.waitUntil(timeoutMillis = 20000) {
                composeRule.onAllNodesWithText("View").fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.onNodeWithText("View").performClick()
            composeRule.waitUntil(timeoutMillis = 20000) {
                composeRule.onAllNodesWithTag("viewSliderTrack").fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.onNodeWithTag("viewSliderTrack").performTouchInput {
                down(androidx.compose.ui.geometry.Offset(centerX, height * 0.2f))
                moveTo(androidx.compose.ui.geometry.Offset(centerX, height * 0.5f))
            }
            composeRule.waitUntil(timeoutMillis = 10000) {
                composeRule.onAllNodesWithTag("viewSliderBubble").fetchSemanticsNodes().isNotEmpty()
            }
            Thread.sleep(800)
            shot("ui-view-slider.png")
            composeRule.onNodeWithTag("viewSliderTrack").performTouchInput { up() }
        } finally {
            uris.forEach { resolver.delete(it, null, null) }
        }
    }

    @Test
    fun tapOnPhotoTogglesFullscreen() {
        val resolver = InstrumentationRegistry.getInstrumentation().targetContext.contentResolver
        val uri = insertTestImage("FullA.png", System.currentTimeMillis())
        fun shot(name: String) {
            // screencap writes straight to /sdcard (no MediaStore row, so the other tests' grid stays clean
            // and the file survives the app uninstall that ends connectedDebugAndroidTest).
            val ua = InstrumentationRegistry.getInstrumentation().uiAutomation
            ua.executeShellCommand("mkdir -p /sdcard/8cg-ui").close()
            // .nomedia keeps the media scanner from listing the screenshots as gallery photos
            java.io.FileInputStream(ua.executeShellCommand("touch /sdcard/8cg-ui/.nomedia").fileDescriptor).use { it.readBytes() }
            val pfd = ua.executeShellCommand("screencap -p /sdcard/8cg-ui/$name")
            java.io.FileInputStream(pfd.fileDescriptor).use { it.readBytes() }
            pfd.close()
        }
        try {
            composeRule.activityRule.scenario.onActivity { activity ->
                ViewModelProvider(activity)[GalleryViewModel::class.java].loadMedia()
            }
            composeRule.waitUntil(timeoutMillis = 15000) {
                composeRule.onAllNodesWithContentDescription("FullA.png").fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.onNodeWithContentDescription("FullA.png").performClick()
            composeRule.waitUntil(timeoutMillis = 5000) {
                composeRule.onAllNodesWithContentDescription("Add favorite").fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.waitForIdle()
            shot("ui-fullscreen-0-bars.png")
            // One tap on the photo hides the top bar and the favorite row.
            composeRule.onNodeWithContentDescription("FullA.png").performClick()
            composeRule.waitUntil(timeoutMillis = 5000) {
                composeRule.onAllNodesWithContentDescription("Add favorite").fetchSemanticsNodes().isEmpty() &&
                    composeRule.onAllNodesWithContentDescription("Back").fetchSemanticsNodes().isEmpty()
            }
            Thread.sleep(1000)
            shot("ui-fullscreen-1-only-picture.png")
            // Another tap brings them back.
            composeRule.onNodeWithContentDescription("FullA.png").performClick()
            composeRule.waitUntil(timeoutMillis = 5000) {
                composeRule.onAllNodesWithContentDescription("Add favorite").fetchSemanticsNodes().isNotEmpty() &&
                    composeRule.onAllNodesWithContentDescription("Back").fetchSemanticsNodes().isNotEmpty()
            }
            Thread.sleep(1000)
            shot("ui-fullscreen-2-bars-back.png")
            // Overflow menu: top and bottom bar both carry it (the reference viewer has both).
            composeRule.onAllNodesWithContentDescription("More options")[1].performClick()
            composeRule.waitUntil(timeoutMillis = 5000) {
                composeRule.onAllNodesWithText("Rename").fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.onNodeWithText("Set as").assertIsDisplayed()
            composeRule.onNodeWithText("Info panel").assertIsDisplayed()
            Thread.sleep(500)
            shot("ui-viewer-menu-main.png")
            composeRule.onNodeWithText("Copy / Move", substring = true).performClick()
            composeRule.waitUntil(timeoutMillis = 5000) {
                composeRule.onAllNodesWithText("Copy to...").fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.onNodeWithText("Move to...").assertIsDisplayed()
            Thread.sleep(500)
            shot("ui-viewer-menu-copy.png")
        } finally {
            resolver.delete(uri, null, null)
        }
    }

    private fun insertTestImage(displayName: String, dateTakenMs: Long): Uri {
        val resolver = InstrumentationRegistry.getInstrumentation().targetContext.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, displayName)
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            put(MediaStore.Images.Media.DATE_TAKEN, dateTakenMs)
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)!!
        resolver.openOutputStream(uri)!!.use { out ->
            val bmp = Bitmap.createBitmap(8, 8, Bitmap.Config.ARGB_8888)
            bmp.eraseColor(0xFF3366CC.toInt())
            bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        values.clear()
        values.put(MediaStore.Images.Media.IS_PENDING, 0)
        resolver.update(uri, values, null, null)
        return uri
    }

    @Test
    fun secureFolderHidesAndRestoresItem() {
        val resolver = InstrumentationRegistry.getInstrumentation().targetContext.contentResolver
        val uri = insertTestImage("SecureMe.png", System.currentTimeMillis())
        val id = android.content.ContentUris.parseId(uri)
        try {
            composeRule.activityRule.scenario.onActivity { activity ->
                ViewModelProvider(activity)[GalleryViewModel::class.java].loadMedia()
            }
            composeRule.waitUntil(timeoutMillis = 15000) {
                composeRule.onAllNodesWithContentDescription("SecureMe.png")
                    .fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.activityRule.scenario.onActivity { activity ->
                ViewModelProvider(activity)[GalleryViewModel::class.java].moveToSecure(setOf(id))
            }
            composeRule.waitUntil(timeoutMillis = 10000) {
                composeRule.onAllNodesWithContentDescription("SecureMe.png")
                    .fetchSemanticsNodes().isEmpty()
            }
            composeRule.activityRule.scenario.onActivity { activity ->
                val vm = ViewModelProvider(activity)[GalleryViewModel::class.java]
                assert(vm.secureItems.value.any { it.id == id })
                vm.removeFromSecure(setOf(id))
            }
            composeRule.waitUntil(timeoutMillis = 10000) {
                composeRule.onAllNodesWithContentDescription("SecureMe.png")
                    .fetchSemanticsNodes().isNotEmpty()
            }
        } finally {
            resolver.delete(uri, null, null)
        }
    }

    @Test
    fun mapFindsPhotoWithGpsExif() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, "GeoPhoto.jpg")
            put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
            put(MediaStore.Images.Media.DATE_TAKEN, System.currentTimeMillis())
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)!!
        resolver.openOutputStream(uri)!!.use { out ->
            val bmp = android.graphics.Bitmap.createBitmap(8, 8, android.graphics.Bitmap.Config.ARGB_8888)
            bmp.compress(android.graphics.Bitmap.CompressFormat.JPEG, 90, out)
        }
        // Write GPS EXIF (Vienna) into the file itself.
        resolver.openFileDescriptor(uri, "rw")!!.use { pfd ->
            val exif = androidx.exifinterface.media.ExifInterface(pfd.fileDescriptor)
            exif.setLatLong(48.2082, 16.3738)
            exif.saveAttributes()
        }
        values.clear()
        values.put(MediaStore.Images.Media.IS_PENDING, 0)
        resolver.update(uri, values, null, null)
        val id = android.content.ContentUris.parseId(uri)
        try {
            composeRule.activityRule.scenario.onActivity { activity ->
                ViewModelProvider(activity)[GalleryViewModel::class.java].loadMedia()
            }
            composeRule.waitUntil(timeoutMillis = 15000) {
                composeRule.onAllNodesWithContentDescription("GeoPhoto.jpg")
                    .fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.activityRule.scenario.onActivity { activity ->
                ViewModelProvider(activity)[GalleryViewModel::class.java].scanGeo()
            }
            composeRule.waitUntil(timeoutMillis = 20000) {
                var found = false
                composeRule.activityRule.scenario.onActivity { activity ->
                    val vm = ViewModelProvider(activity)[GalleryViewModel::class.java]
                    found = vm.geoPoints.value.any { it.mediaStoreId == id }
                }
                found
            }
        } finally {
            resolver.delete(uri, null, null)
        }
    }

    @Test
    fun viewerCloseRestoresGridPosition() {
        val resolver = InstrumentationRegistry.getInstrumentation().targetContext.contentResolver
        val prefs = InstrumentationRegistry.getInstrumentation().targetContext
            .getSharedPreferences("settings", android.content.Context.MODE_PRIVATE)
        val now = System.currentTimeMillis()
        // Same-second inserts can tie on DATE_ADDED, so do not assume Anchor00
        // is the first cell: pick whichever anchor item is visible after scrolling.
        val uris = (0 until 40).map { i ->
            insertTestImage("Anchor%02d.png".format(i), now - i * 60_000L)
        }
        try {
            composeRule.activityRule.scenario.onActivity { activity ->
                ViewModelProvider(activity)[GalleryViewModel::class.java].loadMedia()
            }
            val anchorMatcher = hasContentDescription("Anchor", substring = true)
            composeRule.waitUntil(timeoutMillis = 15000) {
                composeRule.onAllNodes(anchorMatcher).fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.onNodeWithTag("mediaGrid").performScrollToIndex(30)
            composeRule.waitForIdle()
            val target = composeRule.onAllNodes(anchorMatcher).fetchSemanticsNodes()
                .mapNotNull {
                    it.config.getOrNull(androidx.compose.ui.semantics.SemanticsProperties.ContentDescription)
                        ?.firstOrNull()
                }
                .first { it.startsWith("Anchor") && it.endsWith(".png") }
            val targetIndex = target.removePrefix("Anchor").removeSuffix(".png").toInt()
            val targetId = android.content.ContentUris.parseId(uris[targetIndex])
            // Wait until the throttled anchor save has written this position.
            composeRule.waitUntil(timeoutMillis = 10000) {
                prefs.getLong("gridAnchorId", -1L) != -1L
            }
            composeRule.onNodeWithContentDescription(target).performClick()
            composeRule.waitUntil(timeoutMillis = 5000) {
                composeRule.onAllNodesWithText(target).fetchSemanticsNodes().isNotEmpty()
            }
            // Close the viewer; the grid must come back at the same item,
            // not scrolled to the top.
            androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().runOnMainSync {
                composeRule.activity.onBackPressedDispatcher.onBackPressed()
            }
            composeRule.waitUntil(timeoutMillis = 10000) {
                composeRule.onAllNodesWithContentDescription(target)
                    .fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.onNodeWithContentDescription(target).assertIsDisplayed()
        } finally {
            uris.forEach { resolver.delete(it, null, null) }
        }
    }

    @Test
    fun viewerOpensVideoItemWithoutCrashing() {
        val resolver = InstrumentationRegistry.getInstrumentation().targetContext.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, "test-video-8cg.mp4")
            put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
            put(MediaStore.Video.Media.DATE_TAKEN, System.currentTimeMillis())
            put(MediaStore.Video.Media.DURATION, 1000L)
            put(MediaStore.Video.Media.IS_PENDING, 1)
        }
        val uri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)!!
        resolver.openOutputStream(uri)!!.use { out ->
            // Dummy payload: ExoPlayer must reject it and the viewer must show
            // its error state instead of crashing on a black screen.
            out.write(byteArrayOf(0, 0, 0, 24, 0x66, 0x74, 0x79, 0x70))
        }
        values.clear()
        values.put(MediaStore.Video.Media.IS_PENDING, 0)
        resolver.update(uri, values, null, null)
        try {
            composeRule.activityRule.scenario.onActivity { activity ->
                ViewModelProvider(activity)[GalleryViewModel::class.java].loadMedia()
            }
            composeRule.waitUntil(timeoutMillis = 15000) {
                composeRule.onAllNodesWithContentDescription("test-video-8cg.mp4")
                    .fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.onNodeWithContentDescription("test-video-8cg.mp4").performClick()
            composeRule.waitUntil(timeoutMillis = 20000) {
                val hasPlayer =
                    composeRule.onAllNodesWithContentDescription("Mute").fetchSemanticsNodes().isNotEmpty() ||
                    composeRule.onAllNodesWithContentDescription("Unmute").fetchSemanticsNodes().isNotEmpty()
                val hasError =
                    composeRule.onAllNodesWithText("can't be played", substring = true)
                        .fetchSemanticsNodes().isNotEmpty()
                hasPlayer || hasError
            }
        } finally {
            resolver.delete(uri, null, null)
        }
    }

    @Test
    fun gridScrollsWith41kSyntheticItems() {
        val vm = ViewModelProvider(composeRule.activity)[GalleryViewModel::class.java]
        composeRule.waitUntil(timeoutMillis = 20000) { !vm.loading.value }
        composeRule.runOnIdle { vm.loadSyntheticForTest(41_052) }
        composeRule.waitUntil(timeoutMillis = 20000) { vm.items.value.size == 41_052 }
        composeRule.onNodeWithTag("mediaGrid").assertIsDisplayed()
        composeRule.onNodeWithTag("mediaGrid").performScrollToIndex(41_000)
        composeRule.waitForIdle()
    }

    @Test
    fun sliderDragAcross41kItemsDoesNotCrash() {
        val vm = ViewModelProvider(composeRule.activity)[GalleryViewModel::class.java]
        composeRule.waitUntil(timeoutMillis = 20000) { !vm.loading.value }
        composeRule.runOnIdle { vm.loadSyntheticForTest(41_052) }
        composeRule.waitUntil(timeoutMillis = 20000) { vm.items.value.size == 41_052 }
        val strip = composeRule.onNodeWithTag("fastScrollStrip")
        strip.assertIsDisplayed()
        // Scrub the whole library like a user dragging the slider: any
        // exception in the drag -> scrollToItem -> relayout path fails here.
        strip.performTouchInput {
            down(centerRight.copy(y = top + 10))
            var y = top + 10
            while (y < bottom - 10) {
                y += 120
                moveTo(centerRight.copy(y = y.coerceAtMost(bottom - 10)), delayMillis = 16)
            }
            up()
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("mediaGrid").assertIsDisplayed()
        strip.performTouchInput {
            down(centerRight.copy(y = bottom - 10))
            var y = bottom - 10
            while (y > top + 10) {
                y -= 240
                moveTo(centerRight.copy(y = y.coerceAtLeast(top + 10)), delayMillis = 16)
            }
            up()
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("mediaGrid").assertIsDisplayed()
    }
}
