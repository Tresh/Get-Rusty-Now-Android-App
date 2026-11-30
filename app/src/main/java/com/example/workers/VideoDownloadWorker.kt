package com.example.workers

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.example.GetRustyNowApp
import com.example.data.local.CachedSnippetEntity
import com.example.data.local.CachedVideoEntity
import com.example.data.local.LocalVideoEntity
import java.io.File

class VideoDownloadWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as GetRustyNowApp
        val repo = app.repository
        val dao = repo.dao()
        val client = repo.playgroundClient()
        val loader = repo.catalogLoader()

        val batchAll = inputData.getBoolean(KEY_BATCH_ALL, false)
        val refreshMetadataOnly = inputData.getBoolean(KEY_REFRESH_METADATA_ONLY, false)
        val lessonPosition = inputData.getInt(KEY_LESSON_POSITION, -1)
        val directVideoUrl = inputData.getString(KEY_DIRECT_VIDEO_URL)?.trim()?.takeIf { it.isNotEmpty() }

        val catalog = loader.loadCourseCatalog()
        val mediaDir = File(applicationContext.filesDir, "offline_media").apply { mkdirs() }

        if (repo.isOfflineOnlyNow()) {
            return Result.success(workDataOf(KEY_PAUSED_BATTERY to false))
        }
        if (repo.shouldPauseSyncForBatteryNow()) {
            setProgress(workDataOf(KEY_PAUSED_BATTERY to true))
            return Result.retry()
        }

        if (refreshMetadataOnly) {
            val existingCached = dao.getAllCachedVideos()
            val targetLessons = if (existingCached.isNotEmpty()) {
                existingCached.mapNotNull { catalog.lessonsByPosition[it.lessonPosition] }
            } else {
                catalog.lessons
            }
            val total = targetLessons.size.coerceAtLeast(1)
            var updatedCount = 0
            for ((idx, lesson) in targetLessons.withIndex()) {
                if (isStopped || repo.isOfflineOnlyNow()) break
                if (repo.shouldPauseSyncForBatteryNow()) {
                    setProgress(workDataOf(KEY_PAUSED_BATTERY to true, KEY_PROGRESS to ((idx * 100) / total)))
                    return Result.retry()
                }
                val existing = dao.getCachedVideo(lesson.position)
                val oembed = client.fetchYouTubeOEmbed(lesson.youtubeId).getOrNull()
                if (oembed != null || existing == null) {
                    val ok = cacheSingleLesson(
                        lesson = lesson,
                        directVideoUrl = null,
                        mediaDir = mediaDir,
                        dao = dao,
                        client = client,
                        forceThumbRefresh = existing != null && existing.thumbnailUrl != oembed?.thumbnailUrl,
                    )
                    if (ok) updatedCount++
                }
                setProgress(
                    workDataOf(
                        KEY_PROGRESS to (((idx + 1) * 100) / total),
                        KEY_DONE_COUNT to (idx + 1),
                        KEY_TOTAL_COUNT to targetLessons.size,
                    )
                )
            }
            return Result.success(
                workDataOf(
                    KEY_UPDATED_COUNT to updatedCount,
                    KEY_DONE_COUNT to targetLessons.size,
                    KEY_TOTAL_COUNT to targetLessons.size,
                )
            )
        }

        if (batchAll) {
            val total = catalog.lessons.size
            var done = 0
            for (lesson in catalog.lessons) {
                if (isStopped || repo.isOfflineOnlyNow()) break
                if (repo.shouldPauseSyncForBatteryNow()) {
                    setProgress(
                        workDataOf(
                            KEY_PAUSED_BATTERY to true,
                            KEY_PROGRESS to ((done * 100) / total.coerceAtLeast(1)),
                            KEY_DONE_COUNT to done,
                            KEY_TOTAL_COUNT to total,
                        )
                    )
                    return Result.retry()
                }
                cacheSingleLesson(
                    lesson = lesson,
                    directVideoUrl = null,
                    mediaDir = mediaDir,
                    dao = dao,
                    client = client,
                )
                done++
                setProgress(
                    workDataOf(
                        KEY_PROGRESS to ((done * 100) / total.coerceAtLeast(1)),
                        KEY_DONE_COUNT to done,
                        KEY_TOTAL_COUNT to total,
                    )
                )
            }

            // Also cache book listings & rustlings solutions in the same background sync
            val bookPaths = loader.collectAllIncludePaths()
            for (p in bookPaths) {
                if (isStopped || repo.isOfflineOnlyNow()) break
                if (repo.shouldPauseSyncForBatteryNow()) {
                    setProgress(workDataOf(KEY_PAUSED_BATTERY to true))
                    return Result.retry()
                }
                val key = "book_raw:$p"
                if (dao.getCachedSnippet(key) == null) {
                    client.fetchRawText("https://raw.githubusercontent.com/rust-lang/book/main/$p")
                        .onSuccess { text ->
                            dao.upsertCachedSnippet(CachedSnippetEntity(cacheKey = key, content = text))
                        }
                }
            }

            val rustlings = loader.loadRustlingsManifest()
            for (mod in rustlings) {
                for (ex in mod.exercises) {
                    if (isStopped || repo.isOfflineOnlyNow()) break
                    if (repo.shouldPauseSyncForBatteryNow()) {
                        setProgress(workDataOf(KEY_PAUSED_BATTERY to true))
                        return Result.retry()
                    }
                    val key = "rustlings_sol:${mod.dir}/${ex.file}"
                    if (dao.getCachedSnippet(key) == null) {
                        client.fetchRawText(
                            "https://raw.githubusercontent.com/rust-lang/rustlings/main/solutions/${mod.dir}/${ex.file}"
                        ).onSuccess { text ->
                            dao.upsertCachedSnippet(CachedSnippetEntity(cacheKey = key, content = text))
                        }
                    }
                }
            }

            return Result.success(
                workDataOf(
                    KEY_DONE_COUNT to done,
                    KEY_TOTAL_COUNT to total,
                )
            )
        }

        val lesson = catalog.lessonsByPosition[lessonPosition] ?: return Result.failure()
        val success = cacheSingleLesson(
            lesson = lesson,
            directVideoUrl = directVideoUrl,
            mediaDir = mediaDir,
            dao = dao,
            client = client,
            onDownloadProgress = { pct ->
                setProgressAsync(workDataOf(KEY_PROGRESS to pct, KEY_LESSON_POSITION to lesson.position))
            },
        )
        return if (success) {
            Result.success(workDataOf(KEY_LESSON_POSITION to lesson.position))
        } else {
            Result.retry()
        }
    }

    private suspend fun cacheSingleLesson(
        lesson: com.example.data.model.Lesson,
        directVideoUrl: String?,
        mediaDir: File,
        dao: com.example.data.local.AppDao,
        client: com.example.data.network.RustPlaygroundClient,
        forceThumbRefresh: Boolean = false,
        onDownloadProgress: (Int) -> Unit = {},
    ): Boolean {
        val existing = dao.getCachedVideo(lesson.position)
        val fallbackThumb = "https://i.ytimg.com/vi/${lesson.youtubeId}/hqdefault.jpg"
        val summary = buildString {
            lesson.meta?.let { meta ->
                appendLine(meta.task.goal)
                if (meta.concepts.isNotEmpty()) {
                    appendLine()
                    appendLine("Key Concepts:")
                    meta.concepts.forEach { appendLine("• $it") }
                }
            }
        }.trim()

        val preservedPosMs = existing?.lastPositionMs ?: 0L
        val preservedDurationMs = existing?.durationMs ?: 0L

        dao.upsertCachedVideo(
            CachedVideoEntity(
                lessonPosition = lesson.position,
                youtubeId = lesson.youtubeId,
                title = existing?.title?.ifBlank { lesson.title } ?: lesson.title,
                authorName = existing?.authorName ?: "Francesco Ciulla",
                thumbnailUrl = existing?.thumbnailUrl ?: fallbackThumb,
                localThumbnailPath = existing?.localThumbnailPath,
                localMediaPath = existing?.localMediaPath,
                summaryText = summary,
                status = "DOWNLOADING",
                progressPercent = 10,
                downloadedBytes = existing?.downloadedBytes ?: 0L,
                lastPositionMs = preservedPosMs,
                durationMs = preservedDurationMs,
            )
        )
        onDownloadProgress(10)

        val oembed = client.fetchYouTubeOEmbed(lesson.youtubeId).getOrNull()
        val title = oembed?.title?.ifBlank { lesson.title } ?: lesson.title
        val author = oembed?.authorName?.ifBlank { "Francesco Ciulla" } ?: "Francesco Ciulla"
        val thumbUrl = oembed?.thumbnailUrl?.ifBlank { fallbackThumb } ?: fallbackThumb

        val thumbFile = File(mediaDir, "thumb_${lesson.position}.jpg")
        var totalBytes = existing?.downloadedBytes ?: 0L
        val thumbResult = if (forceThumbRefresh || !thumbFile.exists() || thumbFile.length() == 0L) {
            client.downloadBinaryFile(thumbUrl, thumbFile)
        } else {
            kotlin.Result.success(thumbFile.length())
        }
        val localThumbPath = if (thumbResult.isSuccess) {
            totalBytes = thumbFile.length()
            thumbFile.absolutePath
        } else {
            existing?.localThumbnailPath
        }

        onDownloadProgress(if (directVideoUrl != null) 35 else 85)

        var localMediaPath = existing?.localMediaPath
        if (!directVideoUrl.isNullOrBlank()) {
            val videoFile = File(mediaDir, "lesson_${lesson.position}.mp4")
            val dlRes = client.downloadBinaryFile(directVideoUrl, videoFile) { pct, bytes ->
                totalBytes = thumbFile.length() + bytes
                onDownloadProgress(35 + ((pct * 65) / 100))
            }
            if (dlRes.isSuccess) {
                localMediaPath = videoFile.absolutePath
                dao.upsertLocalVideo(
                    LocalVideoEntity(
                        lessonPosition = lesson.position,
                        uriString = android.net.Uri.fromFile(videoFile).toString(),
                        displayName = "Downloaded Lesson #${lesson.position}.mp4",
                    )
                )
            } else {
                dao.upsertCachedVideo(
                    CachedVideoEntity(
                        lessonPosition = lesson.position,
                        youtubeId = lesson.youtubeId,
                        title = title,
                        authorName = author,
                        thumbnailUrl = thumbUrl,
                        localThumbnailPath = localThumbPath,
                        localMediaPath = localMediaPath,
                        summaryText = summary,
                        status = "FAILED",
                        progressPercent = 0,
                        downloadedBytes = totalBytes,
                        lastPositionMs = preservedPosMs,
                        durationMs = preservedDurationMs,
                    )
                )
                return false
            }
        }

        dao.upsertCachedVideo(
            CachedVideoEntity(
                lessonPosition = lesson.position,
                youtubeId = lesson.youtubeId,
                title = title,
                authorName = author,
                thumbnailUrl = thumbUrl,
                localThumbnailPath = localThumbPath,
                localMediaPath = localMediaPath,
                summaryText = summary,
                status = "READY",
                progressPercent = 100,
                downloadedBytes = totalBytes,
                lastPositionMs = preservedPosMs,
                durationMs = preservedDurationMs,
            )
        )
        onDownloadProgress(100)
        return true
    }

    companion object {
        const val TAG_OFFLINE_SYNC = "offline_video_sync"
        const val TAG_METADATA_REFRESH = "offline_metadata_refresh"
        const val KEY_BATCH_ALL = "batch_all"
        const val KEY_REFRESH_METADATA_ONLY = "refresh_metadata_only"
        const val KEY_LESSON_POSITION = "lesson_position"
        const val KEY_DIRECT_VIDEO_URL = "direct_video_url"
        const val KEY_PROGRESS = "progress"
        const val KEY_DONE_COUNT = "done_count"
        const val KEY_TOTAL_COUNT = "total_count"
        const val KEY_UPDATED_COUNT = "updated_count"
        const val KEY_PAUSED_BATTERY = "paused_battery"
    }
}
