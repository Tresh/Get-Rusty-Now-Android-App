package com.example.ui.screens

import android.graphics.BitmapFactory
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.BatterySaver
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.work.WorkInfo
import com.example.data.local.CachedVideoEntity
import com.example.data.local.LocalVideoEntity
import com.example.data.local.VideoPlaybackEntity
import com.example.data.model.formatDuration
import com.example.ui.components.BrutalBadge
import com.example.ui.components.BrutalButton
import com.example.ui.components.BrutalCard
import com.example.ui.components.BrutalChip
import com.example.ui.components.BrutalKicker
import com.example.ui.components.BrutalProgressBar
import com.example.ui.theme.LocalBrutalPalette
import com.example.ui.viewmodel.AppViewModel
import com.example.workers.VideoDownloadWorker
import kotlinx.coroutines.launch
import java.io.File

private enum class LibraryFilter(val label: String) {
    ALL("All"),
    IN_PROGRESS("In Progress"),
    WITH_MP4("Local MP4"),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OfflineCenterScreen(
    viewModel: AppViewModel,
    onNavigateBack: () -> Unit,
    onOpenLesson: (Int) -> Unit,
    onStartAppTour: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val catalog by viewModel.catalog.collectAsStateWithLifecycle()
    val prefs by viewModel.userPrefs.collectAsStateWithLifecycle()
    val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()
    val deviceOnline by viewModel.deviceOnline.collectAsStateWithLifecycle()
    val batteryState by viewModel.batteryState.collectAsStateWithLifecycle()
    val isSyncPausedForBattery by viewModel.isSyncPausedForBattery.collectAsStateWithLifecycle()
    val cachedCount by viewModel.cachedSnippetCount.collectAsStateWithLifecycle()
    val cachedVideos by viewModel.cachedVideos.collectAsStateWithLifecycle()
    val filteredCachedVideos by viewModel.filteredCachedVideos.collectAsStateWithLifecycle()
    val searchQuery by viewModel.offlineSearchQuery.collectAsStateWithLifecycle()
    val localVideos by viewModel.localVideos.collectAsStateWithLifecycle()
    val videoPlaybackMap by viewModel.videoPlaybackMap.collectAsStateWithLifecycle()
    val workInfos by viewModel.downloadWorkInfos.collectAsStateWithLifecycle()
    val refreshWorkInfos by viewModel.metadataRefreshWorkInfos.collectAsStateWithLifecycle()
    val brutal = LocalBrutalPalette.current

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var libraryFilter by remember { mutableStateOf(LibraryFilter.ALL) }
    var hadActiveRefresh by remember { mutableStateOf(false) }

    val activeWork = workInfos.firstOrNull {
        it.state == WorkInfo.State.RUNNING || it.state == WorkInfo.State.ENQUEUED
    }
    val isSyncing = activeWork != null
    val syncProgress = activeWork?.progress?.getInt(VideoDownloadWorker.KEY_PROGRESS, 0) ?: 0

    val activeRefreshWork = refreshWorkInfos.firstOrNull {
        it.state == WorkInfo.State.RUNNING || it.state == WorkInfo.State.ENQUEUED
    }
    val isRefreshing = activeRefreshWork != null

    LaunchedEffect(refreshWorkInfos) {
        if (activeRefreshWork != null) {
            hadActiveRefresh = true
        } else if (hadActiveRefresh) {
            hadActiveRefresh = false
            val latest = refreshWorkInfos.firstOrNull()
            if (latest?.state == WorkInfo.State.SUCCEEDED) {
                val updated = latest.outputData.getInt(VideoDownloadWorker.KEY_UPDATED_COUNT, 0)
                snackbarHostState.showSnackbar("Metadata refreshed via WorkManager ($updated checked).")
            } else if (latest?.state == WorkInfo.State.FAILED) {
                snackbarHostState.showSnackbar("Metadata check failed. Showing cached Room data.")
            }
        }
    }

    val readyVideosCount = cachedVideos.values.count { it.status == "READY" }

    // Combine Room-filtered CachedVideoEntity rows with any matching attached LocalVideoEntity
    val q = searchQuery.trim().lowercase()
    val cachedPositionsInQuery = remember(filteredCachedVideos) {
        filteredCachedVideos.map { it.lessonPosition }.toSet()
    }
    val extraLocalPositions = remember(localVideos, cachedPositionsInQuery, q, catalog.course) {
        localVideos.keys
            .filterNot { cachedPositionsInQuery.contains(it) }
            .filter { pos ->
                if (q.isEmpty()) true
                else {
                    val lesson = catalog.course.lessonsByPosition[pos]
                    val lv = localVideos[pos]
                    pos.toString().contains(q) ||
                        (lesson?.title?.lowercase()?.contains(q) == true) ||
                        (lv?.displayName?.lowercase()?.contains(q) == true)
                }
            }
            .sorted()
    }

    val displayedCachedVideos = remember(filteredCachedVideos, libraryFilter, videoPlaybackMap, localVideos) {
        filteredCachedVideos.filter { cv ->
            val pb = videoPlaybackMap[cv.lessonPosition]
            val posMs = pb?.positionMs ?: cv.lastPositionMs
            val hasMp4 = localVideos.containsKey(cv.lessonPosition) ||
                (!cv.localMediaPath.isNullOrBlank() && File(cv.localMediaPath).exists())
            when (libraryFilter) {
                LibraryFilter.ALL -> true
                LibraryFilter.IN_PROGRESS -> posMs > 1000L && pb?.completed != true
                LibraryFilter.WITH_MP4 -> hasMp4
            }
        }
    }

    val showOfflineBanner = !deviceOnline || prefs.offlineOnlyMode

    fun triggerRefreshCheck() {
        when {
            prefs.offlineOnlyMode -> {
                scope.launch {
                    snackbarHostState.showSnackbar("Offline-only mode is on. Disable it in Settings to refresh metadata.")
                }
            }
            !deviceOnline -> {
                scope.launch {
                    snackbarHostState.showSnackbar("Offline: connect to internet to refresh video metadata.")
                }
            }
            isSyncPausedForBattery -> {
                scope.launch {
                    snackbarHostState.showSnackbar("Sync paused: battery saver active (${batteryState.levelPercent}%).")
                }
            }
            else -> viewModel.refreshOfflineVideoMetadata()
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Subtle, persistent offline connection indicator pinned at the top of the video library
            AnimatedVisibility(
                visible = showOfflineBanner,
                enter = expandVertically(),
                exit = shrinkVertically(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(brutal.sand)
                        .testTag("offline_persistent_banner"),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CloudOff,
                                contentDescription = "Offline mode active",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = if (prefs.offlineOnlyMode) {
                                    "Offline-only mode • Showing saved library"
                                } else {
                                    "Offline mode • Showing cached Room library"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (prefs.offlineOnlyMode) {
                            Text(
                                text = "Settings",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { onOpenSettings() }
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                                    .testTag("offline_banner_settings_link"),
                            )
                        }
                    }
                    HorizontalDivider(thickness = 1.dp, color = brutal.border)
                }
            }

            PullToRefreshBox(
                isRefreshing = isRefreshing,
                onRefresh = { triggerRefreshCheck() },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .testTag("offline_pull_to_refresh"),
            ) {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("offline_list"),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    item {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f),
                            ) {
                                IconButton(
                                    onClick = onNavigateBack,
                                    modifier = Modifier.testTag("offline_back_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                        contentDescription = "Back",
                                    )
                                }
                                Column {
                                    BrutalKicker(text = "WorkManager + Room Cache")
                                    Text(
                                        text = "Offline Video Library",
                                        style = MaterialTheme.typography.headlineMedium,
                                    )
                                }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = { triggerRefreshCheck() },
                                    modifier = Modifier.testTag("offline_refresh_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Refresh,
                                        contentDescription = "Refresh video metadata",
                                    )
                                }
                                IconButton(
                                    onClick = onOpenSettings,
                                    modifier = Modifier.testTag("offline_settings_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Settings,
                                        contentDescription = "Open Settings",
                                    )
                                }
                            }
                        }
                    }

