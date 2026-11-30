package com.example.ui.components

import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import android.widget.MediaController
import android.widget.VideoView
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlayCircleFilled
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.data.local.CachedVideoEntity
import com.example.data.local.LocalVideoEntity
import com.example.data.local.VideoPlaybackEntity
import com.example.data.model.formatDuration
import com.example.ui.theme.LocalBrutalPalette
import kotlinx.coroutines.delay
import java.io.File

private enum class PlayerViewMode {
    PREVIEW,
    LOCAL_VIDEO,
    OFFLINE_CARD,
}

@Composable
fun LessonVideoPlayer(
    lessonPosition: Int,
    youtubeId: String,
    lessonTitle: String,
    durationSec: Int,
    isOnline: Boolean,
    localVideo: LocalVideoEntity?,
    cachedVideo: CachedVideoEntity?,
    playbackProgress: VideoPlaybackEntity?,
    onAttachLocalVideo: (uriString: String, displayName: String) -> Unit,
    onRemoveLocalVideo: () -> Unit,
    onSaveOfflineMetadata: (directUrl: String?) -> Unit,
    onSavePlaybackProgress: (positionMs: Long, durationMs: Long, completed: Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val brutal = LocalBrutalPalette.current

    val hasLocalFile = localVideo != null ||
        (!cachedVideo?.localMediaPath.isNullOrBlank() && File(cachedVideo!!.localMediaPath!!).exists())

    var mode by remember(lessonPosition, hasLocalFile, isOnline) {
        mutableStateOf(
            when {
                hasLocalFile -> PlayerViewMode.LOCAL_VIDEO
                isOnline -> PlayerViewMode.PREVIEW
                else -> PlayerViewMode.OFFLINE_CARD
            }
        )
    }

    var isVideoFullScreen by remember { mutableStateOf(false) }
    var showSaveDialog by remember { mutableStateOf(false) }
    var optionalMp4Url by remember { mutableStateOf("") }

    val savedPositionMs = playbackProgress?.positionMs ?: cachedVideo?.lastPositionMs ?: 0L
    val savedDurationMs = playbackProgress?.durationMs ?: cachedVideo?.durationMs ?: (durationSec * 1000L)
    val isWatched = playbackProgress?.completed == true

    var inlineVideoView by remember(lessonPosition) { mutableStateOf<VideoView?>(null) }
    var fullscreenVideoView by remember(lessonPosition) { mutableStateOf<VideoView?>(null) }
    val lastSampleRef = remember(lessonPosition) {
        longArrayOf(savedPositionMs, savedDurationMs)
    }

    val openYoutubeApp: () -> Unit = {
        val intent = Intent(
            Intent.ACTION_VIEW,
            Uri.parse("https://www.youtube.com/watch?v=$youtubeId"),
        )
        runCatching { context.startActivity(intent) }
    }

    LaunchedEffect(savedPositionMs, savedDurationMs) {
        if (savedPositionMs > 0L && lastSampleRef[0] == 0L) {
            lastSampleRef[0] = savedPositionMs
        }
        if (savedDurationMs > 0L) {
            lastSampleRef[1] = savedDurationMs
        }
    }

    LaunchedEffect(mode, isVideoFullScreen, lessonPosition, hasLocalFile) {
        if (mode == PlayerViewMode.LOCAL_VIDEO && hasLocalFile) {
            while (true) {
                delay(1500L)
                val activeView = if (isVideoFullScreen) fullscreenVideoView else inlineVideoView
                if (activeView != null) {
                    runCatching {
                        val pos = activeView.currentPosition.toLong()
                        val dur = activeView.duration.toLong().coerceAtLeast(lastSampleRef[1])
                        if (activeView.isPlaying && pos > 0L) {
                            lastSampleRef[0] = pos
                            lastSampleRef[1] = dur
                            onSavePlaybackProgress(pos, dur, false)
                        }
                    }
                }
            }
        }
    }

    DisposableEffect(lessonPosition, mode, isVideoFullScreen) {
        onDispose {
            val activeView = if (isVideoFullScreen) fullscreenVideoView else inlineVideoView
            runCatching {
                val pos = activeView?.currentPosition?.toLong()?.takeIf { it > 0L } ?: lastSampleRef[0]
                val dur = activeView?.duration?.toLong()?.takeIf { it > 0L } ?: lastSampleRef[1]
                if (pos > 0L) {
                    lastSampleRef[0] = pos
                    lastSampleRef[1] = dur
                    onSavePlaybackProgress(pos, dur, false)
                }
            }
        }
    }

    val picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
            }
            val displayName = uri.lastPathSegment?.substringAfterLast('/') ?: "lesson_$lessonPosition.mp4"
            onAttachLocalVideo(uri.toString(), displayName)
            mode = PlayerViewMode.LOCAL_VIDEO
        }
    }

    // Native Fullscreen Overlay Dialog for Local Video
    if (isVideoFullScreen && mode == PlayerViewMode.LOCAL_VIDEO && hasLocalFile) {
        Dialog(
            onDismissRequest = { isVideoFullScreen = false },
            properties = DialogProperties(
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = false,
            ),
        ) {
            BackHandler { isVideoFullScreen = false }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black),
            ) {
                val uri = localVideo?.uriString?.let { Uri.parse(it) }
                    ?: Uri.fromFile(File(cachedVideo!!.localMediaPath!!))
                AndroidView(
                    factory = { ctx ->
                        VideoView(ctx).apply {
                            val controller = MediaController(ctx)
                            controller.setAnchorView(this)
                            setMediaController(controller)
                            setOnPreparedListener { mp ->
                                val dur = mp.duration.toLong().coerceAtLeast(0L)
                                if (dur > 0L) lastSampleRef[1] = dur
                                val resumeMs = lastSampleRef[0].takeIf { it > 1000L } ?: savedPositionMs
                                if (resumeMs in 1000L until (dur - 1500L).coerceAtLeast(1000L)) {
                                    seekTo(resumeMs.toInt())
                                }
                                start()
                            }
                            setOnCompletionListener { mp ->
                                val dur = mp.duration.toLong().coerceAtLeast(lastSampleRef[1])
                                lastSampleRef[0] = dur
                                lastSampleRef[1] = dur
                                onSavePlaybackProgress(dur, dur, true)
                            }
                            setOnErrorListener { _, _, _ ->
                                isVideoFullScreen = false
                                mode = PlayerViewMode.OFFLINE_CARD
                                true
                            }
                            setVideoURI(uri)
                            fullscreenVideoView = this
                        }
                    },
                    onRelease = { view ->
                        runCatching { view.stopPlayback() }
                        if (fullscreenVideoView === view) fullscreenVideoView = null
                    },
                    modifier = Modifier
                        .fillMaxSize()
                        .align(Alignment.Center),
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .background(Color(0x88000000))
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                        .align(Alignment.TopCenter),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = lessonTitle,
                        style = MaterialTheme.typography.titleSmall,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = { isVideoFullScreen = false }) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Exit full screen",
                            tint = Color.White,
                        )
                    }
                }
            }
        }
    }

    if (showSaveDialog) {
        AlertDialog(
            onDismissRequest = { showSaveDialog = false },
            title = { Text("Save Lesson Offline") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Saves the video thumbnail, title, and study notes offline so you can find and review this lesson without internet.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    OutlinedTextField(
                        value = optionalMp4Url,
                        onValueChange = { optionalMp4Url = it },
                        shape = RoundedCornerShape(14.dp),
                        label = { Text("Direct MP4 URL (optional)") },
                        placeholder = { Text("https://.../lesson.mp4") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text(
                        text = "Tip: Leave blank to save lesson info & thumbnail, or tap Attach MP4 to load a video file from your device.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onSaveOfflineMetadata(optionalMp4Url.trim().takeIf { it.isNotBlank() })
                        showSaveDialog = false
                    },
                ) {
                    Text("Save in Background")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSaveDialog = false }) {
                    Text("Cancel")
                }
            },
        )
    }

    BrutalCard(
        modifier = modifier.fillMaxWidth(),
        containerColor = MaterialTheme.colorScheme.surface,
        contentPadding = PaddingValues(14.dp),
        testTag = "lesson_video_player_card",
    ) {
        // Top Compact Player Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BrutalBadge(
                text = when {
                    mode == PlayerViewMode.LOCAL_VIDEO -> "Local Video"
                    cachedVideo?.status == "READY" -> "Saved • ${formatDuration(durationSec)}"
                    else -> formatDuration(durationSec)
                },
                backgroundColor = if (mode == PlayerViewMode.LOCAL_VIDEO || cachedVideo?.status == "READY") {
                    brutal.successContainer
                } else {
                    brutal.highlight
                },
                textColor = if (mode == PlayerViewMode.LOCAL_VIDEO || cachedVideo?.status == "READY") {
                    brutal.success
                } else {
                    Color(0xFF211B14)
                },
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (hasLocalFile) {
                    BrutalChip(
                        text = if (mode == PlayerViewMode.LOCAL_VIDEO) "YouTube" else "Local MP4",
                        selected = mode == PlayerViewMode.LOCAL_VIDEO,
                        onClick = {
                            mode = if (mode == PlayerViewMode.LOCAL_VIDEO) {
                                PlayerViewMode.PREVIEW
                            } else {
                                PlayerViewMode.LOCAL_VIDEO
                            }
                        },
                        testTag = "toggle_local_stream_button",
                    )
                }
                if (mode == PlayerViewMode.LOCAL_VIDEO && hasLocalFile) {
                    IconButton(
                        onClick = { isVideoFullScreen = true },
                        modifier = Modifier
                            .size(40.dp)
                            .testTag("video_fullscreen_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Fullscreen,
                            contentDescription = "Full screen video",
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        // Main 16:9 Native Video Viewport (Zero WebView / Zero Chromium crashes)
        val viewportShape = RoundedCornerShape(14.dp)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .clip(viewportShape)
                .border(1.dp, brutal.border, viewportShape)
                .background(Color(0xFF231F1B)),
            contentAlignment = Alignment.Center,
        ) {
            if (mode == PlayerViewMode.LOCAL_VIDEO && hasLocalFile) {
                val uri = localVideo?.uriString?.let { Uri.parse(it) }
                    ?: Uri.fromFile(File(cachedVideo!!.localMediaPath!!))
                AndroidView(
                    factory = { ctx ->
                        VideoView(ctx).apply {
                            val controller = MediaController(ctx)
                            controller.setAnchorView(this)
                            setMediaController(controller)
                            setOnPreparedListener { mp ->
                                val dur = mp.duration.toLong().coerceAtLeast(0L)
                                if (dur > 0L) lastSampleRef[1] = dur
                                val resumeMs = lastSampleRef[0].takeIf { it > 1000L } ?: savedPositionMs
                                val target = if (resumeMs in 1000L until (dur - 1500L).coerceAtLeast(1000L)) {
                                    resumeMs.toInt()
                                } else {
                                    100
                                }
                                seekTo(target)
                            }
                            setOnCompletionListener { mp ->
                                val dur = mp.duration.toLong().coerceAtLeast(lastSampleRef[1])
                                lastSampleRef[0] = dur
                                lastSampleRef[1] = dur
                                onSavePlaybackProgress(dur, dur, true)
                            }
                            setOnErrorListener { _, _, _ ->
                                mode = PlayerViewMode.OFFLINE_CARD
                                true
                            }
                            inlineVideoView = this
                        }
                    },
                    update = { view ->
                        inlineVideoView = view
                        runCatching {
                            if (view.tag != uri.toString()) {
                                view.tag = uri.toString()
                                view.setVideoURI(uri)
                            }
                            if (isVideoFullScreen) {
                                if (view.isPlaying) view.pause()
                            } else {
                                val target = lastSampleRef[0]
                                if (target > 1000L && kotlin.math.abs(view.currentPosition.toLong() - target) > 2500L) {
                                    view.seekTo(target.toInt())
                                }
                            }
                        }
                    },
                    onRelease = { view ->
                        runCatching { view.stopPlayback() }
                        if (inlineVideoView === view) inlineVideoView = null
                    },
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                NativeVideoHeroPreview(
                    youtubeId = youtubeId,
                    cachedVideo = cachedVideo,
                    lessonTitle = lessonTitle,
                    isOnline = isOnline,
                    onOpenYoutubeApp = openYoutubeApp,
                )
            }
        }

        // Room Playback Resume Bar for Downloaded / Local Videos
        if (hasLocalFile && (savedPositionMs > 1000L || isWatched)) {
            Spacer(Modifier.height(8.dp))
            val resumeShape = RoundedCornerShape(12.dp)
            val ratio = if (savedDurationMs > 0L) {
                (savedPositionMs.toFloat() / savedDurationMs.toFloat()).coerceIn(0f, 1f)
            } else 0f
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(resumeShape)
                    .background(brutal.sand)
                    .border(1.dp, brutal.border, resumeShape)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (isWatched) {
                            "Watched ✓ (Saved)"
                        } else {
                            "Resume from ${formatDuration((savedPositionMs / 1000L).toInt())}" +
                                if (savedDurationMs > 0L) " / ${formatDuration((savedDurationMs / 1000L).toInt())}" else ""
                        },
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = if (isWatched) brutal.success else MaterialTheme.colorScheme.primary,
                    )
                    BrutalChip(
                        text = "Start Over",
                        onClick = {
                            lastSampleRef[0] = 0L
                            inlineVideoView?.seekTo(0)
                            fullscreenVideoView?.seekTo(0)
                            onSavePlaybackProgress(0L, lastSampleRef[1], false)
                        },
                        testTag = "video_restart_button",
                    )
                }
                BrutalProgressBar(
                    progress = if (isWatched) 1f else ratio,
                    height = 6.dp,
                )
            }
        }

        // WorkManager Download Progress Bar if active
        if (cachedVideo?.status == "DOWNLOADING") {
            Spacer(Modifier.height(8.dp))
            LinearProgressIndicator(
                progress = { (cachedVideo.progressPercent / 100f).coerceIn(0.05f, 1f) },
                modifier = Modifier.fillMaxWidth(),
            )
            Text(
                text = "Saving offline info (${cachedVideo.progressPercent}%)...",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary,
            )
        }

        Spacer(Modifier.height(10.dp))

        // Clean 3-action Footer: Save Offline, Attach MP4, Watch in YouTube
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            BrutalChip(
                text = if (cachedVideo?.status == "READY") "Saved ✓" else "Save Info",
                selected = cachedVideo?.status == "READY",
                onClick = { showSaveDialog = true },
                modifier = Modifier.weight(1f),
                testTag = "save_offline_video_button",
            )
            BrutalChip(
                text = if (localVideo == null) "Attach MP4" else "Replace MP4",
                onClick = { picker.launch(arrayOf("video/*")) },
                modifier = Modifier.weight(1f),
                testTag = "attach_offline_video_button",
            )
            BrutalChip(
                text = "YouTube",
                onClick = openYoutubeApp,
                modifier = Modifier.weight(1f),
                testTag = "open_youtube_app_button",
            )
        }

        if (localVideo != null) {
            Spacer(Modifier.height(8.dp))
            val localRowShape = RoundedCornerShape(12.dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(localRowShape)
                    .background(brutal.sand)
                    .border(1.dp, brutal.border, localRowShape)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayCircleFilled,
                        contentDescription = null,
                        tint = brutal.success,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = localVideo.displayName,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                BrutalChip(
                    text = "Remove",
                    onClick = onRemoveLocalVideo,
                    testTag = "remove_local_video_button",
                )
            }
        }
    }
}

