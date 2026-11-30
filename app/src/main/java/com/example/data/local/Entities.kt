package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "lesson_progress")
data class LessonProgressEntity(
    @PrimaryKey val position: Int,
    val completed: Boolean = false,
    val completedAt: Long? = null,
    val taskDone: Boolean = false,
    val challengePassed: Boolean = false,
    val understanding: Int? = null,
    val confidence: Int? = null,
    val confusion: String? = null,
    val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "book_progress")
data class BookProgressEntity(
    @PrimaryKey val slug: String,
    val readAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "rustlings_progress")
data class RustlingsProgressEntity(
    @PrimaryKey val slug: String,
    val moduleDir: String,
    val doneAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "code_drafts")
data class CodeDraftEntity(
    @PrimaryKey val draftKey: String,
    val code: String,
    val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "cached_snippets")
data class CachedSnippetEntity(
    @PrimaryKey val cacheKey: String,
    val content: String,
    val fetchedAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "local_videos")
data class LocalVideoEntity(
    @PrimaryKey val lessonPosition: Int,
    val uriString: String,
    val displayName: String,
    val attachedAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "cached_videos")
data class CachedVideoEntity(
    @PrimaryKey val lessonPosition: Int,
    val youtubeId: String,
    val title: String,
    val authorName: String,
    val thumbnailUrl: String,
    val localThumbnailPath: String? = null,
    val localMediaPath: String? = null,
    val summaryText: String = "",
    val status: String = "IDLE", // IDLE, DOWNLOADING, READY, FAILED
    val progressPercent: Int = 0,
    val downloadedBytes: Long = 0L,
    val lastPositionMs: Long = 0L,
    val durationMs: Long = 0L,
    val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "video_playback_progress")
data class VideoPlaybackEntity(
    @PrimaryKey val lessonPosition: Int,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val completed: Boolean = false,
    val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "cached_executions")
data class CachedExecutionEntity(
    @PrimaryKey val codeHash: String,
    val success: Boolean,
    val stdout: String,
    val stderr: String,
    val executedAt: Long = System.currentTimeMillis(),
)
