package com.example.ui.screens

import android.content.Intent
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BatterySaver
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.components.BrutalBadge
import com.example.ui.components.BrutalButton
import com.example.ui.components.BrutalCard
import com.example.ui.components.BrutalChip
import com.example.ui.components.BrutalKicker
import com.example.ui.theme.LocalBrutalPalette
import com.example.ui.viewmodel.AppViewModel

@Composable
fun SettingsScreen(
    viewModel: AppViewModel,
    onNavigateBack: () -> Unit,
    onOpenOfflineLibrary: () -> Unit,
    onStartAppTour: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val prefs by viewModel.userPrefs.collectAsStateWithLifecycle()
    val batteryState by viewModel.batteryState.collectAsStateWithLifecycle()
    val isSyncPausedForBattery by viewModel.isSyncPausedForBattery.collectAsStateWithLifecycle()
    val deviceOnline by viewModel.deviceOnline.collectAsStateWithLifecycle()
    val catalog by viewModel.catalog.collectAsStateWithLifecycle()
    val lessonProgress by viewModel.lessonProgress.collectAsStateWithLifecycle()
    val readBookSlugs by viewModel.readBookSlugs.collectAsStateWithLifecycle()
    val doneRustlings by viewModel.doneRustlingsSlugs.collectAsStateWithLifecycle()
    val streak by viewModel.streakSummary.collectAsStateWithLifecycle()
    val brutal = LocalBrutalPalette.current

    var showResetConfirm by remember { mutableStateOf(false) }

    if (showResetConfirm) {
        AlertDialog(
            onDismissRequest = { showResetConfirm = false },
            title = { Text("Reset All Local Progress?") },
            text = {
                Text(
                    "This clears all completed lessons, book chapters, Rustlings progress, " +
                        "video resume timestamps, and saved code drafts on this device."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.resetAllProgress()
                        showResetConfirm = false
                    },
                    modifier = Modifier.testTag("settings_confirm_reset_button"),
                ) {
                    Text("Reset", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetConfirm = false }) {
                    Text("Cancel")
                }
            },
        )
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("settings_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Header
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                IconButton(
                    onClick = onNavigateBack,
                    modifier = Modifier.testTag("settings_back_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    BrutalKicker(text = "Preferences & Power")
                    Text(
                        text = "Settings",
                        style = MaterialTheme.typography.headlineMedium,
                    )
                }
            }
        }

        // Appearance
        item {
            BrutalCard(
                containerColor = MaterialTheme.colorScheme.surface,
                testTag = "settings_appearance_card",
            ) {
                BrutalKicker(text = "Appearance")
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(
                            imageVector = if (prefs.isDarkMode) Icons.Rounded.DarkMode else Icons.Rounded.LightMode,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Column {
                            Text(
                                text = "Dark Theme",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            )
                            Text(
                                text = if (prefs.isDarkMode) "Dark terminal theme active" else "Warm paper light theme active",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Switch(
                        checked = prefs.isDarkMode,
                        onCheckedChange = { viewModel.setDarkMode(it) },
                        modifier = Modifier.testTag("settings_dark_mode_switch"),
                    )
                }
            }
        }

        // Connection & Battery Saver
        item {
            BrutalCard(
                containerColor = MaterialTheme.colorScheme.surface,
                testTag = "settings_power_network_card",
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    BrutalKicker(text = "Offline & Battery Saver")
                    BrutalBadge(
                        text = when {
                            isSyncPausedForBattery -> "LOW BATTERY • PAUSED"
                            batteryState.isCharging -> "CHARGING ${batteryState.levelPercent}%"
                            else -> "BATTERY ${batteryState.levelPercent}%"
                        },
                        backgroundColor = if (isSyncPausedForBattery) brutal.highlight else brutal.successContainer,
                        textColor = if (isSyncPausedForBattery) Color(0xFF211B14) else brutal.success,
                    )
                }
                Spacer(Modifier.height(10.dp))

                // Offline-Only Mode
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CloudOff,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Column {
                            Text(
                                text = "Offline-Only Mode",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            )
                            Text(
                                text = if (prefs.offlineOnlyMode) {
                                    "Network requests disabled • Showing cached content"
                                } else if (!deviceOnline) {
                                    "Device is currently offline"
                                } else {
                                    "Stay strictly offline even when connected"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Switch(
                        checked = prefs.offlineOnlyMode,
                        onCheckedChange = { viewModel.setOfflineOnlyMode(it) },
                        modifier = Modifier.testTag("settings_offline_only_switch"),
                    )
                }

                Spacer(Modifier.height(12.dp))

                // Battery Saver Mode
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(
                            imageVector = if (batteryState.isCharging) {
                                Icons.Rounded.BatteryChargingFull
                            } else {
                                Icons.Rounded.BatterySaver
                            },
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Column {
                            Text(
                                text = "Battery Saver Sync Pause",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            )
                            Text(
                                text = "Pause background WorkManager sync tasks when battery is low (≤20%) or Power Saver is on.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Switch(
                        checked = prefs.batterySaverEnabled,
                        onCheckedChange = { viewModel.setBatterySaverEnabled(it) },
                        modifier = Modifier.testTag("settings_battery_saver_switch"),
                    )
                }

                Spacer(Modifier.height(12.dp))

                // Wi-Fi Only Downloads
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Wifi,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Column {
                            Text(
                                text = "Wi-Fi Only Background Sync",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            )
                            Text(
                                text = "Wait for unmetered Wi-Fi before caching video metadata and offline packs.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Switch(
                        checked = prefs.syncOnWifiOnly,
                        onCheckedChange = { viewModel.setSyncOnWifiOnly(it) },
                        modifier = Modifier.testTag("settings_wifi_only_switch"),
                    )
                }
            }
        }

        // Learning Defaults
        item {
            BrutalCard(
                containerColor = MaterialTheme.colorScheme.surface,
                testTag = "settings_learning_defaults_card",
            ) {
                BrutalKicker(text = "Learning Defaults")
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Rust Book Mode",
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                )
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BrutalChip(
                        text = "Full Book",
                        selected = prefs.bookEdition == "full",
                        onClick = { viewModel.setBookEdition("full") },
                        testTag = "settings_book_full",
                    )
                    BrutalChip(
                        text = "Condensed",
                        selected = prefs.bookEdition == "condensed",
                        onClick = { viewModel.setBookEdition("condensed") },
                        testTag = "settings_book_condensed",
                    )
                }

                Spacer(Modifier.height(12.dp))
                Text(
                    text = "Sandbox Rust Channel & Edition",
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                )
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf("stable", "beta", "nightly").forEach { channel ->
                        BrutalChip(
                            text = channel.replaceFirstChar { it.uppercase() },
                            selected = prefs.playgroundChannel == channel,
                            onClick = { viewModel.setPlaygroundChannel(channel) },
                            testTag = "settings_channel_$channel",
                        )
                    }
                    listOf("2021", "2024").forEach { edition ->
                        BrutalChip(
                            text = "Rust $edition",
                            selected = prefs.playgroundEdition == edition,
                            onClick = { viewModel.setPlaygroundEdition(edition) },
                            testTag = "settings_edition_$edition",
                        )
                    }
                }
            }
        }

        // Library, Tour, Share & Reset
        item {
            BrutalCard(
                containerColor = MaterialTheme.colorScheme.surface,
                testTag = "settings_actions_card",
            ) {
                BrutalKicker(text = "Tools & Share")
                Spacer(Modifier.height(10.dp))

                BrutalButton(
                    text = "Open Offline Video Library",
                    onClick = onOpenOfflineLibrary,
                    containerColor = brutal.sand,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.VideoLibrary,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                    },
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "settings_open_offline_library_button",
                )

                Spacer(Modifier.height(10.dp))
                BrutalButton(
                    text = "Share GetRustyNow & Progress",
                    onClick = {
                        val completedLessons = lessonProgress.values.count { it.completed }
                        val totalLessons = catalog.course.lessons.size.coerceAtLeast(50)
                        val shareBody = buildString {
                            appendLine("Learning Rust offline with GetRustyNow!")
                            appendLine("• Lessons: $completedLessons / $totalLessons")
                            appendLine("• Rust Book Chapters Read: ${readBookSlugs.size}")
                            appendLine("• Rustlings Solved: ${doneRustlings.size}")
                            if (streak.streak > 0) {
                                appendLine("• Current Streak: ${streak.streak} day(s)")
                            }
                            append("Official Rust Book: https://doc.rust-lang.org/book/")
                        }
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_SUBJECT, "GetRustyNow — Learn Rust Offline")
                            putExtra(Intent.EXTRA_TEXT, shareBody)
                        }
                        context.startActivity(Intent.createChooser(intent, "Share GetRustyNow"))
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Share,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(18.dp),
                        )
                    },
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "settings_share_app_button",
                )

                Spacer(Modifier.height(10.dp))
                BrutalButton(
                    text = "Replay First-Timer App Tour",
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
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "settings_replay_tour_button",
                )

                Spacer(Modifier.height(10.dp))
                BrutalButton(
                    text = "Reset All Local Progress",
                    onClick = { showResetConfirm = true },
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = Color.White,
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.DeleteForever,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(18.dp),
                        )
                    },
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "settings_reset_progress_button",
                )
            }
        }

        // About & Official Reference
        item {
            val versionName = remember {
                runCatching {
                    context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "1.0.0"
                }.getOrDefault("1.0.0")
            }
            BrutalCard(
                containerColor = MaterialTheme.colorScheme.surface,
                testTag = "settings_about_card",
            ) {
                BrutalKicker(text = "About GetRustyNow")
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Version $versionName • Offline-First Rust Companion",
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Includes 50 video lessons, The Rust Programming Language Book, Rustlings drills, and the Rust Sandbox.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(10.dp))
                BrutalButton(
                    text = "Official Rust Book (doc.rust-lang.org)",
                    onClick = { uriHandler.openUri("https://doc.rust-lang.org/book/") },
                    containerColor = brutal.sand,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                    },
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "settings_official_book_link",
                )
            }
        }
    }
}
