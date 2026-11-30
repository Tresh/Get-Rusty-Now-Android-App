package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.List
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.RustlingsExercise
import com.example.data.model.RustlingsMode
import com.example.data.model.RustlingsModule
import com.example.data.model.RustlingsRunResult
import com.example.ui.components.BrutalBadge
import com.example.ui.components.BrutalButton
import com.example.ui.components.BrutalCard
import com.example.ui.components.BrutalChip
import com.example.ui.components.BrutalKicker
import com.example.ui.components.BrutalProgressBar
import com.example.ui.components.RustCodeEditor
import com.example.ui.components.RustOutputConsole
import com.example.ui.theme.LocalBrutalPalette
import com.example.ui.viewmodel.AppViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RustlingsScreen(
    viewModel: AppViewModel,
    initialSlug: String? = null,
    modifier: Modifier = Modifier,
) {
    val catalog by viewModel.catalog.collectAsStateWithLifecycle()
    val prefs by viewModel.userPrefs.collectAsStateWithLifecycle()
    val doneSlugs by viewModel.doneRustlingsSlugs.collectAsStateWithLifecycle()
    val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()
    val brutal = LocalBrutalPalette.current
    val scope = rememberCoroutineScope()

    val flatList = remember(catalog.rustlings) {
        catalog.rustlings.flatMap { mod -> mod.exercises.map { ex -> mod to ex } }
    }

    var currentSlug by remember(initialSlug, prefs.lastRustlingsSlug) {
        mutableStateOf(initialSlug ?: prefs.lastRustlingsSlug)
    }

    val currentIndex = flatList.indexOfFirst { it.second.slug == currentSlug }
        .takeIf { it >= 0 } ?: 0
    val currentPair = flatList.getOrNull(currentIndex)
    val currentModule = currentPair?.first
    val currentEx = currentPair?.second

    var code by remember(currentEx?.slug) { mutableStateOf("") }
    var running by remember(currentEx?.slug) { mutableStateOf(false) }
    var runResult by remember(currentEx?.slug) { mutableStateOf<RustlingsRunResult?>(null) }
    var moduleReadme by remember(currentModule?.dir) { mutableStateOf("") }
    var showReadme by remember { mutableStateOf(false) }
    var solutionText by remember(currentEx?.slug) { mutableStateOf<String?>(null) }
    var solutionError by remember(currentEx?.slug) { mutableStateOf<String?>(null) }
    var loadingSolution by remember { mutableStateOf(false) }
    var outlineOpen by remember { mutableStateOf(false) }

    LaunchedEffect(currentEx?.slug, currentModule?.dir) {
        val ex = currentEx ?: return@LaunchedEffect
        val mod = currentModule ?: return@LaunchedEffect
        viewModel.repository.setLastRustlingsSlug(ex.slug)
        val draft = viewModel.repository.getDraft("rustlings-${ex.slug}")
        code = draft ?: viewModel.repository.readRustlingsSource(mod.dir, ex.file)
        moduleReadme = viewModel.repository.readModuleReadme(mod.dir)
    }

    if (outlineOpen) {
        ModalBottomSheet(onDismissRequest = { outlineOpen = false }) {
            RustlingsOutlineList(
                modules = catalog.rustlings,
                doneSlugs = doneSlugs,
                currentSlug = currentEx?.slug,
                onSelect = { slug ->
                    currentSlug = slug
                    outlineOpen = false
                },
            )
        }
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isExpanded = maxWidth >= 840.dp

        Row(modifier = Modifier.fillMaxSize()) {
            if (isExpanded) {
                Box(
                    modifier = Modifier
                        .width(300.dp)
                        .fillMaxHeight()
                        .border(1.5.dp, brutal.border),
                ) {
                    RustlingsOutlineList(
                        modules = catalog.rustlings,
                        doneSlugs = doneSlugs,
                        currentSlug = currentEx?.slug,
                        onSelect = { slug -> currentSlug = slug },
                    )
                }
            }

            if (currentEx == null || currentModule == null) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("Loading Rustlings exercises...")
                }
            } else {
                val isDone = doneSlugs.contains(currentEx.slug)
                val totalExercises = flatList.size.coerceAtLeast(1)

                LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    // Header & Progress
                    item {
                        BrutalCard(
                            containerColor = MaterialTheme.colorScheme.surface,
                            contentPadding = PaddingValues(14.dp),
                            testTag = "rustlings_header_card",
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    BrutalKicker(
                                        text = "M%02d ${currentModule.title} • ${doneSlugs.size}/$totalExercises"
                                            .format(currentModule.n),
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = currentEx.title,
                                        style = MaterialTheme.typography.headlineMedium,
                                    )
                                }
                                if (!isExpanded) {
                                    BrutalButton(
                                        text = "Exercises",
                                        onClick = { outlineOpen = true },
                                        containerColor = brutal.sand,
                                        contentColor = MaterialTheme.colorScheme.onSurface,
                                        shadowOffset = 2.dp,
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Rounded.List,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp),
                                            )
                                        },
                                        testTag = "rustlings_outline_button",
                                    )
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            BrutalProgressBar(
                                progress = doneSlugs.size.toFloat() / totalExercises,
                                height = 10.dp,
                            )
                            Spacer(Modifier.height(10.dp))
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                BrutalBadge(
                                    text = when (currentEx.mode) {
                                        RustlingsMode.TEST -> "TESTS"
                                        RustlingsMode.COMPILES -> "COMPILES"
                                        RustlingsMode.EXTERNAL -> "LOCAL CLI"
                                    },
                                    backgroundColor = brutal.highlight,
                                    textColor = Color(0xFF211B14),
                                )
                                if (moduleReadme.isNotBlank()) {
                                    BrutalChip(
                                        text = if (showReadme) "Hide Topic Notes" else "Topic Notes",
                                        selected = showReadme,
                                        onClick = { showReadme = !showReadme },
                                        testTag = "rustlings_readme_toggle",
                                    )
                                }
                                BrutalChip(
                                    text = if (isDone) "Done ✓" else "Mark Done",
                                    selected = isDone,
                                    onClick = {
                                        scope.launch {
                                            viewModel.repository.setRustlingsDone(
                                                slug = currentEx.slug,
                                                moduleDir = currentModule.dir,
                                                done = !isDone,
                                            )
                                        }
                                    },
                                    testTag = "rustlings_mark_done_chip",
                                )
                            }
                        }
                    }

                    if (showReadme && moduleReadme.isNotBlank()) {
                        item {
                            BrutalCard(containerColor = brutal.sand) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Info,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    BrutalKicker(text = "Module README (${currentModule.dir})")
                                }
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = moduleReadme.trim(),
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }
                        }
                    }

                    if (currentEx.mode == RustlingsMode.EXTERNAL) {
                        item {
                            BrutalCard(containerColor = brutal.highlight.copy(alpha = 0.35f)) {
                                Text(
                                    text = "External / Local Exercise: This drill relies on Clippy, filesystem IO, or Tokio. Read and edit it offline here, then mark Done once completed locally!",
                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                )
                            }
                        }
                    }

                    // Code Editor
                    item {
                        RustCodeEditor(
                            code = code,
                            onCodeChange = { updated ->
                                code = updated
                                scope.launch {
                                    viewModel.repository.saveDraft("rustlings-${currentEx.slug}", updated)
                                }
                            },
                            title = "${currentModule.dir}/${currentEx.file}",
                            minHeight = 230.dp,
                            maxHeight = 400.dp,
                            isOnline = isOnline,
                            isRunning = running,
                            runLabel = if (currentEx.mode == RustlingsMode.EXTERNAL) "Compile" else "Check",
                            onReset = {
                                scope.launch {
                                    viewModel.repository.deleteDraft("rustlings-${currentEx.slug}")
                                    code = viewModel.repository.readRustlingsSource(currentModule.dir, currentEx.file)
                                    runResult = null
                                }
                            },
                            onRun = {
                                scope.launch {
                                    running = true
                                    val mode = if (currentEx.mode == RustlingsMode.EXTERNAL) {
                                        RustlingsMode.COMPILES
                                    } else {
                                        currentEx.mode
                                    }
                                    val res = viewModel.repository.runRustlingsCode(code, mode)
                                    runResult = res
                                    if (res.passed && currentEx.mode != RustlingsMode.EXTERNAL) {
                                        viewModel.repository.setRustlingsDone(
                                            slug = currentEx.slug,
                                            moduleDir = currentModule.dir,
                                            done = true,
                                        )
                                    }
                                    running = false
                                }
                            },
                        )
                    }

                    runResult?.let { r ->
                        item {
                            RustOutputConsole(
                                stdout = r.stdout,
                                stderr = r.stderr,
                                passed = if (r.offlineError) null else r.passed,
                                offlineError = r.offlineError,
                            )
                        }
                    }

                    // Official Solution Toggle (offline cached or online fetch)
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            BrutalButton(
                                text = when {
                                    loadingSolution -> "Loading Solution..."
                                    solutionText != null -> "Hide Official Solution"
                                    else -> "View Official Solution"
                                },
                                onClick = {
                                    if (solutionText != null) {
                                        solutionText = null
                                    } else {
                                        scope.launch {
                                            loadingSolution = true
                                            solutionError = null
                                            val res = viewModel.repository.resolveRustlingsSolution(
                                                currentModule.dir,
                                                currentEx.file,
                                            )
                                            res.onSuccess { solutionText = it }
                                                .onFailure {
                                                    solutionError = "Solution not cached locally yet. Go online or download the Offline Study Pack."
                                                }
                                            loadingSolution = false
                                        }
                                    }
                                },
                                containerColor = brutal.sand,
                                contentColor = MaterialTheme.colorScheme.onSurface,
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.Visibility,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                    )
                                },
                                modifier = Modifier.fillMaxWidth(),
                                testTag = "rustlings_solution_button",
                            )
                            solutionError?.let { err ->
                                Text(
                                    text = err,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error,
                                )
                            }
                            solutionText?.let { sol ->
                                RustCodeEditor(
                                    code = sol,
                                    onCodeChange = {},
                                    title = "solutions/${currentModule.dir}/${currentEx.file}",
                                    readOnly = true,
                                    minHeight = 140.dp,
                                    maxHeight = 280.dp,
                                )
                            }
                        }
                    }

                    // Prev / Next Exercise Bar
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            BrutalButton(
                                text = "Prev",
                                onClick = {
                                    flatList.getOrNull(currentIndex - 1)?.let {
                                        currentSlug = it.second.slug
                                    }
                                },
                                enabled = currentIndex > 0,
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
                                testTag = "rustlings_prev_button",
                            )
                            BrutalButton(
                                text = "Next",
                                onClick = {
                                    flatList.getOrNull(currentIndex + 1)?.let {
                                        currentSlug = it.second.slug
                                    }
                                },
                                enabled = currentIndex < flatList.size - 1,
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                    )
                                },
                                modifier = Modifier.weight(1f),
                                testTag = "rustlings_next_button",
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RustlingsOutlineList(
    modules: List<RustlingsModule>,
    doneSlugs: Set<String>,
    currentSlug: String?,
    onSelect: (String) -> Unit,
) {
    val brutal = LocalBrutalPalette.current
    LazyColumn(
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        item {
            BrutalKicker(text = "All 25 Rustlings Modules")
        }
        modules.forEach { mod ->
            item(key = "header_${mod.n}") {
                val modDone = mod.exercises.count { doneSlugs.contains(it.slug) }
                val headerShape = RoundedCornerShape(10.dp)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(headerShape)
                        .background(brutal.sand)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "%02d ${mod.title}".format(mod.n),
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = "$modDone/${mod.exercises.size}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
            items(mod.exercises, key = { it.slug }) { ex: RustlingsExercise ->
                val done = doneSlugs.contains(ex.slug)
                val active = ex.slug == currentSlug
                val itemShape = RoundedCornerShape(10.dp)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 46.dp)
                        .clip(itemShape)
                        .background(if (active) brutal.highlight else MaterialTheme.colorScheme.surface)
                        .border(1.dp, brutal.border, itemShape)
                        .clickable { onSelect(ex.slug) }
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .clip(CircleShape)
                            .background(if (done) brutal.success else brutal.sand),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (done) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = "Done",
                                tint = Color.White,
                                modifier = Modifier.size(14.dp),
                            )
                        }
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = ex.title,
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                        color = if (active) Color(0xFF211B14) else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}
