package com.example.data.repository

import android.content.Context
import android.graphics.Bitmap
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.example.data.assets.BundledCatalogLoader
import com.example.data.local.AppDao
import com.example.data.local.BookProgressEntity
import com.example.data.local.CachedExecutionEntity
import com.example.data.local.CachedSnippetEntity
import com.example.data.local.CachedVideoEntity
import com.example.data.local.CodeDraftEntity
import com.example.data.local.LessonProgressEntity
import com.example.data.local.LocalVideoEntity
import com.example.data.local.PreferencesManager
import com.example.data.local.RustlingsProgressEntity
import com.example.data.local.UserPrefs
import com.example.data.local.VideoPlaybackEntity
import com.example.data.model.ChallengeRunResult
import com.example.data.model.CondensedModule
import com.example.data.model.CourseCatalog
import com.example.data.model.FullModule
import com.example.data.model.RunResult
import com.example.data.model.RustlingsMode
import com.example.data.model.RustlingsModule
import com.example.data.model.RustlingsRunResult
import com.example.data.model.StreakCalculator
import com.example.data.model.StreakSummary
import com.example.data.network.BatteryMonitor
import com.example.data.network.BatteryState
import com.example.data.network.NetworkMonitor
import com.example.data.network.RustPlaygroundClient
import com.example.workers.VideoDownloadWorker
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

data class OfflinePackProgress(
    val running: Boolean = false,
    val completed: Int = 0,
    val total: Int = 0,
    val message: String = "",
)

