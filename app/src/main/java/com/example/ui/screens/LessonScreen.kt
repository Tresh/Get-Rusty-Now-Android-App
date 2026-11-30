package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import com.example.data.model.ChallengeRunResult
import com.example.data.model.FullChapter
import com.example.data.model.RunResult
import com.example.data.model.formatDuration
import com.example.ui.components.BookMarkdownBlockView
import com.example.ui.components.BrutalBadge
import com.example.ui.components.BrutalButton
import com.example.ui.components.BrutalCard
import com.example.ui.components.BrutalChip
import com.example.ui.components.BrutalKicker
import com.example.ui.components.LessonVideoPlayer
import com.example.ui.components.MdBlock
import com.example.ui.components.RustCodeEditor
import com.example.ui.components.RustOutputConsole
import com.example.ui.components.parseRustBookMarkdown
import com.example.ui.theme.LocalBrutalPalette
import com.example.ui.viewmodel.AppViewModel
import kotlinx.coroutines.launch

private enum class LessonTab(val label: String) {
    FLOW("Guided Flow"),
    CODE("Scratchpad"),
    BOOK("Book"),
    PLAYLIST("All Lessons"),
}

private enum class FlowStep(val label: String) {
    PRACTICE("1. Practice"),
    CHALLENGE("2. Code Check"),
    REFLECT("3. Reflect"),
}

private fun matchingBookChapterForLesson(
    position: Int,
    fullModules: List<com.example.data.model.FullModule>,
): FullChapter? {
    val all = fullModules.flatMap { it.chapters }
    if (all.isEmpty()) return null
    val targetCh = when (position) {
        1 -> 1
        in 2..5 -> 3
        in 6..8 -> 4
        in 9..11 -> 5
        in 12..14 -> 6
        in 15..16 -> 7
        in 17..19 -> 8
        in 20..22 -> 9
        in 23..26 -> 10
        in 27..29 -> 11
        in 30..33 -> 13
        in 34..37 -> 15
        in 38..41 -> 16
        in 42..45 -> 17
        in 46..49 -> 19
        else -> 20
    }
    return all.firstOrNull { it.chapter == targetCh && it.section >= 1 }
        ?: all.firstOrNull { it.chapter == targetCh }
        ?: all.first()
}