@Composable
private fun NativeVideoHeroPreview(
    youtubeId: String,
    cachedVideo: CachedVideoEntity?,
    lessonTitle: String,
    isOnline: Boolean,
    onOpenYoutubeApp: () -> Unit,
) {
    val thumbBitmap = remember(cachedVideo?.localThumbnailPath) {
        cachedVideo?.localThumbnailPath?.let { path ->
            runCatching { BitmapFactory.decodeFile(path) }.getOrNull()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .clickable(enabled = isOnline, onClick = onOpenYoutubeApp),
    ) {
        if (thumbBitmap != null) {
            Image(
                bitmap = thumbBitmap.asImageBitmap(),
                contentDescription = lessonTitle,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else if (isOnline) {
            AsyncImage(
                model = "https://i.ytimg.com/vi/$youtubeId/hqdefault.jpg",
                contentDescription = lessonTitle,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color(0x6617120D),
                            Color(0xB817120D),
                        )
                    )
                ),
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (isOnline) {
                Box(
                    modifier = Modifier
                        .size(54.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = "Watch video on YouTube",
                        tint = Color.White,
                        modifier = Modifier.size(32.dp),
                    )
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "Watch Lesson on YouTube",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = Color.White,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(2.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = "Opens directly without embedded sign-in prompts",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFE5DDD0),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                        contentDescription = null,
                        tint = Color(0xFFE5DDD0),
                        modifier = Modifier.size(13.dp),
                    )
                }
            } else {
                Icon(
                    imageVector = if (cachedVideo?.status == "READY") Icons.Rounded.CloudDownload else Icons.Rounded.WifiOff,
                    contentDescription = null,
                    tint = Color(0xFFF2D04E),
                    modifier = Modifier.size(30.dp),
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = cachedVideo?.title?.ifBlank { lessonTitle } ?: lessonTitle,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = Color.White,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = if (cachedVideo?.status == "READY") {
                        "Saved offline • Practice tasks & Book below work 100% offline."
                    } else {
                        "Offline mode • Attach an MP4 or follow the steps below."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFFE5DDD0),
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}
