package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.assets.BundledCatalogLoader
import com.example.data.local.AppDao
import com.example.data.local.AppDatabase
import com.example.data.local.BookProgressEntity
import com.example.data.local.CachedExecutionEntity
import com.example.data.local.CachedVideoEntity
import com.example.data.local.LessonProgressEntity
import com.example.data.local.PreferencesManager
import com.example.data.local.RustlingsProgressEntity
import com.example.data.local.VideoPlaybackEntity
import com.example.data.network.BatteryMonitor
import com.example.data.network.BatteryState
import com.example.data.network.NetworkMonitor
import com.example.data.network.RustPlaygroundClient
import com.example.data.repository.LearningRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class BundledCatalogAndDataLayerTest {

    private lateinit var context: Context
    private lateinit var db: AppDatabase
    private lateinit var dao: AppDao

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        dao = db.appDao()
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `bundled catalog loader loads lessons, books, rustlings, and SVG assets`() = runBlocking {
        val loader = BundledCatalogLoader(context)
        val course = loader.loadCourseCatalog()
        val fullBook = loader.loadFullBook()
        val condensedBook = loader.loadCondensedBook()
        val rustlings = loader.loadRustlingsManifest()

        assertTrue(course.lessons.size >= 50)
        assertTrue(course.modules.isNotEmpty())
        assertTrue(fullBook.sumOf { it.chapters.size } >= 80)
        assertTrue(condensedBook.sumOf { it.chapters.size } >= 10)
        assertTrue(rustlings.sumOf { it.exercises.size } >= 80)

        val ch1 = loader.readBookMarkdown("ch01-02-hello-world")
        assertTrue(ch1.contains("Hello, World"))

        val svg = loader.readBookSvgText("img/trpl04-01.svg")
        assertNotNull(svg)
        assertTrue(svg!!.contains("<svg"))
    }

    @Test
    fun `room dao supports search filtering and video playback resume`() = runBlocking {
        dao.upsertCachedVideo(
            CachedVideoEntity(
                lessonPosition = 1,
                youtubeId = "abc1",
                title = "Rust Ownership & Borrowing",
                authorName = "Francesco Ciulla",
                thumbnailUrl = "https://example.com/1.jpg",
                summaryText = "Learn move semantics",
                status = "READY",
                progressPercent = 100,
            )
        )
        dao.upsertCachedVideo(
            CachedVideoEntity(
                lessonPosition = 2,
                youtubeId = "abc2",
                title = "Async Tokio Streams",
                authorName = "Francesco Ciulla",
                thumbnailUrl = "https://example.com/2.jpg",
                summaryText = "Concurrency in Rust",
                status = "READY",
                progressPercent = 100,
            )
        )

        val ownershipHits = dao.searchCachedVideos("Ownership").first()
        assertEquals(1, ownershipHits.size)
        assertEquals(1, ownershipHits.first().lessonPosition)

        val allHits = dao.searchCachedVideos("").first()
        assertEquals(2, allHits.size)

        dao.upsertVideoPlayback(
            VideoPlaybackEntity(
                lessonPosition = 1,
                positionMs = 45_000L,
                durationMs = 120_000L,
                completed = false,
            )
        )
        dao.updateCachedVideoPlayback(position = 1, positionMs = 45_000L, durationMs = 120_000L)

        val pb = dao.getVideoPlayback(1)
        assertNotNull(pb)
        assertEquals(45_000L, pb!!.positionMs)
        assertFalse(pb.completed)

        val updatedCached = dao.getCachedVideo(1)
        assertEquals(45_000L, updatedCached?.lastPositionMs)
        assertEquals(120_000L, updatedCached?.durationMs)
    }

    @Test
    fun `room dao clears progress cleanly`() = runBlocking {
        dao.upsertLessonProgress(LessonProgressEntity(position = 1, taskDone = true, completed = true, completedAt = 1000L))
        dao.upsertBookProgress(BookProgressEntity(slug = "01-01-installation", readAt = 1000L))
        dao.upsertRustlingsProgress(RustlingsProgressEntity(slug = "00_intro-intro1", moduleDir = "00_intro", doneAt = 1000L))

        assertEquals(1, dao.observeLessonProgress().first().size)
        assertEquals(1, dao.observeBookProgress().first().size)
        assertEquals(1, dao.observeRustlingsProgress().first().size)

        dao.clearLessonProgress()
        dao.clearBookProgress()
        dao.clearRustlingsProgress()

        assertTrue(dao.observeLessonProgress().first().isEmpty())
        assertTrue(dao.observeBookProgress().first().isEmpty())
        assertTrue(dao.observeRustlingsProgress().first().isEmpty())
    }

    @Test
    fun `battery state pauses background sync when low or in system power saver`() {
        assertTrue(BatteryState(levelPercent = 15, isCharging = false, isLowBattery = true).shouldPauseBackgroundSync)
        assertTrue(BatteryState(levelPercent = 80, isCharging = false, isSystemPowerSaver = true).shouldPauseBackgroundSync)
        assertFalse(BatteryState(levelPercent = 80, isCharging = false, isLowBattery = false).shouldPauseBackgroundSync)
    }

    @Test
    fun `repository blocks sync and playground network when offlineOnlyMode or low battery`() = runBlocking {
        val prefs = PreferencesManager(context)
        prefs.setOfflineOnlyMode(false)
        prefs.setBatterySaverEnabled(true)

        val networkMonitor = NetworkMonitor(context)
        val batteryMonitor = BatteryMonitor(context)
        val repo = LearningRepository(
            context = context,
            dao = dao,
            loader = BundledCatalogLoader(context),
            prefs = prefs,
            playground = RustPlaygroundClient(context, networkMonitor),
            networkMonitor = networkMonitor,
            batteryMonitor = batteryMonitor,
        )

        // Enable offline-only mode
        repo.setOfflineOnlyMode(true)
        assertTrue(repo.isOfflineOnlyNow())
        assertFalse(repo.enqueueBatchOfflineDownload())
        assertFalse(repo.enqueueMetadataRefresh())
        assertFalse(repo.enqueueLessonOfflineDownload(1))

        val offlineRun = repo.runPlaygroundCode("fn main() {}", "stable", "debug", "2021")
        assertTrue(offlineRun.offlineError)
        assertTrue(offlineRun.stderr.contains("Offline-only mode", ignoreCase = true))

        // Cached execution should still succeed in offline-only mode
        val code = "fn main() { println!(\"cached\"); }"
        val hash = java.security.MessageDigest.getInstance("SHA-256")
            .digest("free|stable|debug|2021|$code".toByteArray())
            .joinToString("") { "%02x".format(it) }
        dao.upsertCachedExecution(CachedExecutionEntity(codeHash = hash, success = true, stdout = "cached", stderr = ""))
        val cachedRun = repo.runPlaygroundCode(code, "stable", "debug", "2021")
        assertFalse(cachedRun.offlineError)
        assertTrue(cachedRun.success)
        assertEquals("cached", cachedRun.stdout)

        // Disable offline-only mode and simulate low battery via sticky intent
        repo.setOfflineOnlyMode(false)
        val batteryIntent = android.content.Intent(android.content.Intent.ACTION_BATTERY_CHANGED).apply {
            putExtra(android.os.BatteryManager.EXTRA_LEVEL, 12)
            putExtra(android.os.BatteryManager.EXTRA_SCALE, 100)
            putExtra(android.os.BatteryManager.EXTRA_STATUS, android.os.BatteryManager.BATTERY_STATUS_DISCHARGING)
        }
        Shadows.shadowOf(context.applicationContext as android.app.Application)
        context.sendStickyBroadcast(batteryIntent)
        batteryMonitor.refreshNow()

        assertTrue(repo.shouldPauseSyncForBatteryNow())
        assertFalse(repo.enqueueBatchOfflineDownload())
    }
}