class LearningRepository(
    private val context: Context,
    private val dao: AppDao,
    private val loader: BundledCatalogLoader,
    private val prefs: PreferencesManager,
    private val playground: RustPlaygroundClient,
    private val networkMonitor: NetworkMonitor,
    private val batteryMonitor: BatteryMonitor,
) {
    private val workManager: WorkManager by lazy { WorkManager.getInstance(context) }

    val isDeviceOnline: StateFlow<Boolean> = networkMonitor.isOnline
    val userPrefs: Flow<UserPrefs> = prefs.prefsFlow
    val effectiveIsOnline: Flow<Boolean> = combine(networkMonitor.isOnline, prefs.prefsFlow) { online, p ->
        online && !p.offlineOnlyMode
    }
    val batteryState: StateFlow<BatteryState> = batteryMonitor.batteryState
    val isSyncPausedForBattery: Flow<Boolean> = combine(batteryMonitor.batteryState, prefs.prefsFlow) { b, p ->
        p.batterySaverEnabled && b.shouldPauseBackgroundSync
    }
    val lessonProgressMap: Flow<Map<Int, LessonProgressEntity>> =
        dao.observeLessonProgress().map { list -> list.associateBy { it.position } }
    val readBookSlugs: Flow<Set<String>> =
        dao.observeBookProgress().map { list -> list.map { it.slug }.toSet() }
    val bookProgressList: Flow<List<BookProgressEntity>> = dao.observeBookProgress()
    val doneRustlingsSlugs: Flow<Set<String>> =
        dao.observeRustlingsProgress().map { list -> list.map { it.slug }.toSet() }
    val rustlingsProgressList: Flow<List<RustlingsProgressEntity>> = dao.observeRustlingsProgress()
    val localVideosMap: Flow<Map<Int, LocalVideoEntity>> =
        dao.observeLocalVideos().map { list -> list.associateBy { it.lessonPosition } }
    val cachedVideosMap: Flow<Map<Int, CachedVideoEntity>> =
        dao.observeCachedVideos().map { list -> list.associateBy { it.lessonPosition } }
    val videoPlaybackMap: Flow<Map<Int, VideoPlaybackEntity>> =
        dao.observeVideoPlaybackProgress().map { list -> list.associateBy { it.lessonPosition } }
    val cachedSnippetCount: Flow<Int> = dao.observeCachedSnippetCount()
    val downloadWorkInfos: Flow<List<WorkInfo>> =
        workManager.getWorkInfosByTagFlow(VideoDownloadWorker.TAG_OFFLINE_SYNC)
    val metadataRefreshWorkInfos: Flow<List<WorkInfo>> =
        workManager.getWorkInfosByTagFlow(VideoDownloadWorker.TAG_METADATA_REFRESH)

    fun searchCachedVideos(query: String): Flow<List<CachedVideoEntity>> =
        dao.searchCachedVideos(query)

    val streakSummary: Flow<StreakSummary> = combine(
        dao.observeLessonProgress(),
        dao.observeBookProgress(),
        dao.observeRustlingsProgress(),
    ) { lessons, book, rustlings ->
        val timestamps = buildList {
            lessons.filter { it.completed && it.completedAt != null }.forEach { add(it.completedAt!!) }
            book.forEach { add(it.readAt) }
            rustlings.forEach { add(it.doneAt) }
        }
        StreakCalculator.compute(timestamps)
    }

    fun dao(): AppDao = dao
    fun playgroundClient(): RustPlaygroundClient = playground
    fun catalogLoader(): BundledCatalogLoader = loader
    fun batteryMonitor(): BatteryMonitor = batteryMonitor

    suspend fun getCourseCatalog(): CourseCatalog = loader.loadCourseCatalog()
    suspend fun getCondensedBook(): List<CondensedModule> = loader.loadCondensedBook()
    suspend fun getFullBook(): List<FullModule> = loader.loadFullBook()
    suspend fun getRustlingsManifest(): List<RustlingsModule> = loader.loadRustlingsManifest()

    suspend fun readBookMarkdown(fileBase: String): String = loader.readBookMarkdown(fileBase)
    suspend fun readRustlingsSource(dir: String, file: String): String =
        loader.readRustlingsExerciseSource(dir, file)
    suspend fun readModuleReadme(dir: String): String = loader.readModuleReadme(dir)
    suspend fun loadBookBitmap(src: String): Bitmap? = loader.loadBookImageBitmap(src)
    suspend fun readBookSvgText(src: String): String? = loader.readBookSvgText(src)

    suspend fun setDarkMode(enabled: Boolean) = prefs.setDarkMode(enabled)
    suspend fun setBookEdition(edition: String) = prefs.setBookEdition(edition)
    suspend fun setPlaygroundChannel(channel: String) = prefs.setPlaygroundChannel(channel)
    suspend fun setPlaygroundMode(mode: String) = prefs.setPlaygroundMode(mode)
    suspend fun setPlaygroundEdition(edition: String) = prefs.setPlaygroundEdition(edition)
    suspend fun setLastLesson(position: Int) = prefs.setLastLesson(position)
    suspend fun setLastBookSlug(slug: String) = prefs.setLastBookSlug(slug)
    suspend fun setLastRustlingsSlug(slug: String) = prefs.setLastRustlingsSlug(slug)
    suspend fun setOnboardingCompleted(completed: Boolean) = prefs.setOnboardingCompleted(completed)

    suspend fun setOfflineOnlyMode(enabled: Boolean) {
        prefs.setOfflineOnlyMode(enabled)
        if (enabled) {
            cancelAllOfflineDownloads()
        }
    }

    suspend fun setBatterySaverEnabled(enabled: Boolean) {
        prefs.setBatterySaverEnabled(enabled)
        if (enabled && batteryMonitor.refreshNow().shouldPauseBackgroundSync) {
            cancelAllOfflineDownloads()
        }
    }

    suspend fun setSyncOnWifiOnly(enabled: Boolean) {
        prefs.setSyncOnWifiOnly(enabled)
    }

    suspend fun shouldPauseSyncForBatteryNow(): Boolean {
        val currentPrefs = prefs.prefsFlow.first()
        val battery = batteryMonitor.refreshNow()
        return currentPrefs.batterySaverEnabled && battery.shouldPauseBackgroundSync
    }

    suspend fun isOfflineOnlyNow(): Boolean {
        return prefs.prefsFlow.first().offlineOnlyMode
    }

    suspend fun toggleLessonTask(position: Int) {
        val current = dao.getLessonProgress(position) ?: LessonProgressEntity(position = position)
        dao.upsertLessonProgress(
            current.copy(
                taskDone = !current.taskDone,
                updatedAt = System.currentTimeMillis(),
            )
        )
    }

    suspend fun markChallengePassed(position: Int) {
        val current = dao.getLessonProgress(position) ?: LessonProgressEntity(position = position)
        dao.upsertLessonProgress(
            current.copy(
                challengePassed = true,
                updatedAt = System.currentTimeMillis(),
            )
        )
    }

    suspend fun completeLesson(
        position: Int,
        understanding: Int,
        confidence: Int,
        confusion: String?,
    ) {
        val now = System.currentTimeMillis()
        val current = dao.getLessonProgress(position) ?: LessonProgressEntity(position = position)
        dao.upsertLessonProgress(
            current.copy(
                completed = true,
                completedAt = current.completedAt ?: now,
                understanding = understanding,
                confidence = confidence,
                confusion = confusion?.trim()?.takeIf { it.isNotEmpty() },
                updatedAt = now,
            )
        )
    }

    suspend fun uncompleteLesson(position: Int) {
        val current = dao.getLessonProgress(position) ?: return
        dao.upsertLessonProgress(
            current.copy(
                completed = false,
                completedAt = null,
                updatedAt = System.currentTimeMillis(),
            )
        )
    }

    suspend fun setBookChapterRead(slug: String, read: Boolean) {
        if (read) {
            dao.upsertBookProgress(BookProgressEntity(slug = slug, readAt = System.currentTimeMillis()))
        } else {
            dao.deleteBookProgress(slug)
        }
    }

    suspend fun setRustlingsDone(slug: String, moduleDir: String, done: Boolean) {
        if (done) {
            dao.upsertRustlingsProgress(
                RustlingsProgressEntity(
                    slug = slug,
                    moduleDir = moduleDir,
                    doneAt = System.currentTimeMillis(),
                )
            )
        } else {
            dao.deleteRustlingsProgress(slug)
        }
    }

    suspend fun getDraft(key: String): String? = dao.getCodeDraft(key)?.code

    suspend fun saveDraft(key: String, code: String) {
        dao.upsertCodeDraft(CodeDraftEntity(draftKey = key, code = code, updatedAt = System.currentTimeMillis()))
    }

    suspend fun deleteDraft(key: String) = dao.deleteCodeDraft(key)

    suspend fun attachLocalVideo(position: Int, uriString: String, displayName: String) {
        dao.upsertLocalVideo(
            LocalVideoEntity(
                lessonPosition = position,
                uriString = uriString,
                displayName = displayName,
                attachedAt = System.currentTimeMillis(),
            )
        )
    }

    suspend fun removeLocalVideo(position: Int) = dao.deleteLocalVideo(position)

    suspend fun saveVideoPlaybackProgress(
        position: Int,
        positionMs: Long,
        durationMs: Long,
        completed: Boolean = false,
    ) {
        val safePos = positionMs.coerceAtLeast(0L)
        val safeDur = durationMs.coerceAtLeast(0L)
        val isCompleted = completed || (safeDur > 0L && safePos >= safeDur - 2000L)
        val now = System.currentTimeMillis()
        dao.upsertVideoPlayback(
            VideoPlaybackEntity(
                lessonPosition = position,
                positionMs = if (isCompleted && safeDur > 0L) safeDur else safePos,
                durationMs = safeDur,
                completed = isCompleted,
                updatedAt = now,
            )
        )
        dao.updateCachedVideoPlayback(
            position = position,
            positionMs = if (isCompleted && safeDur > 0L) safeDur else safePos,
            durationMs = safeDur,
            updatedAt = now,
        )
    }

    private fun buildSyncConstraints(
        batterySaverEnabled: Boolean,
        syncOnWifiOnly: Boolean,
    ): Constraints {
        return Constraints.Builder()
            .setRequiredNetworkType(if (syncOnWifiOnly) NetworkType.UNMETERED else NetworkType.CONNECTED)
            .setRequiresBatteryNotLow(batterySaverEnabled)
            .build()
    }

    suspend fun enqueueMetadataRefresh(): Boolean {
        val currentPrefs = prefs.prefsFlow.first()
        if (currentPrefs.offlineOnlyMode) return false
        if (currentPrefs.batterySaverEnabled && batteryMonitor.refreshNow().shouldPauseBackgroundSync) {
            cancelAllOfflineDownloads()
            return false
        }
        val constraints = buildSyncConstraints(
            batterySaverEnabled = currentPrefs.batterySaverEnabled,
            syncOnWifiOnly = currentPrefs.syncOnWifiOnly,
        )
        val data = Data.Builder()
            .putBoolean(VideoDownloadWorker.KEY_REFRESH_METADATA_ONLY, true)
            .build()
        val request = OneTimeWorkRequestBuilder<VideoDownloadWorker>()
            .setConstraints(constraints)
            .setInputData(data)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 10, TimeUnit.SECONDS)
            .addTag(VideoDownloadWorker.TAG_OFFLINE_SYNC)
            .addTag(VideoDownloadWorker.TAG_METADATA_REFRESH)
            .build()
        workManager.enqueueUniqueWork(
            "offline_metadata_refresh",
            ExistingWorkPolicy.REPLACE,
            request,
        )
        return true
    }

    suspend fun enqueueLessonOfflineDownload(position: Int, directVideoUrl: String? = null): Boolean {
        val currentPrefs = prefs.prefsFlow.first()
        if (currentPrefs.offlineOnlyMode) return false
        if (currentPrefs.batterySaverEnabled && batteryMonitor.refreshNow().shouldPauseBackgroundSync) {
            cancelAllOfflineDownloads()
            return false
        }
        val constraints = buildSyncConstraints(
            batterySaverEnabled = currentPrefs.batterySaverEnabled,
            syncOnWifiOnly = currentPrefs.syncOnWifiOnly,
        )
        val data = Data.Builder()
            .putBoolean(VideoDownloadWorker.KEY_BATCH_ALL, false)
            .putInt(VideoDownloadWorker.KEY_LESSON_POSITION, position)
            .apply {
                if (!directVideoUrl.isNullOrBlank()) {
                    putString(VideoDownloadWorker.KEY_DIRECT_VIDEO_URL, directVideoUrl.trim())
                }
            }
            .build()
        val request = OneTimeWorkRequestBuilder<VideoDownloadWorker>()
            .setConstraints(constraints)
            .setInputData(data)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 10, TimeUnit.SECONDS)
            .addTag(VideoDownloadWorker.TAG_OFFLINE_SYNC)
            .build()
        workManager.enqueueUniqueWork(
            "lesson_offline_dl_$position",
            ExistingWorkPolicy.REPLACE,
            request,
        )
        return true
    }

    suspend fun enqueueBatchOfflineDownload(): Boolean {
        val currentPrefs = prefs.prefsFlow.first()
        if (currentPrefs.offlineOnlyMode) return false
        if (currentPrefs.batterySaverEnabled && batteryMonitor.refreshNow().shouldPauseBackgroundSync) {
            cancelAllOfflineDownloads()
            return false
        }
        val constraints = buildSyncConstraints(
            batterySaverEnabled = currentPrefs.batterySaverEnabled,
            syncOnWifiOnly = currentPrefs.syncOnWifiOnly,
        )
        val data = Data.Builder()
            .putBoolean(VideoDownloadWorker.KEY_BATCH_ALL, true)
            .build()
        val request = OneTimeWorkRequestBuilder<VideoDownloadWorker>()
            .setConstraints(constraints)
            .setInputData(data)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15, TimeUnit.SECONDS)
            .addTag(VideoDownloadWorker.TAG_OFFLINE_SYNC)
            .build()
        workManager.enqueueUniqueWork(
            "batch_offline_study_pack",
            ExistingWorkPolicy.KEEP,
            request,
        )
        return true
    }

    fun cancelAllOfflineDownloads() {
        workManager.cancelAllWorkByTag(VideoDownloadWorker.TAG_OFFLINE_SYNC)
    }

    suspend fun deleteCachedVideo(position: Int) {
        val mediaDir = File(context.filesDir, "offline_media")
        File(mediaDir, "thumb_$position.jpg").delete()
        File(mediaDir, "lesson_$position.mp4").delete()
        dao.deleteCachedVideo(position)
    }

    suspend fun clearAllCachedVideos() {
        File(context.filesDir, "offline_media").deleteRecursively()
        dao.clearCachedVideos()
    }

    suspend fun runPlaygroundCode(
        code: String,
        channel: String,
        mode: String,
        edition: String = "2021",
    ): RunResult {
        val hash = sha256("free|$channel|$mode|$edition|$code")
        val cached = dao.getCachedExecution(hash)
        if (isOfflineOnlyNow()) {
            return cached?.let {
                RunResult(
                    success = it.success,
                    stdout = it.stdout,
                    stderr = buildString {
                        if (it.stderr.isNotBlank()) appendLine(it.stderr)
                        append("[Offline-only mode: cached output]")
                    }.trim(),
                    offlineError = false,
                )
            } ?: RunResult(
                success = false,
                stdout = "",
                stderr = "Offline-only mode is active in Settings.",
                offlineError = true,
            )
        }
        val res = playground.runFree(code, channel, mode, edition)
        if (!res.offlineError) {
            dao.upsertCachedExecution(
                CachedExecutionEntity(
                    codeHash = hash,
                    success = res.success,
                    stdout = res.stdout,
                    stderr = res.stderr,
                )
            )
            return res
        }
        return if (cached != null) {
            RunResult(
                success = cached.success,
                stdout = cached.stdout,
                stderr = buildString {
                    if (cached.stderr.isNotBlank()) appendLine(cached.stderr)
                    append("[Cached offline output from previous run]")
                }.trim(),
                offlineError = false,
            )
        } else {
            res
        }
    }

    suspend fun runChallengeCode(code: String, harness: String, expected: String): ChallengeRunResult {
        val hash = sha256("challenge|$code|$harness")
        val cached = dao.getCachedExecution(hash)
        if (isOfflineOnlyNow()) {
            return cached?.let {
                val passed = it.success && it.stdout.trim() == expected.trim()
                ChallengeRunResult(
                    passed = passed,
                    compiled = it.success,
                    stdout = it.stdout,
                    stderr = buildString {
                        if (it.stderr.isNotBlank()) appendLine(it.stderr)
                        append("[Offline-only mode: cached output]")
                    }.trim(),
                    expected = expected,
                    offlineError = false,
                )
            } ?: ChallengeRunResult(
                passed = false,
                compiled = false,
                stdout = "",
                stderr = "Offline-only mode is active in Settings.",
                expected = expected,
                offlineError = true,
            )
        }
        val res = playground.runChallenge(code, harness, expected)
        if (!res.offlineError) {
            dao.upsertCachedExecution(
                CachedExecutionEntity(
                    codeHash = hash,
                    success = res.passed,
                    stdout = res.stdout,
                    stderr = res.stderr,
                )
            )
            return res
        }
        return if (cached != null) {
            val passed = cached.success && cached.stdout.trim() == expected.trim()
            ChallengeRunResult(
                passed = passed,
                compiled = cached.success,
                stdout = cached.stdout,
                stderr = buildString {
                    if (cached.stderr.isNotBlank()) appendLine(cached.stderr)
                    append("[Cached offline output from previous run]")
                }.trim(),
                expected = expected,
                offlineError = false,
            )
        } else {
            res
        }
    }

    suspend fun runRustlingsCode(code: String, mode: RustlingsMode): RustlingsRunResult {
        val hash = sha256("rustlings|${mode.name}|$code")
        val cached = dao.getCachedExecution(hash)
        if (isOfflineOnlyNow()) {
            return cached?.let {
                RustlingsRunResult(
                    passed = it.success,
                    compiled = it.success,
                    stdout = it.stdout,
                    stderr = buildString {
                        if (it.stderr.isNotBlank()) appendLine(it.stderr)
                        append("[Offline-only mode: cached output]")
                    }.trim(),
                    mode = mode,
                    offlineError = false,
                )
            } ?: RustlingsRunResult(
                passed = false,
                compiled = false,
                stdout = "",
                stderr = "Offline-only mode is active in Settings.",
                mode = mode,
                offlineError = true,
            )
        }
        val res = playground.runRustlings(code, mode)
        if (!res.offlineError) {
            dao.upsertCachedExecution(
                CachedExecutionEntity(
                    codeHash = hash,
                    success = res.passed,
                    stdout = res.stdout,
                    stderr = res.stderr,
                )
            )
            return res
        }
        return if (cached != null) {
            RustlingsRunResult(
                passed = cached.success,
                compiled = cached.success,
                stdout = cached.stdout,
                stderr = buildString {
                    if (cached.stderr.isNotBlank()) appendLine(cached.stderr)
                    append("[Cached offline output from previous run]")
                }.trim(),
                mode = mode,
                offlineError = false,
            )
        } else {
            res
        }
    }

    /**
     * Fetches a book listing (`{{#rustdoc_include ...}}`), checking offline Room cache first.
     */
    suspend fun resolveBookListing(rawPath: String, suffix: String?): Result<String> {
        val cacheKey = "book_raw:$rawPath"
        val cached = dao.getCachedSnippet(cacheKey)
        val rawText = if (cached != null) {
            cached.content
        } else if (isOfflineOnlyNow()) {
            return Result.failure(IllegalStateException("Offline-only mode active"))
        } else {
            val url = "https://raw.githubusercontent.com/rust-lang/book/main/$rawPath"
            val fetched = playground.fetchRawText(url)
            if (fetched.isFailure) return fetched
            val body = fetched.getOrThrow()
            dao.upsertCachedSnippet(CachedSnippetEntity(cacheKey = cacheKey, content = body))
            body
        }
        return Result.success(extractListingSlice(rawText, suffix))
    }

    /**
     * Fetches official Rustlings solution, checking offline Room cache first.
     */
    suspend fun resolveRustlingsSolution(moduleDir: String, fileName: String): Result<String> {
        val cacheKey = "rustlings_sol:$moduleDir/$fileName"
        val cached = dao.getCachedSnippet(cacheKey)
        if (cached != null) return Result.success(cached.content)
        if (isOfflineOnlyNow()) return Result.failure(IllegalStateException("Offline-only mode active"))
        val url = "https://raw.githubusercontent.com/rust-lang/rustlings/main/solutions/$moduleDir/$fileName"
        val fetched = playground.fetchRawText(url)
        fetched.onSuccess { text ->
            dao.upsertCachedSnippet(CachedSnippetEntity(cacheKey = cacheKey, content = text))
        }
        return fetched
    }

    /**
     * Prefetches all Book listings + Rustlings solutions for 100% offline study.
     */
    suspend fun downloadOfflineStudyPack(
        onProgress: (OfflinePackProgress) -> Unit,
    ): OfflinePackProgress {
        val bookPaths = loader.collectAllIncludePaths()
        val rustlings = loader.loadRustlingsManifest()
        val existingKeys = dao.getAllCachedKeys().toHashSet()

        data class Item(val key: String, val url: String)
        val items = buildList {
            for (p in bookPaths) {
                add(Item("book_raw:$p", "https://raw.githubusercontent.com/rust-lang/book/main/$p"))
            }
            for (mod in rustlings) {
                for (ex in mod.exercises) {
                    add(
                        Item(
                            "rustlings_sol:${mod.dir}/${ex.file}",
                            "https://raw.githubusercontent.com/rust-lang/rustlings/main/solutions/${mod.dir}/${ex.file}"
                        )
                    )
                }
            }
        }

        val total = items.size
        var completed = 0
        var downloaded = 0
        for (item in items) {
            if (!existingKeys.contains(item.key)) {
                val res = playground.fetchRawText(item.url)
                res.onSuccess { text ->
                    dao.upsertCachedSnippet(CachedSnippetEntity(cacheKey = item.key, content = text))
                    downloaded++
                }
            }
            completed++
            if (completed % 10 == 0 || completed == total) {
                onProgress(
                    OfflinePackProgress(
                        running = completed < total,
                        completed = completed,
                        total = total,
                        message = if (completed < total) {
                            "Caching offline code pack ($completed / $total)..."
                        } else {
                            "Offline pack synced! ($downloaded new files cached, $total total)"
                        },
                    )
                )
            }
        }
        return OfflinePackProgress(
            running = false,
            completed = total,
            total = total,
            message = "Offline pack ready ($total listings & solutions cached)",
        )
    }

    suspend fun clearCachedSnippets() = dao.clearCachedSnippets()

    suspend fun resetAllProgress() {
        dao.clearLessonProgress()
        dao.clearBookProgress()
        dao.clearRustlingsProgress()
        dao.clearCodeDrafts()
        dao.clearVideoPlaybackProgress()
    }

    private fun extractListingSlice(raw: String, suffix: String?): String {
        var text = raw.lines()
            .filterNot { Regex("""^#( |$)""").containsMatchIn(it) }
            .joinToString("\n")

        if (!suffix.isNullOrBlank() && suffix != "here") {
            val anchorRegex = Regex("""//\s*ANCHOR:\s*${Regex.escape(suffix)}\r?\n([\s\S]*?)//\s*ANCHOR_END:\s*${Regex.escape(suffix)}""")
            val anchorMatch = anchorRegex.find(text)
            if (anchorMatch != null) {
                text = anchorMatch.groupValues[1]
            } else {
                val rangeMatch = Regex("""^(\d+)(?::(\d+))?$""").find(suffix)
                if (rangeMatch != null) {
                    val ls = text.lines()
                    val start = (rangeMatch.groupValues[1].toIntOrNull() ?: 1) - 1
                    val end = rangeMatch.groupValues[2].toIntOrNull() ?: (start + 1)
                    if (start in ls.indices) {
                        text = ls.subList(start, end.coerceAtMost(ls.size)).joinToString("\n")
                    }
                }
            }
        }
        return text.trim('\n', '\r')
    }

    private fun sha256(input: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(input.toByteArray())
        return bytes.joinToString("") { "%02x".format(it) }
    }
}
