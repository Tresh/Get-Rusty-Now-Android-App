package com.example.data.network

import android.content.Context
import com.example.data.model.ChallengeRunResult
import com.example.data.model.RunResult
import com.example.data.model.RustlingsMode
import com.example.data.model.RustlingsRunResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Cache
import okhttp3.CacheControl
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.concurrent.TimeUnit

data class YouTubeOEmbedInfo(
    val title: String,
    val authorName: String,
    val thumbnailUrl: String,
)

class RustPlaygroundClient(
    context: Context,
    private val networkMonitor: NetworkMonitor,
) {
    private val cacheDir = File(context.cacheDir, "okhttp_offline_cache")

    private val offlineCacheInterceptor = Interceptor { chain ->
        var request = chain.request()
        if (request.method == "GET") {
            request = if (!networkMonitor.isOnline.value) {
                request.newBuilder()
                    .cacheControl(
                        CacheControl.Builder()
                            .onlyIfCached()
                            .maxStale(30, TimeUnit.DAYS)
                            .build()
                    )
                    .build()
            } else {
                request.newBuilder()
                    .header("Cache-Control", "public, max-age=3600")
                    .build()
            }
        }
        chain.proceed(request)
    }

    private val networkCacheInterceptor = Interceptor { chain ->
        val response = chain.proceed(chain.request())
        if (chain.request().method == "GET" && response.isSuccessful) {
            response.newBuilder()
                .removeHeader("Pragma")
                .header("Cache-Control", "public, max-age=86400")
                .build()
        } else {
            response
        }
    }

    val httpClient: OkHttpClient = OkHttpClient.Builder()
        .cache(Cache(cacheDir, 30L * 1024L * 1024L))
        .addInterceptor(offlineCacheInterceptor)
        .addNetworkInterceptor(networkCacheInterceptor)
        .addInterceptor { chain ->
            val req = chain.request().newBuilder()
                .header("User-Agent", "GetRustyNow-Android/1.0")
                .build()
            chain.proceed(req)
        }
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .build()

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    suspend fun runFree(
        code: String,
        channel: String = "stable",
        mode: String = "debug",
        edition: String = "2021",
    ): RunResult = withContext(Dispatchers.IO) {
        val payload = JSONObject().apply {
            put("channel", channel)
            put("mode", mode)
            put("edition", edition)
            put("crateType", "bin")
            put("tests", false)
            put("backtrace", false)
            put("code", code)
        }
        when (val res = postExecute(payload)) {
            is ExecuteResponse.NetworkError -> RunResult(
                success = false,
                stdout = "",
                stderr = res.message,
                offlineError = true,
            )
            is ExecuteResponse.Ok -> RunResult(
                success = res.success,
                stdout = res.stdout,
                stderr = stripCargoNoise(res.stderr).ifBlank { res.exitDetail },
                offlineError = false,
            )
        }
    }

    suspend fun runChallenge(
        code: String,
        harness: String,
        expected: String,
    ): ChallengeRunResult = withContext(Dispatchers.IO) {
        val program = "${code.trimEnd()}\n\n${harness.trim()}\n"
        val payload = JSONObject().apply {
            put("channel", "stable")
            put("mode", "debug")
            put("edition", "2021")
            put("crateType", "bin")
            put("tests", false)
            put("backtrace", false)
            put("code", program)
        }
        when (val res = postExecute(payload)) {
            is ExecuteResponse.NetworkError -> ChallengeRunResult(
                passed = false,
                compiled = false,
                stdout = "",
                stderr = res.message,
                expected = expected,
                offlineError = true,
            )
            is ExecuteResponse.Ok -> {
                val cleanedErr = stripCargoNoise(res.stderr).ifBlank { res.exitDetail }
                val compiled = res.success || cleanedErr.contains("warning")
                val passed = res.success && res.stdout.trim() == expected.trim()
                ChallengeRunResult(
                    passed = passed,
                    compiled = compiled,
                    stdout = res.stdout,
                    stderr = cleanedErr,
                    expected = expected,
                    offlineError = false,
                )
            }
        }
    }

    suspend fun runRustlings(
        code: String,
        mode: RustlingsMode,
    ): RustlingsRunResult = withContext(Dispatchers.IO) {
        val payload = JSONObject().apply {
            put("channel", "stable")
            put("mode", "debug")
            put("edition", "2021")
            put("crateType", "bin")
            put("tests", mode == RustlingsMode.TEST)
            put("backtrace", false)
            put("code", code)
        }
        when (val res = postExecute(payload)) {
            is ExecuteResponse.NetworkError -> RustlingsRunResult(
                passed = false,
                compiled = false,
                stdout = "",
                stderr = res.message,
                mode = mode,
                offlineError = true,
            )
            is ExecuteResponse.Ok -> {
                val cleanedErr = stripCargoNoise(res.stderr).ifBlank { res.exitDetail }
                val testsOk = Regex("""test result: ok\.""").containsMatchIn(res.stdout)
                val hasError = Regex("""error:""").containsMatchIn(cleanedErr)
                val passed = res.success && (mode == RustlingsMode.COMPILES || (testsOk && !hasError))
                RustlingsRunResult(
                    passed = passed,
                    compiled = res.success,
                    stdout = res.stdout,
                    stderr = cleanedErr,
                    mode = mode,
                    offlineError = false,
                )
            }
        }
    }

    suspend fun fetchRawText(url: String): Result<String> = withContext(Dispatchers.IO) {
        try {
            val request = Request.Builder().url(url).get().build()
            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext Result.failure(IOException("HTTP ${response.code}"))
                }
                val body = response.body?.string() ?: ""
                Result.success(body)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun fetchYouTubeOEmbed(youtubeId: String): Result<YouTubeOEmbedInfo> = withContext(Dispatchers.IO) {
        try {
            val oembedUrl = "https://www.youtube.com/oembed?url=https://www.youtube.com/watch?v=$youtubeId&format=json"
            val request = Request.Builder().url(oembedUrl).get().build()
            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext Result.failure(IOException("HTTP ${response.code}"))
                }
                val json = JSONObject(response.body?.string() ?: "{}")
                Result.success(
                    YouTubeOEmbedInfo(
                        title = json.optString("title", ""),
                        authorName = json.optString("author_name", "Francesco Ciulla"),
                        thumbnailUrl = json.optString(
                            "thumbnail_url",
                            "https://i.ytimg.com/vi/$youtubeId/hqdefault.jpg",
                        ),
                    )
                )
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun downloadBinaryFile(
        url: String,
        destFile: File,
        onProgress: (percent: Int, downloadedBytes: Long) -> Unit = { _, _ -> },
    ): Result<Long> = withContext(Dispatchers.IO) {
        try {
            destFile.parentFile?.mkdirs()
            val tempFile = File(destFile.parentFile, "${destFile.name}.part")
            val request = Request.Builder().url(url).get().build()
            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext Result.failure(IOException("HTTP ${response.code}"))
                }
                val body = response.body ?: return@withContext Result.failure(IOException("Empty response"))
                val totalBytes = body.contentLength()
                var copied = 0L
                body.byteStream().use { input ->
                    FileOutputStream(tempFile).use { output ->
                        val buf = ByteArray(16 * 1024)
                        var read: Int
                        var lastPct = -1
                        while (input.read(buf).also { read = it } != -1) {
                            output.write(buf, 0, read)
                            copied += read
                            if (totalBytes > 0) {
                                val pct = ((copied * 100) / totalBytes).toInt().coerceIn(0, 100)
                                if (pct != lastPct) {
                                    lastPct = pct
                                    onProgress(pct, copied)
                                }
                            }
                        }
                    }
                }
                if (destFile.exists()) destFile.delete()
                tempFile.renameTo(destFile)
                onProgress(100, copied)
                Result.success(copied)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private sealed interface ExecuteResponse {
        data class Ok(
            val success: Boolean,
            val stdout: String,
            val stderr: String,
            val exitDetail: String,
        ) : ExecuteResponse
        data class NetworkError(val message: String) : ExecuteResponse
    }

    private fun postExecute(payload: JSONObject): ExecuteResponse {
        return try {
            val request = Request.Builder()
                .url("https://play.rust-lang.org/execute")
                .header("Accept", "application/json")
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()
            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return ExecuteResponse.NetworkError("Rust Playground returned HTTP ${response.code}")
                }
                val body = response.body?.string() ?: "{}"
                val json = JSONObject(body)
                ExecuteResponse.Ok(
                    success = json.optBoolean("success", false),
                    stdout = json.optString("stdout", ""),
                    stderr = json.optString("stderr", ""),
                    exitDetail = json.optString("exitDetail", ""),
                )
            }
        } catch (e: IOException) {
            ExecuteResponse.NetworkError("Offline or Rust Playground unreachable. Your code draft is saved locally.")
        } catch (e: Exception) {
            ExecuteResponse.NetworkError(e.message ?: "Failed to execute Rust code")
        }
    }

    companion object {
        private val noisePatterns = listOf(
            Regex("""^\s*Compiling playground v0\.0\.1 \(/playground\)\s*$"""),
            Regex("""^\s*Finished `?[^`]*`? target\(s\)"""),
            Regex("""^\s*Running `(nightly\s+)?target/debug/playground`\s*$"""),
            Regex("""^\s*Running `(nightly\s+)?target/release/playground`\s*$"""),
        )

        fun stripCargoNoise(stderr: String): String {
            return stderr.lines()
                .filterNot { line -> noisePatterns.any { it.containsMatchIn(line) } }
                .joinToString("\n")
                .trim()
        }
    }
}
