package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        LessonProgressEntity::class,
        BookProgressEntity::class,
        RustlingsProgressEntity::class,
        CodeDraftEntity::class,
        CachedSnippetEntity::class,
        LocalVideoEntity::class,
        CachedVideoEntity::class,
        VideoPlaybackEntity::class,
        CachedExecutionEntity::class,
    ],
    version = 3,
    exportSchema = true,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun appDao(): AppDao

    companion object {
        @Volatile
        private var instance: AppDatabase? = null

        @Volatile
        private var instanceAppContext: Context? = null

        fun getInstance(context: Context): AppDatabase {
            val appCtx = context.applicationContext
            val existing = instance
            if (existing != null && instanceAppContext === appCtx) {
                return existing
            }
            return synchronized(this) {
                val cur = instance
                if (cur != null && instanceAppContext === appCtx) {
                    cur
                } else {
                    cur?.close()
                    Room.databaseBuilder(
                        appCtx,
                        AppDatabase::class.java,
                        "getrustynow_offline.db",
                    )
                        .fallbackToDestructiveMigration(dropAllTables = true)
                        .build()
                        .also {
                            instance = it
                            instanceAppContext = appCtx
                        }
                }
            }
        }
    }
}