@Composable
fun LessonScreen(
    position: Int,
    viewModel: AppViewModel,
    onNavigateBack: () -> Unit,
    onOpenLesson: (Int) -> Unit,
    onOpenBookChapter: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val catalog by viewModel.catalog.collectAsStateWithLifecycle()
    val progressMap by viewModel.lessonProgress.collectAsStateWithLifecycle()
    val localVideos by viewModel.localVideos.collectAsStateWithLifecycle()
    val cachedVideos by viewModel.cachedVideos.collectAsStateWithLifecycle()
    val videoPlaybackMap by viewModel.videoPlaybackMap.collectAsStateWithLifecycle()
    val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()
    val brutal = LocalBrutalPalette.current
    val scope = rememberCoroutineScope()

    BackHandler(onBack = onNavigateBack)

    val lesson = catalog.course.lessonsByPosition[position]
    val module = catalog.course.modules.firstOrNull { position in it.positions }
    val prog = progressMap[position]
    val localVideo = localVideos[position]
    val cachedVideo = cachedVideos[position]
    val playbackProgress = videoPlaybackMap[position]

    var activeTab by remember(position) { mutableStateOf(LessonTab.FLOW) }
    var activeStep by remember(position) { mutableStateOf(FlowStep.PRACTICE) }

    val challenge = lesson?.meta?.challenge
    var challengeCode by remember(position) { mutableStateOf(challenge?.starter ?: "") }
    var challengeRunning by remember(position) { mutableStateOf(false) }
    var challengeResult by remember(position) { mutableStateOf<ChallengeRunResult?>(null) }
    var showHint by remember(position) { mutableStateOf(false) }

    var followAlongCode by remember(position) { mutableStateOf("") }
    var followRunning by remember(position) { mutableStateOf(false) }
    var followResult by remember(position) { mutableStateOf<RunResult?>(null) }

    var understanding by remember(position) { mutableIntStateOf(prog?.understanding ?: 4) }
    var confidence by remember(position) { mutableIntStateOf(prog?.confidence ?: 4) }
    var confusion by remember(position) { mutableStateOf(prog?.confusion ?: "") }

    val linkedChapter = remember(position, catalog.fullBook) {
        matchingBookChapterForLesson(position, catalog.fullBook)
    }
    var bookBlocks by remember(linkedChapter?.slug) { mutableStateOf<List<MdBlock>>(emptyList()) }

    LaunchedEffect(position, lesson?.position) {
        viewModel.repository.setLastLesson(position)
        val savedChallenge = viewModel.repository.getDraft("challenge-$position")
        if (savedChallenge != null) {
            challengeCode = savedChallenge
        } else if (challenge != null) {
            challengeCode = challenge.starter
        }
        val savedFollow = viewModel.repository.getDraft("followalong-$position")
        followAlongCode = savedFollow ?: """
// Lesson #$position Follow-Along Scratchpad
fn main() {
    println!("Practicing: ${lesson?.title?.replace("\"", "'") ?: "Rust"}");
}
        """.trimIndent()
    }

    LaunchedEffect(prog?.understanding, prog?.confidence, prog?.confusion) {
        if (prog?.understanding != null) understanding = prog.understanding
        if (prog?.confidence != null) confidence = prog.confidence
        if (prog?.confusion != null) confusion = prog.confusion
    }

    LaunchedEffect(linkedChapter?.file, activeTab) {
        if (activeTab == LessonTab.BOOK && linkedChapter != null && bookBlocks.isEmpty()) {
            val md = viewModel.repository.readBookMarkdown(linkedChapter.file)
            bookBlocks = parseRustBookMarkdown(md).take(24)
        }
    }

    if (lesson == null) {
        Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("Loading lesson #$position...")
        }
        return
    }

    val taskDone = prog?.taskDone == true
    val challengePassed = prog?.challengePassed == true || challenge == null
    val isCompleted = prog?.completed == true

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("lesson_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Top Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = onNavigateBack,
                    modifier = Modifier.testTag("lesson_back_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back to Home",
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    BrutalKicker(
                        text = "Lesson #$position/${catalog.course.lessons.size}" +
                            (module?.let { " • Module ${it.n}" } ?: ""),
                    )
                    Text(
                        text = lesson.title,
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        // Video Player
        item {
            LessonVideoPlayer(
                lessonPosition = position,
                youtubeId = lesson.youtubeId,
                lessonTitle = lesson.title,
                durationSec = lesson.durationSec,
                isOnline = isOnline,
                localVideo = localVideo,
                cachedVideo = cachedVideo,
                playbackProgress = playbackProgress,
                onAttachLocalVideo = { uri, name ->
                    scope.launch { viewModel.repository.attachLocalVideo(position, uri, name) }
                },
                onRemoveLocalVideo = {
                    scope.launch { viewModel.repository.removeLocalVideo(position) }
                },
                onSaveOfflineMetadata = { directUrl ->
                    viewModel.enqueueLessonDownload(position, directUrl)
                },
                onSavePlaybackProgress = { posMs, durMs, done ->
                    viewModel.saveVideoPlaybackProgress(position, posMs, durMs, done)
                },
            )
        }

        // Clean Primary Tabs
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                LessonTab.entries.forEach { tab ->
                    BrutalChip(
                        text = tab.label,
                        selected = activeTab == tab,
                        onClick = { activeTab = tab },
                        testTag = "lesson_tab_${tab.name.lowercase()}",
                    )
                }
            }
        }

        when (activeTab) {
            LessonTab.FLOW -> {
                lesson.meta?.let { meta ->
                    // Focused Step Selector (1 step at a time instead of overwhelming wall of cards)
                    item {
                        val steps = if (challenge != null) {
                            listOf(FlowStep.PRACTICE, FlowStep.CHALLENGE, FlowStep.REFLECT)
                        } else {
                            listOf(FlowStep.PRACTICE, FlowStep.REFLECT)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            steps.forEachIndexed { idx, step ->
                                val label = if (challenge == null && step == FlowStep.REFLECT) {
                                    "2. Reflect"
                                } else {
                                    step.label
                                }
                                BrutalChip(
                                    text = label,
                                    selected = activeStep == step,
                                    onClick = { activeStep = step },
                                    modifier = Modifier.weight(1f),
                                    testTag = "flow_step_${idx + 1}",
                                )
                            }
                        }
                    }

                    when (activeStep) {
                        FlowStep.PRACTICE -> {
                            item {
                                BrutalCard(
                                    containerColor = MaterialTheme.colorScheme.surface,
                                    testTag = "lesson_task_card",
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        BrutalKicker(text = "Practice (~${meta.task.estMinutes} min)")
                                        if (taskDone) {
                                            BrutalBadge(
                                                text = "DONE ✓",
                                                backgroundColor = brutal.successContainer,
                                                textColor = brutal.success,
                                            )
                                        }
                                    }
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        text = meta.task.goal,
                                        style = MaterialTheme.typography.titleMedium,
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = meta.task.why,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    if (meta.concepts.isNotEmpty()) {
                                        Spacer(Modifier.height(10.dp))
                                        Text(
                                            text = "Key concepts: ${meta.concepts.joinToString(" • ")}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                    }
                                    Spacer(Modifier.height(10.dp))
                                    meta.task.steps.forEachIndexed { idx, step ->
                                        Text(
                                            text = "${idx + 1}. $step",
                                            style = MaterialTheme.typography.bodyMedium,
                                            modifier = Modifier.padding(vertical = 3.dp),
                                        )
                                    }
                                    Spacer(Modifier.height(12.dp))
                                    BrutalButton(
                                        text = if (taskDone) "Practice Complete ✓" else "Mark Practice Done",
                                        onClick = {
                                            scope.launch {
                                                viewModel.repository.toggleLessonTask(position)
                                                if (!taskDone) {
                                                    activeStep = if (challenge != null) {
                                                        FlowStep.CHALLENGE
                                                    } else {
                                                        FlowStep.REFLECT
                                                    }
                                                }
                                            }
                                        },
                                        containerColor = if (taskDone) brutal.success else MaterialTheme.colorScheme.primary,
                                        contentColor = Color.White,
                                        modifier = Modifier.fillMaxWidth(),
                                        testTag = "lesson_toggle_task_button",
                                    )
                                }
                            }
                        }

                        FlowStep.CHALLENGE -> {
                            if (challenge != null) {
                                item {
                                    BrutalCard(
                                        containerColor = MaterialTheme.colorScheme.surface,
                                        testTag = "lesson_challenge_card",
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            BrutalKicker(text = "Code Check")
                                            if (challengePassed) {
                                                BrutalBadge(
                                                    text = "PASSED",
                                                    backgroundColor = brutal.successContainer,
                                                    textColor = brutal.success,
                                                )
                                            }
                                        }
                                        Spacer(Modifier.height(6.dp))
                                        Text(
                                            text = challenge.title,
                                            style = MaterialTheme.typography.titleMedium,
                                        )
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            text = challenge.prompt,
                                            style = MaterialTheme.typography.bodyMedium,
                                        )
                                        if (!challenge.hint.isNullOrBlank()) {
                                            Spacer(Modifier.height(8.dp))
                                            BrutalChip(
                                                text = if (showHint) "Hide Hint" else "Hint",
                                                onClick = { showHint = !showHint },
                                                testTag = "lesson_hint_toggle",
                                            )
                                            if (showHint) {
                                                Spacer(Modifier.height(6.dp))
                                                val hintShape = RoundedCornerShape(12.dp)
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .clip(hintShape)
                                                        .background(brutal.highlight.copy(alpha = 0.35f))
                                                        .border(1.dp, brutal.border, hintShape)
                                                        .padding(12.dp),
                                                ) {
                                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                        Icon(
                                                            imageVector = Icons.Rounded.Lightbulb,
                                                            contentDescription = null,
                                                            tint = MaterialTheme.colorScheme.primary,
                                                            modifier = Modifier.size(18.dp),
                                                        )
                                                        Text(
                                                            text = challenge.hint,
                                                            style = MaterialTheme.typography.bodySmall,
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                        Spacer(Modifier.height(10.dp))
                                        RustCodeEditor(
                                            code = challengeCode,
                                            onCodeChange = { updated ->
                                                challengeCode = updated
                                                scope.launch {
                                                    viewModel.repository.saveDraft("challenge-$position", updated)
                                                }
                                            },
                                            title = "challenge_$position.rs",
                                            minHeight = 160.dp,
                                            isOnline = isOnline,
                                            isRunning = challengeRunning,
                                            runLabel = "Check",
                                            onReset = {
                                                challengeCode = challenge.starter
                                                challengeResult = null
                                                scope.launch {
                                                    viewModel.repository.deleteDraft("challenge-$position")
                                                }
                                            },
                                            onRun = {
                                                scope.launch {
                                                    challengeRunning = true
                                                    val res = viewModel.repository.runChallengeCode(
                                                        code = challengeCode,
                                                        harness = challenge.harness,
                                                        expected = challenge.expected,
                                                    )
                                                    challengeResult = res
                                                    if (res.passed) {
                                                        viewModel.repository.markChallengePassed(position)
                                                    }
                                                    challengeRunning = false
                                                }
                                            },
                                        )
                                        challengeResult?.let { res ->
                                            Spacer(Modifier.height(10.dp))
                                            RustOutputConsole(
                                                stdout = res.stdout,
                                                stderr = res.stderr,
                                                passed = if (res.offlineError) null else res.passed,
                                                offlineError = res.offlineError,
                                                expected = res.expected,
                                            )
                                        }
                                        if (challengePassed) {
                                            Spacer(Modifier.height(10.dp))
                                            BrutalButton(
                                                text = "Next: Reflect & Complete →",
                                                onClick = { activeStep = FlowStep.REFLECT },
                                                containerColor = brutal.sand,
                                                contentColor = MaterialTheme.colorScheme.onSurface,
                                                modifier = Modifier.fillMaxWidth(),
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        FlowStep.REFLECT -> {
                            item {
                                BrutalCard(
                                    containerColor = MaterialTheme.colorScheme.surface,
                                    testTag = "lesson_reflection_card",
                                ) {
                                    BrutalKicker(text = "Reflect & Finish")
                                    Spacer(Modifier.height(8.dp))
                                    RatingScaleRow(
                                        label = "Understanding (1 = foggy, 5 = clear)",
                                        selected = understanding,
                                        onSelect = { understanding = it },
                                    )
                                    Spacer(Modifier.height(10.dp))
                                    RatingScaleRow(
                                        label = "Confidence (1–5)",
                                        selected = confidence,
                                        onSelect = { confidence = it },
                                    )
                                    Spacer(Modifier.height(10.dp))
                                    OutlinedTextField(
                                        value = confusion,
                                        onValueChange = { confusion = it },
                                        shape = RoundedCornerShape(14.dp),
                                        label = { Text("Questions to revisit (optional)") },
                                        minLines = 2,
                                        maxLines = 4,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("lesson_confusion_input"),
                                    )
                                    Spacer(Modifier.height(12.dp))
                                    val canComplete = taskDone && (challengePassed || !isOnline)
                                    if (!taskDone) {
                                        Text(
                                            text = "Finish Step 1 (Practice) first to complete this lesson.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        Spacer(Modifier.height(8.dp))
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        BrutalButton(
                                            text = if (isCompleted) "Saved ✓" else "Complete Lesson",
                                            onClick = {
                                                scope.launch {
                                                    viewModel.repository.completeLesson(
                                                        position = position,
                                                        understanding = understanding,
                                                        confidence = confidence,
                                                        confusion = confusion,
                                                    )
                                                }
                                            },
                                            enabled = canComplete,
                                            containerColor = if (isCompleted) brutal.success else MaterialTheme.colorScheme.primary,
                                            contentColor = Color.White,
                                            modifier = Modifier.weight(1f),
                                            testTag = "lesson_complete_button",
                                        )
                                        if (isCompleted) {
                                            BrutalButton(
                                                text = "Undo",
                                                onClick = {
                                                    scope.launch { viewModel.repository.uncompleteLesson(position) }
                                                },
                                                containerColor = brutal.sand,
                                                contentColor = MaterialTheme.colorScheme.onSurface,
                                                testTag = "lesson_uncomplete_button",
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            LessonTab.CODE -> {
                item {
                    BrutalCard(containerColor = MaterialTheme.colorScheme.surface) {
                        BrutalKicker(text = "Lesson #$position Scratchpad")
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Auto-saved locally offline.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(10.dp))
                        RustCodeEditor(
                            code = followAlongCode,
                            onCodeChange = { updated ->
                                followAlongCode = updated
                                scope.launch {
                                    viewModel.repository.saveDraft("followalong-$position", updated)
                                }
                            },
                            title = "follow_along_$position.rs",
                            minHeight = 220.dp,
                            isOnline = isOnline,
                            isRunning = followRunning,
                            onRun = {
                                scope.launch {
                                    followRunning = true
                                    followResult = viewModel.repository.runPlaygroundCode(
                                        followAlongCode,
                                        "stable",
                                        "debug",
                                    )
                                    followRunning = false
                                }
                            },
                        )
                        followResult?.let { res ->
                            Spacer(Modifier.height(10.dp))
                            RustOutputConsole(
                                stdout = res.stdout,
                                stderr = res.stderr,
                                passed = if (res.offlineError) null else res.success,
                                offlineError = res.offlineError,
                            )
                        }
                    }
                }
            }

            LessonTab.PLAYLIST -> {
                items(catalog.course.lessons.size) { idx ->
                    val item = catalog.course.lessons[idx]
                    val done = progressMap[item.position]?.completed == true
                    val isCurrent = item.position == position
                    val rowShape = RoundedCornerShape(14.dp)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 50.dp)
                            .clip(rowShape)
                            .background(if (isCurrent) brutal.highlight else MaterialTheme.colorScheme.surface)
                            .border(1.dp, brutal.border, rowShape)
                            .clickable { onOpenLesson(item.position) }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "%02d".format(item.position),
                            style = MaterialTheme.typography.labelMedium,
                            color = if (isCurrent) Color(0xFF211B14) else MaterialTheme.colorScheme.primary,
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.title,
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = if (isCurrent) Color(0xFF211B14) else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = formatDuration(item.durationSec),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isCurrent) Color(0xFF211B14) else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (done) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = "Done",
                                tint = brutal.success,
                            )
                        }
                    }
                }
            }

            LessonTab.BOOK -> {
                item {
                    if (linkedChapter != null) {
                        BrutalCard(containerColor = MaterialTheme.colorScheme.surface) {
                            BrutalKicker(text = "Companion Rust Book Chapter")
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = linkedChapter.title,
                                style = MaterialTheme.typography.titleLarge,
                            )
                            Spacer(Modifier.height(8.dp))
                            BrutalButton(
                                text = "Open Full Chapter Reader",
                                onClick = { onOpenBookChapter(linkedChapter.slug) },
                                modifier = Modifier.fillMaxWidth(),
                                testTag = "lesson_open_full_book_chapter",
                            )
                        }
                    }
                }
                items(bookBlocks.size) { idx ->
                    BookMarkdownBlockView(
                        block = bookBlocks[idx],
                        repository = viewModel.repository,
                        isOnline = isOnline,
                    )
                }
            }
        }

        // Prev / Next Lesson
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                BrutalButton(
                    text = "Prev",
                    onClick = { onOpenLesson(position - 1) },
                    enabled = position > 1,
                    containerColor = brutal.sand,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                    },
                    modifier = Modifier.weight(1f),
                    testTag = "lesson_prev_button",
                )
                BrutalButton(
                    text = "Next",
                    onClick = { onOpenLesson(position + 1) },
                    enabled = position < catalog.course.lessons.size,
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                    },
                    modifier = Modifier.weight(1f),
                    testTag = "lesson_next_button",
                )
            }
        }
    }
}

@Composable
private fun RatingScaleRow(
    label: String,
    selected: Int,
    onSelect: (Int) -> Unit,
) {
    val brutal = LocalBrutalPalette.current
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            (1..5).forEach { score ->
                val isSelected = selected == score
                val pillShape = RoundedCornerShape(12.dp)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 48.dp)
                        .clip(pillShape)
                        .background(if (isSelected) brutal.highlight else brutal.sand)
                        .border(1.dp, if (isSelected) MaterialTheme.colorScheme.primary else brutal.border, pillShape)
                        .clickable { onSelect(score) },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = score.toString(),
                        style = MaterialTheme.typography.titleMedium,
                        color = if (isSelected) Color(0xFF211B14) else MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }
    }
}