                // Bundled Offline Content Card
                item {
                    BrutalCard(
                        containerColor = MaterialTheme.colorScheme.surface,
                        testTag = "offline_bundled_card",
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            BrutalKicker(text = "Built-In Offline Content")
                            BrutalBadge(
                                text = if (isOnline) "ONLINE" else "OFFLINE READY",
                                backgroundColor = brutal.successContainer,
                                textColor = brutal.success,
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "${catalog.course.lessons.size} Lessons • ${catalog.fullBook.sumOf { it.chapters.size }} Book Chapters • ${catalog.rustlings.sumOf { it.exercises.size }} Drills",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Pull down anytime to check for new YouTube video metadata updates via WorkManager.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                // WorkManager Background Sync Card
                item {
                    BrutalCard(
                        containerColor = MaterialTheme.colorScheme.surface,
                        testTag = "offline_pack_card",
                    ) {
                        BrutalKicker(text = "Background Sync (WorkManager + OkHttp)")
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "$readyVideosCount / ${catalog.course.lessons.size} videos cached • $cachedCount code listings",
                            style = MaterialTheme.typography.titleMedium,
                        )

                        if (isSyncPausedForBattery) {
                            Spacer(Modifier.height(8.dp))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(brutal.highlight.copy(alpha = 0.25f))
                                    .padding(horizontal = 10.dp, vertical = 8.dp)
                                    .testTag("offline_battery_paused_notice"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.BatterySaver,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = "Sync paused by Battery Saver (${batteryState.levelPercent}% battery).",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        } else if (isSyncing) {
                            Spacer(Modifier.height(10.dp))
                            BrutalProgressBar(
                                progress = (syncProgress / 100f).coerceIn(0.05f, 1f),
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = if (isRefreshing) "Checking for metadata updates ($syncProgress%)..."
                                else "Background sync running ($syncProgress%)...",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }

                        Spacer(Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (isSyncing && !isSyncPausedForBattery) {
                                BrutalButton(
                                    text = "Cancel Sync",
                                    onClick = { viewModel.cancelOfflineDownloads() },
                                    containerColor = brutal.sand,
                                    contentColor = MaterialTheme.colorScheme.onSurface,
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Rounded.Cancel,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    },
                                    modifier = Modifier.weight(1f),
                                    testTag = "offline_cancel_sync_button",
                                )
                            } else {
                                BrutalButton(
                                    text = if (isSyncPausedForBattery) "Paused (Low Battery)" else "Sync All Offline",
                                    onClick = {
                                        if (isSyncPausedForBattery) {
                                            scope.launch {
                                                snackbarHostState.showSnackbar("Battery low: sync paused by Battery Saver in Settings.")
                                            }
                                        } else {
                                            viewModel.enqueueBatchOfflineSync()
                                        }
                                    },
                                    enabled = isOnline && !isSyncPausedForBattery,
                                    leadingIcon = {
                                        Icon(
                                            imageVector = if (isSyncPausedForBattery) Icons.Rounded.BatterySaver else Icons.Rounded.CloudDownload,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onPrimary,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    },
                                    modifier = Modifier.weight(1f),
                                    testTag = "offline_download_pack_button",
                                )
                            }
                            if (cachedCount > 0 || readyVideosCount > 0) {
                                BrutalButton(
                                    text = "Clear Cache",
                                    onClick = {
                                        viewModel.clearCachedSnippets()
                                        viewModel.clearAllCachedVideos()
                                    },
                                    containerColor = brutal.sand,
                                    contentColor = MaterialTheme.colorScheme.onSurface,
                                    testTag = "offline_clear_cache_button",
                                )
                            }
                        }
                    }
                }

                // Room Search & Filter Card for Offline Video Library
                item {
                    BrutalCard(
                        containerColor = MaterialTheme.colorScheme.surface,
                        testTag = "offline_search_card",
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            BrutalKicker(text = "Saved Videos (${cachedVideos.size + extraLocalPositions.size})")
                            Text(
                                text = "Room SQL Filter",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { viewModel.setOfflineSearchQuery(it) },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            placeholder = { Text("Search saved video titles, authors, topics...") },
                            leadingIcon = {
                                Icon(Icons.Rounded.Search, contentDescription = "Search cached videos")
                            },
                            trailingIcon = {
                                if (searchQuery.isNotEmpty()) {
                                    IconButton(
                                        onClick = { viewModel.setOfflineSearchQuery("") },
                                        modifier = Modifier.testTag("offline_search_clear"),
                                    ) {
                                        Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                                    }
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("offline_search_input"),
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            LibraryFilter.entries.forEach { f ->
                                BrutalChip(
                                    text = f.label,
                                    selected = libraryFilter == f,
                                    onClick = { libraryFilter = f },
                                    testTag = "offline_filter_${f.name.lowercase()}",
                                )
                            }
                        }
                    }
                }

                if (displayedCachedVideos.isEmpty() && extraLocalPositions.isEmpty()) {
                    item {
                        BrutalCard(
                            containerColor = MaterialTheme.colorScheme.surface,
                            testTag = "offline_empty_library_card",
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.VideoLibrary,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                                Column {
                                    Text(
                                        text = if (searchQuery.isNotBlank()) "No cached videos match \"$searchQuery\""
                                        else "No saved videos in Room yet",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    )
                                    Text(
                                        text = if (searchQuery.isNotBlank()) "Try a different keyword or clear the search filter."
                                        else "Tap Sync All Offline, pull down to refresh metadata, or Save Offline on any lesson.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }

                items(displayedCachedVideos, key = { "cached_${it.lessonPosition}" }) { cv ->
                    val pos = cv.lessonPosition
                    OfflineVideoLibraryRow(
                        lessonPosition = pos,
                        cachedVideo = cv,
                        localVideo = localVideos[pos],
                        playback = videoPlaybackMap[pos],
                        fallbackTitle = catalog.course.lessonsByPosition[pos]?.title ?: "Lesson #$pos",
                        fallbackDurationSec = catalog.course.lessonsByPosition[pos]?.durationSec ?: 0,
                        onOpen = { onOpenLesson(pos) },
                        onDelete = {
                            viewModel.deleteCachedVideo(pos)
                            viewModel.removeLocalVideo(pos)
                        },
                    )
                }

                items(extraLocalPositions, key = { "local_$it" }) { pos ->
                    val lv = localVideos[pos]
                    if (lv != null) {
                        OfflineVideoLibraryRow(
                            lessonPosition = pos,
                            cachedVideo = null,
                            localVideo = lv,
                            playback = videoPlaybackMap[pos],
                            fallbackTitle = catalog.course.lessonsByPosition[pos]?.title ?: "Lesson #$pos",
                            fallbackDurationSec = catalog.course.lessonsByPosition[pos]?.durationSec ?: 0,
                            onOpen = { onOpenLesson(pos) },
                            onDelete = { viewModel.removeLocalVideo(pos) },
                        )
                    }
                }

                // Settings & App Tour Shortcut
                item {
                    BrutalCard(
                        containerColor = MaterialTheme.colorScheme.surface,
                        testTag = "offline_settings_card",
                    ) {
                        BrutalKicker(text = "Preferences & Guide")
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Manage Offline-Only Mode, Battery Saver sync pause, Wi-Fi downloads, and appearance in Settings.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            BrutalButton(
                                text = "Open Settings",
                                onClick = onOpenSettings,
                                containerColor = brutal.sand,
                                contentColor = MaterialTheme.colorScheme.onSurface,
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.Settings,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                },
                                modifier = Modifier.weight(1f),
                                testTag = "offline_open_settings_button",
                            )
                            BrutalButton(
                                text = "App Tour",
                                onClick = onStartAppTour,
                                containerColor = brutal.highlight,
                                contentColor = Color(0xFF211B14),
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.Explore,
                                        contentDescription = null,
                                        tint = Color(0xFF211B14),
                                        modifier = Modifier.size(18.dp),
                                    )
                                },
                                modifier = Modifier.weight(1f),
                                testTag = "offline_replay_tour_button",
                            )
                        }
                    }
                }
            }
        }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(12.dp),
        )
    }
}

@Composable
private fun OfflineVideoLibraryRow(
    lessonPosition: Int,
    cachedVideo: CachedVideoEntity?,
    localVideo: LocalVideoEntity?,
    playback: VideoPlaybackEntity?,
    fallbackTitle: String,
    fallbackDurationSec: Int,
    onOpen: () -> Unit,
    onDelete: () -> Unit,
) {
    val brutal = LocalBrutalPalette.current
    val thumbBitmap = remember(cachedVideo?.localThumbnailPath) {
        cachedVideo?.localThumbnailPath?.let { path ->
            runCatching { BitmapFactory.decodeFile(path) }.getOrNull()
        }
    }

    val posMs = playback?.positionMs ?: cachedVideo?.lastPositionMs ?: 0L
    val durMs = playback?.durationMs?.takeIf { it > 0L }
        ?: cachedVideo?.durationMs?.takeIf { it > 0L }
        ?: (fallbackDurationSec * 1000L)
    val isWatched = playback?.completed == true
    val hasResume = posMs > 1000L && !isWatched
    val progressRatio = when {
        isWatched -> 1f
        durMs > 0L -> (posMs.toFloat() / durMs.toFloat()).coerceIn(0f, 1f)
        else -> 0f
    }

    val hasLocalMp4 = localVideo != null ||
        (!cachedVideo?.localMediaPath.isNullOrBlank() && File(cachedVideo!!.localMediaPath!!).exists())

    BrutalCard(
        containerColor = MaterialTheme.colorScheme.surface,
        shadowOffset = 3.dp,
        contentPadding = PaddingValues(12.dp),
        onClick = onOpen,
        testTag = "offline_video_item_$lessonPosition",
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.Top,
        ) {
            val thumbShape = RoundedCornerShape(12.dp)
            Box(
                modifier = Modifier
                    .width(96.dp)
                    .height(58.dp)
                    .clip(thumbShape)
                    .background(Color(0xFF28221C))
                    .border(1.dp, brutal.border, thumbShape),
                contentAlignment = Alignment.Center,
            ) {
                if (thumbBitmap != null) {
                    Image(
                        bitmap = thumbBitmap.asImageBitmap(),
                        contentDescription = cachedVideo?.title ?: fallbackTitle,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        tint = Color(0xFFF2D04E),
                    )
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "LESSON #$lessonPosition",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    BrutalBadge(
                        text = when {
                            isWatched -> "WATCHED ✓"
                            hasLocalMp4 -> "MP4 READY"
                            cachedVideo?.status == "READY" -> "METADATA"
                            else -> cachedVideo?.status ?: "LOCAL"
                        },
                        backgroundColor = if (isWatched || hasLocalMp4 || cachedVideo?.status == "READY") {
                            brutal.successContainer
                        } else {
                            brutal.sand
                        },
                        textColor = if (isWatched || hasLocalMp4 || cachedVideo?.status == "READY") {
                            brutal.success
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                    )
                }
                Spacer(Modifier.height(3.dp))
                Text(
                    text = cachedVideo?.title?.ifBlank { fallbackTitle } ?: fallbackTitle,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = localVideo?.displayName
                        ?: (cachedVideo?.authorName?.ifBlank { "Francesco Ciulla" } ?: "Local video"),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        if (posMs > 0L || isWatched) {
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (isWatched) {
                        "Completed"
                    } else {
                        "Resume at ${formatDuration((posMs / 1000L).toInt())}" +
                            if (durMs > 0L) " / ${formatDuration((durMs / 1000L).toInt())}" else ""
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isWatched) brutal.success else MaterialTheme.colorScheme.primary,
                )
            }
            Spacer(Modifier.height(4.dp))
            BrutalProgressBar(progress = progressRatio, height = 6.dp)
        }

        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            BrutalChip(
                text = if (hasResume) "Resume" else "Open",
                selected = hasResume,
                onClick = onOpen,
                modifier = Modifier.weight(1f),
                testTag = "offline_video_open_$lessonPosition",
            )
            BrutalChip(
                text = "Delete",
                onClick = onDelete,
                testTag = "offline_video_delete_$lessonPosition",
            )
        }
    }
}
