package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.formatDuration
import com.example.ui.components.BrutalCard
import com.example.ui.components.BrutalChip
import com.example.ui.components.BrutalKicker
import com.example.ui.components.BrutalProgressBar
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalBrutalPalette
import com.example.ui.viewmodel.AppViewModel

private enum class CourseFilter(val label: String) {
    ALL("All"),
    REMAINING("Remaining"),
    CHALLENGES("Code Checks"),
    OFFLINE("Offline Ready"),
}

@Composable
fun CourseScreen(
    viewModel: AppViewModel,
    onOpenLesson: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val catalog by viewModel.catalog.collectAsStateWithLifecycle()
    val progress by viewModel.lessonProgress.collectAsStateWithLifecycle()
    val localVideos by viewModel.localVideos.collectAsStateWithLifecycle()
    val cachedVideos by viewModel.cachedVideos.collectAsStateWithLifecycle()
    val brutal = LocalBrutalPalette.current

    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(CourseFilter.ALL) }

    val activeModuleNumber = remember(catalog.course, progress) {
        val nextPos = catalog.course.lessons.firstOrNull { progress[it.position]?.completed != true }?.position ?: 1
        catalog.course.modules.firstOrNull { nextPos in it.positions }?.n ?: 1
    }
    var expandedModules by remember { mutableStateOf(setOf(activeModuleNumber)) }
    LaunchedEffect(activeModuleNumber) {
        if (expandedModules.isEmpty()) expandedModules = setOf(activeModuleNumber)
    }

    val totalLessons = catalog.course.lessons.size.coerceAtLeast(1)
    val completedCount = progress.values.count { it.completed }

    val filteredModules = remember(catalog, query, filter, progress, localVideos, cachedVideos) {
        val q = query.trim().lowercase()
        catalog.course.modules.mapNotNull { mod ->
            val lessons = mod.positions.mapNotNull { catalog.course.lessonsByPosition[it] }
                .filter { lesson ->
                    val matchesQuery = q.isEmpty() ||
                        lesson.title.lowercase().contains(q) ||
                        (lesson.meta?.concepts?.any { it.lowercase().contains(q) } == true)
                    val matchesFilter = when (filter) {
                        CourseFilter.ALL -> true
                        CourseFilter.REMAINING -> progress[lesson.position]?.completed != true
                        CourseFilter.CHALLENGES -> lesson.meta?.challenge != null
                        CourseFilter.OFFLINE -> localVideos.containsKey(lesson.position) ||
                            cachedVideos[lesson.position]?.status == "READY"
                    }
                    matchesQuery && matchesFilter
                }
            if (lessons.isEmpty()) null else mod to lessons
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("course_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            BrutalCard(
                containerColor = MaterialTheme.colorScheme.surface,
                contentPadding = PaddingValues(14.dp),
                testTag = "course_summary_card",
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        BrutalKicker(text = "12 Modules • 54 Lessons")
                        Text(
                            text = "$completedCount of $totalLessons completed",
                            style = MaterialTheme.typography.titleLarge,
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                BrutalProgressBar(progress = completedCount.toFloat() / totalLessons, height = 10.dp)
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    placeholder = { Text("Search lessons or topics...") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            IconButton(onClick = { query = "" }) {
                                Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                            }
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("course_search_input"),
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    CourseFilter.entries.forEach { f ->
                        BrutalChip(
                            text = f.label,
                            selected = filter == f,
                            onClick = { filter = f },
                            testTag = "course_filter_${f.name.lowercase()}",
                        )
                    }
                }
            }
        }

        if (filteredModules.isEmpty()) {
            item {
                BrutalCard {
                    Text(
                        text = "No matching lessons found.",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Clear your search or select All to see every module.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        items(filteredModules, key = { it.first.n }) { (module, lessons) ->
            val modTotal = module.positions.size
            val modDone = module.positions.count { progress[it]?.completed == true }
            val isExpanded = query.isNotBlank() || filter != CourseFilter.ALL || expandedModules.contains(module.n)

            BrutalCard(
                containerColor = MaterialTheme.colorScheme.surface,
                shadowOffset = 3.dp,
                contentPadding = PaddingValues(0.dp),
                testTag = "course_module_${module.n}",
            ) {
                // Collapsible Module Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(if (isExpanded) brutal.sand else MaterialTheme.colorScheme.surface)
                        .clickable {
                            expandedModules = if (expandedModules.contains(module.n)) {
                                expandedModules - module.n
                            } else {
                                expandedModules + module.n
                            }
                        }
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Module %02d • $modDone/$modTotal done".format(module.n),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = module.title,
                            style = MaterialTheme.typography.titleMedium,
                        )
                        if (isExpanded) {
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = module.blurb,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Spacer(Modifier.width(8.dp))
                    Icon(
                        imageVector = if (isExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = if (isExpanded) "Collapse module" else "Expand module",
                    )
                }

                AnimatedVisibility(visible = isExpanded) {
                    Column {
                        lessons.forEach { lesson ->
                            val lp = progress[lesson.position]
                            val isDone = lp?.completed == true
                            val hasChallenge = lesson.meta?.challenge != null
                            val isOfflineReady = localVideos.containsKey(lesson.position) ||
                                cachedVideos[lesson.position]?.status == "READY"

                            HorizontalDivider(thickness = 0.5.dp, color = brutal.border.copy(alpha = 0.6f))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 54.dp)
                                    .testTag("course_lesson_row_${lesson.position}")
                                    .clickable { onOpenLesson(lesson.position) }
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .background(if (isDone) brutal.success else brutal.sand),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (isDone) {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = "Completed",
                                            tint = Color.White,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    } else {
                                        Text(
                                            text = lesson.position.toString(),
                                            style = MaterialTheme.typography.labelSmall,
                                        )
                                    }
                                }

                                Spacer(Modifier.width(12.dp))

                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = lesson.title,
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = buildString {
                                            append(formatDuration(lesson.durationSec))
                                            if (hasChallenge) append(" • Code Check")
                                            if (isOfflineReady) append(" • Offline")
                                        },
                                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
