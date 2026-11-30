# Keep data models parsed via org.json / Room / WorkManager
-keep class com.example.data.model.** { *; }
-keep class com.example.data.local.** { *; }
-keep class com.example.workers.VideoDownloadWorker { *; }

# Coroutines & OkHttp
-dontwarn okhttp3.**
-dontwarn okio.**
