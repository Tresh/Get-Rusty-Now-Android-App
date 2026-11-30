package com.example.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.DownloadForOffline
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.School
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.formatDuration
import com.example.ui.components.BrutalButton
import com.example.ui.components.BrutalCard
import com.example.ui.components.BrutalChip
import com.example.ui.components.BrutalProgressBar
import com.example.ui.components.CrabLogoMark
import com.example.ui.theme.LocalBrutalPalette
import com.example.ui.viewmodel.AppViewModel

@Composable
fun DashboardScreen(
    viewModel: AppViewModel,
    onOpenCourse: () -> Unit,
    onOpenLesson: (Int) -> Unit,
    onOpenBook: () -> Unit,
    onOpenRustlings: () -> Unit,
    onOpenPlayground: () -> Unit,
    onOpenAnalytics: () -> Unit,
    onOpenOfflineCenter: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val catalog by viewModel.catalog.collectAsStateWithLifecycle()
    val lessonProgress by viewModel.lessonProgress.collectAsStateWithLifecycle()
    val readBook by viewModel.readBookSlugs.collectAsStateWithLifecycle()
    val doneRustlings by viewModel.doneRustlingsSlugs.collectAsStateWithLifecycle()
    val streak by viewModel.streakSummary.collectAsStateWithLifecycle()
    val brutal = LocalBrutalPalette.current

    val totalLessons = catalog.course.lessons.size.coerceAtLeast(1)
    val completedLessons = lessonProgress.values.count { it.completed }
    val nextLesson = catalog.course.lessons.firstOrNull { lessonProgress[it.position]?.completed != true }
        ?: catalog.course.lessons.firstOrNull()

    val totalBook = if (catalog.fullBook.isNotEmpty()) {
        catalog.fullBook.sumOf { it.chapters.size }
    } else 102
    val totalRustlings = catalog.rustlings.sumOf { it.exercises.size }.coerceAtLeast(1)

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        // 1. Calm Friendly Welcome + Single Next Step
        item {
            BrutalCard(
                containerColor = MaterialTheme.colorScheme.surface,
                contentPadding = PaddingValues(20.dp),
                testTag = "dashboard_hero_card",
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    CrabLogoMark(size = 52.dp)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (completedLessons == 0) "Start your Rust journey" else "Welcome back",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        )
                        Text(
                            text = "$completedLessons of $totalLessons lessons finished",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                if (nextLesson != null) {
                    Spacer(Modifier.height(18.dp))
                    Text(
                        text = "Step ${nextLesson.position} • ${formatDuration(nextLesson.durationSec)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = nextLesson.title,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(14.dp))
                    BrutalButton(
                        text = if (completedLessons == 0) "Start Lesson 1" else "Continue Lesson",
                        onClick = { onOpenLesson(nextLesson.position) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(20.dp),
                            )
                        },
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "dashboard_continue_button",
                    )
                }
            }
        }

        // 2. Simple 2x2 Learning Areas (Soft pastel circles, no heavy borders)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    TrackTile(
                        title = "Lessons",
                        subtitle = "$completedLessons / $totalLessons done",
                        progress = completedLessons.toFloat() / totalLessons,
                        icon = Icons.Rounded.School,
                        iconTint = Color(0xFFE05324),
                        iconBg = Color(0xFFE05324).copy(alpha = 0.12f),
                        onClick = onOpenCourse,
                        modifier = Modifier.weight(1f),
                        testTag = "track_course_card",
                    )
                    TrackTile(
                        title = "Puzzles",
                        subtitle = "${doneRustlings.size} / $totalRustlings solved",
                        progress = doneRustlings.size.toFloat() / totalRustlings,
                        icon = Icons.Rounded.Extension,
                        iconTint = Color(0xFF1E8759),
                        iconBg = Color(0xFF1E8759).copy(alpha = 0.12f),
                        onClick = onOpenRustlings,
                        modifier = Modifier.weight(1f),
                        testTag = "track_rustlings_card",
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    TrackTile(
                        title = "Book",
                        subtitle = "${readBook.size} / $totalBook read",
                        progress = readBook.size.toFloat() / totalBook.coerceAtLeast(1),
                        icon = Icons.AutoMirrored.Rounded.MenuBook,
                        iconTint = Color(0xFF2563EB),
                        iconBg = Color(0xFF2563EB).copy(alpha = 0.12f),
                        onClick = onOpenBook,
                        modifier = Modifier.weight(1f),
                        testTag = "track_book_card",
                    )
                    TrackTile(
                        title = "Sandbox",
                        subtitle = "Try writing code",
                        progress = 1f,
                        icon = Icons.Rounded.Code,
                        iconTint = Color(0xFF9333EA),
                        iconBg = Color(0xFF9333EA).copy(alpha = 0.12f),
                        onClick = onOpenPlayground,
                        modifier = Modifier.weight(1f),
                        testTag = "track_playground_card",
                    )
                }
            }
        }

        // 3. Calm Streak Row + Stats Shortcut
        item {
            BrutalCard(
                containerColor = MaterialTheme.colorScheme.surface,
                contentPadding = PaddingValues(16.dp),
                testTag = "dashboard_streak_card",
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(brutal.highlight),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.LocalFireDepartment,
                                contentDescription = "Daily streak",
                                tint = Color(0xFFD97706),
                                modifier = Modifier.size(22.dp),
                            )
                        }
                        Column {
                            Text(
                                text = "${streak.streak} Day Streak",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            )
                            Text(
                                text = "Best ${streak.longestStreak} days",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    BrutalChip(
                        text = "Stats",
                        onClick = onOpenAnalytics,
                        testTag = "dashboard_stats_button",
                    )
                }
            }
        }

        // 4. Clean Offline Library Link
        item {
            BrutalCard(
                containerColor = brutal.sand,
                contentPadding = PaddingValues(16.dp),
                onClick = onOpenOfflineCenter,
                testTag = "dashboard_offline_pack_button",
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DownloadForOffline,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        Column {
                            Text(
                                text = "Offline Videos & Notes",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            )
                            Text(
                                text = "Search & manage saved lessons",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun TrackTile(
    title: String,
    subtitle: String,
    progress: Float,
    icon: ImageVector,
    iconTint: Color,
    iconBg: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String,
) {
    BrutalCard(
        modifier = modifier,
        onClick = onClick,
        contentPadding = PaddingValues(16.dp),
        testTag = testTag,
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(iconBg),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = iconTint,
                modifier = Modifier.size(20.dp),
            )
        }
        Spacer(Modifier.height(12.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            maxLines = 1,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(10.dp))
        BrutalProgressBar(progress = progress, height = 6.dp, fillColor = iconTint)
    }
}
