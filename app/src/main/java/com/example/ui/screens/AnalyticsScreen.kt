package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.formatTotalHours
import com.example.ui.components.BrutalBadge
import com.example.ui.components.BrutalCard
import com.example.ui.components.BrutalChip
import com.example.ui.components.BrutalKicker
import com.example.ui.components.BrutalProgressBar
import com.example.ui.components.BrutalStatCard
import com.example.ui.theme.LocalBrutalPalette
import com.example.ui.viewmodel.AppViewModel

@Composable
fun AnalyticsScreen(
    viewModel: AppViewModel,
    onNavigateBack: () -> Unit,
    onOpenLesson: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val catalog by viewModel.catalog.collectAsStateWithLifecycle()
    val lessonProgress by viewModel.lessonProgress.collectAsStateWithLifecycle()
    val readBook by viewModel.readBookSlugs.collectAsStateWithLifecycle()
    val doneRustlings by viewModel.doneRustlingsSlugs.collectAsStateWithLifecycle()
    val streak by viewModel.streakSummary.collectAsStateWithLifecycle()
    val brutal = LocalBrutalPalette.current

    var showConcepts by remember { mutableStateOf(false) }

    val totalLessons = catalog.course.lessons.size.coerceAtLeast(1)
    val completedRows = lessonProgress.values.filter { it.completed }
    val completedCount = completedRows.size
    val watchedSec = completedRows.sumOf { catalog.course.lessonsByPosition[it.position]?.durationSec ?: 0 }
    val totalChallenges = catalog.course.lessons.count { it.meta?.challenge != null }.coerceAtLeast(1)
    val passedChallenges = lessonProgress.values.count { it.challengePassed }

    val understandings = completedRows.mapNotNull { it.understanding }
    val confidences = completedRows.mapNotNull { it.confidence }
    val avgUnderstanding = if (understandings.isNotEmpty()) "%.1f".format(understandings.average()) else "--"
    val avgConfidence = if (confidences.isNotEmpty()) "%.1f".format(confidences.average()) else "--"

    val revisitLessons = completedRows
        .filter { !it.confusion.isNullOrBlank() || (it.confidence != null && it.confidence <= 2) }
        .mapNotNull { row -> catalog.course.lessonsByPosition[row.position]?.let { it to row } }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                IconButton(
                    onClick = onNavigateBack,
                    modifier = Modifier.testTag("analytics_back_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                    )
                }
                Column {
                    BrutalKicker(text = "Progress & Mastery")
                    Text(
                        text = "Learning Analytics",
                        style = MaterialTheme.typography.headlineMedium,
                    )
                }
            }
        }

        // Key Stats Grid
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    BrutalStatCard(
                        label = "Streak",
                        value = "${streak.streak}d",
                        sublabel = "Best ${streak.longestStreak}d",
                        accentColor = brutal.highlight,
                        modifier = Modifier.weight(1f),
                    )
                    BrutalStatCard(
                        label = "Lessons",
                        value = "$completedCount/$totalLessons",
                        sublabel = formatTotalHours(watchedSec),
                        modifier = Modifier.weight(1f),
                    )
                    BrutalStatCard(
                        label = "Checks",
                        value = "$passedChallenges/$totalChallenges",
                        sublabel = "Challenges",
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    BrutalStatCard(
                        label = "Rustlings",
                        value = "${doneRustlings.size}",
                        sublabel = "of ${catalog.rustlings.sumOf { it.exercises.size }}",
                        modifier = Modifier.weight(1f),
                    )
                    BrutalStatCard(
                        label = "Book",
                        value = "${readBook.size}",
                        sublabel = "Chapters read",
                        modifier = Modifier.weight(1f),
                    )
                    BrutalStatCard(
                        label = "Clarity",
                        value = avgUnderstanding,
                        sublabel = "Conf $avgConfidence/5",
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        // 28-Day Heatmap
        item {
            BrutalCard(
                containerColor = MaterialTheme.colorScheme.surface,
                testTag = "analytics_heatmap_card",
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    BrutalKicker(text = "Last 28 Days Activity")
                    Text(
                        text = "${streak.totalActiveDays} active days",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.height(10.dp))
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    streak.last28Days.chunked(7).forEach { week ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            week.forEach { day ->
                                val bg = when {
                                    day.count >= 3 -> MaterialTheme.colorScheme.primary
                                    day.count == 2 -> MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)
                                    day.count == 1 -> brutal.highlight
                                    else -> brutal.sand
                                }
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(28.dp)
                                        .background(bg)
                                        .border(1.5.dp, brutal.border),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = day.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (day.count >= 2) Color.White else Color(0xFF211B14),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Topics to Revisit
        if (revisitLessons.isNotEmpty()) {
            item {
                BrutalCard(
                    containerColor = brutal.highlight.copy(alpha = 0.25f),
                    testTag = "analytics_revisit_card",
                ) {
                    BrutalKicker(text = "Topics to Revisit (${revisitLessons.size})")
                    Spacer(Modifier.height(8.dp))
                    revisitLessons.forEach { (lesson, prog) ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenLesson(lesson.position) }
                                .padding(vertical = 6.dp),
                        ) {
                            Text(
                                text = "#${lesson.position} ${lesson.title}",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                            )
                            if (!prog.confusion.isNullOrBlank()) {
                                Text(
                                    text = "Note: ${prog.confusion}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }

        // 12-Module Mastery Breakdown
        item {
            BrutalCard(
                containerColor = MaterialTheme.colorScheme.surface,
                testTag = "analytics_modules_card",
            ) {
                BrutalKicker(text = "Course Module Mastery")
                Spacer(Modifier.height(10.dp))
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    catalog.course.modules.forEach { mod ->
                        val done = mod.positions.count { lessonProgress[it]?.completed == true }
                        val pct = if (mod.positions.isNotEmpty()) done.toFloat() / mod.positions.size else 0f
                        Column {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = "M%02d ${mod.title}".format(mod.n),
                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    text = "$done/${mod.positions.size}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                            Spacer(Modifier.height(4.dp))
                            BrutalProgressBar(progress = pct, height = 8.dp)
                        }
                    }
                }
            }
        }

        // Expandable Concept Coverage
        item {
            BrutalCard(containerColor = MaterialTheme.colorScheme.surface) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    BrutalKicker(text = "Concept Coverage")
                    BrutalChip(
                        text = if (showConcepts) "Hide" else "Show All",
                        onClick = { showConcepts = !showConcepts },
                        testTag = "analytics_concepts_toggle",
                    )
                }
                if (showConcepts) {
                    Spacer(Modifier.height(10.dp))
                    val concepts = catalog.course.lessons.flatMap { lesson ->
                        val isDone = lessonProgress[lesson.position]?.completed == true
                        lesson.meta?.concepts.orEmpty().map { Triple(lesson.position, it, isDone) }
                    }
                    concepts.take(40).forEach { (pos, concept, isDone) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 3.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "#$pos $concept",
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f),
                            )
                            BrutalBadge(
                                text = if (isDone) "LEARNED" else "QUEUED",
                                backgroundColor = if (isDone) brutal.successContainer else brutal.sand,
                                textColor = if (isDone) brutal.success else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}
