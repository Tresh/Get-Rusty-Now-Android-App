package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface AppDao {
    @Query("SELECT * FROM lesson_progress ORDER BY position ASC")
    fun observeLessonProgress(): Flow<List<LessonProgressEntity>>

    @Query("SELECT * FROM lesson_progress WHERE position = :position")
    suspend fun getLessonProgress(position: Int): LessonProgressEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLessonProgress(entity: LessonProgressEntity)

    @Query("SELECT * FROM book_progress ORDER BY readAt DESC")
    fun observeBookProgress(): Flow<List<BookProgressEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBookProgress(entity: BookProgressEntity)

    @Query("DELETE FROM book_progress WHERE slug = :slug")
    suspend fun deleteBookProgress(slug: String)

    @Query("SELECT * FROM rustlings_progress ORDER BY doneAt DESC")
    fun observeRustlingsProgress(): Flow<List<RustlingsProgressEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRustlingsProgress(entity: RustlingsProgressEntity)

    @Query("DELETE FROM rustlings_progress WHERE slug = :slug")
    suspend fun deleteRustlingsProgress(slug: String)

    @Query("SELECT * FROM code_drafts WHERE draftKey = :key")
    suspend fun getCodeDraft(key: String): CodeDraftEntity?

    @Query("SELECT * FROM code_drafts WHERE draftKey = :key")
    fun observeCodeDraft(key: String): Flow<CodeDraftEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCodeDraft(entity: CodeDraftEntity)

    @Query("DELETE FROM code_drafts WHERE draftKey = :key")
    suspend fun deleteCodeDraft(key: String)

    @Query("SELECT * FROM cached_snippets WHERE cacheKey = :key")
    suspend fun getCachedSnippet(key: String): CachedSnippetEntity?

    @Query("SELECT COUNT(*) FROM cached_snippets")
    fun observeCachedSnippetCount(): Flow<Int>

    @Query("SELECT cacheKey FROM cached_snippets")
    suspend fun getAllCachedKeys(): List<String>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCachedSnippet(entity: CachedSnippetEntity)

    @Query("DELETE FROM cached_snippets")
    suspend fun clearCachedSnippets()

    @Query("SELECT * FROM local_videos ORDER BY lessonPosition ASC")
    fun observeLocalVideos(): Flow<List<LocalVideoEntity>>

    @Query("SELECT * FROM local_videos WHERE lessonPosition = :position")
    fun observeLocalVideo(position: Int): Flow<LocalVideoEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLocalVideo(entity: LocalVideoEntity)

    @Query("DELETE FROM local_videos WHERE lessonPosition = :position")
    suspend fun deleteLocalVideo(position: Int)

    @Query("SELECT * FROM cached_videos ORDER BY lessonPosition ASC")
    fun observeCachedVideos(): Flow<List<CachedVideoEntity>>

    @Query(
        """
        SELECT * FROM cached_videos
        WHERE (:query = '' OR title LIKE '%' || :query || '%' OR authorName LIKE '%' || :query || '%' OR summaryText LIKE '%' || :query || '%' OR CAST(lessonPosition AS TEXT) LIKE '%' || :query || '%')
        ORDER BY lessonPosition ASC
        """
    )
    fun searchCachedVideos(query: String): Flow<List<CachedVideoEntity>>

    @Query("SELECT * FROM cached_videos ORDER BY lessonPosition ASC")
    suspend fun getAllCachedVideos(): List<CachedVideoEntity>

    @Query("SELECT * FROM cached_videos WHERE lessonPosition = :position")
    suspend fun getCachedVideo(position: Int): CachedVideoEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCachedVideo(entity: CachedVideoEntity)

    @Query("UPDATE cached_videos SET lastPositionMs = :positionMs, durationMs = :durationMs, updatedAt = :updatedAt WHERE lessonPosition = :position")
    suspend fun updateCachedVideoPlayback(
        position: Int,
        positionMs: Long,
        durationMs: Long,
        updatedAt: Long = System.currentTimeMillis(),
    )

    @Query("DELETE FROM cached_videos WHERE lessonPosition = :position")
    suspend fun deleteCachedVideo(position: Int)

    @Query("DELETE FROM cached_videos")
    suspend fun clearCachedVideos()

    @Query("SELECT * FROM video_playback_progress ORDER BY updatedAt DESC")
    fun observeVideoPlaybackProgress(): Flow<List<VideoPlaybackEntity>>

    @Query("SELECT * FROM video_playback_progress WHERE lessonPosition = :position")
    suspend fun getVideoPlayback(position: Int): VideoPlaybackEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertVideoPlayback(entity: VideoPlaybackEntity)

    @Query("DELETE FROM video_playback_progress")
    suspend fun clearVideoPlaybackProgress()

    @Query("SELECT * FROM cached_executions WHERE codeHash = :codeHash")
    suspend fun getCachedExecution(codeHash: String): CachedExecutionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCachedExecution(entity: CachedExecutionEntity)

    @Query("DELETE FROM cached_executions")
    suspend fun clearCachedExecutions()

    @Query("DELETE FROM lesson_progress")
    suspend fun clearLessonProgress()

    @Query("DELETE FROM book_progress")
    suspend fun clearBookProgress()

    @Query("DELETE FROM rustlings_progress")
    suspend fun clearRustlingsProgress()

    @Query("DELETE FROM code_drafts")
    suspend fun clearCodeDrafts()
}
