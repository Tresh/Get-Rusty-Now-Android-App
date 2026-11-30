package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.List
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Code
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.RunResult
import com.example.ui.components.BookMarkdownBlockView
import com.example.ui.components.BrutalBadge
import com.example.ui.components.BrutalButton
import com.example.ui.components.BrutalCard
import com.example.ui.components.BrutalChip
import com.example.ui.components.BrutalKicker
import com.example.ui.components.MdBlock
import com.example.ui.components.RustCodeEditor
import com.example.ui.components.RustOutputConsole
import com.example.ui.components.parseRustBookMarkdown
import com.example.ui.theme.LocalBrutalPalette
import com.example.ui.viewmodel.AppViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BookChapterScreen(
    slug: String,
    viewModel: AppViewModel,
    onNavigateBack: () -> Unit,
    onOpenChapter: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val catalog by viewModel.catalog.collectAsStateWithLifecycle()
    val readSlugs by viewModel.readBookSlugs.collectAsStateWithLifecycle()
    val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()
    val brutal = LocalBrutalPalette.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val fullList = remember(catalog.fullBook) { catalog.fullBook.flatMap { it.chapters } }
    val condensedList = remember(catalog.condensedBook) { catalog.condensedBook.flatMap { it.chapters } }

    val fullChapter = fullList.firstOrNull { it.slug == slug }
    val condensedChapter = condensedList.firstOrNull { it.slug == slug }

    var mdBlocks by remember(slug) { mutableStateOf<List<MdBlock>>(emptyList()) }
    var outlineOpen by remember { mutableStateOf(false) }
    var sandboxOpen by remember { mutableStateOf(false) }
    var sandboxCode by remember(slug) {
        mutableStateOf(
            """
fn main() {
    println!("Testing chapter snippet!");
}
            """.trimIndent()
        )
    }
    var sandboxRunning by remember { mutableStateOf(false) }
    var sandboxResult by remember { mutableStateOf<RunResult?>(null) }

    LaunchedEffect(slug, fullChapter?.file) {
        viewModel.repository.setLastBookSlug(slug)
        if (fullChapter != null) {
            val raw = viewModel.repository.readBookMarkdown(fullChapter.file)
            mdBlocks = parseRustBookMarkdown(raw)
        }
        val savedDraft = viewModel.repository.getDraft("book-playground")
        if (savedDraft != null) sandboxCode = savedDraft
    }

    val isRead = readSlugs.contains(slug)

    // Compute Prev / Next within active list
    val (prevSlug, nextSlug) = remember(slug, fullList, condensedList, fullChapter, condensedChapter) {
        if (fullChapter != null) {
            val i = fullList.indexOfFirst { it.slug == slug }
            (fullList.getOrNull(i - 1)?.slug) to (fullList.getOrNull(i + 1)?.slug)
        } else if (condensedChapter != null) {
            val i = condensedList.indexOfFirst { it.slug == slug }
            (condensedList.getOrNull(i - 1)?.slug) to (condensedList.getOrNull(i + 1)?.slug)
        } else {
            null to null
        }
    }

    val title = fullChapter?.title ?: condensedChapter?.title ?: "Loading Chapter..."

    if (outlineOpen) {
        ModalBottomSheet(onDismissRequest = { outlineOpen = false }) {
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item {
                    BrutalKicker(text = if (fullChapter != null) "Full Book Outline" else "Condensed Outline")
                }
                if (fullChapter != null) {
                    items(fullList, key = { it.slug }) { ch ->
                        val active = ch.slug == slug
                        val done = readSlugs.contains(ch.slug)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(if (active) brutal.highlight else MaterialTheme.colorScheme.surface)
                                .border(1.5.dp, brutal.border)
                                .clickable {
                                    outlineOpen = false
                                    onOpenChapter(ch.slug)
                                }
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = ch.title,
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = if (active) Color(0xFF211B14) else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f),
                            )
                            if (done) {
                                Icon(
                                    imageVector = Icons.Filled.Check,
                                    contentDescription = "Read",
                                    tint = brutal.success,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    }
                } else {
                    items(condensedList, key = { it.slug }) { ch ->
                        val active = ch.slug == slug
                        val done = readSlugs.contains(ch.slug)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(if (active) brutal.highlight else MaterialTheme.colorScheme.surface)
                                .border(1.5.dp, brutal.border)
                                .clickable {
                                    outlineOpen = false
                                    onOpenChapter(ch.slug)
                                }
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "${ch.n}. ${ch.title}",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = if (active) Color(0xFF211B14) else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f),
                            )
                            if (done) {
                                Icon(
                                    imageVector = Icons.Filled.Check,
                                    contentDescription = "Read",
                                    tint = brutal.success,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Chapter Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f),
                ) {
                    IconButton(
                        onClick = onNavigateBack,
                        modifier = Modifier.testTag("chapter_back_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back to Book",
                        )
                    }
                    Column {
                        BrutalKicker(
                            text = if (fullChapter != null) "Full Book • Ch ${fullChapter.chapter}.${fullChapter.section}"
                            else if (condensedChapter != null) "Condensed • Ch ${condensedChapter.n} • ${condensedChapter.minutes}m"
                            else "Rust Book",
                        )
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleLarge,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                IconButton(
                    onClick = { outlineOpen = true },
                    modifier = Modifier.testTag("chapter_outline_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.List,
                        contentDescription = "Book Chapter Outline",
                    )
                }
            }
        }

        // Collapsible In-Chapter Sandbox
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                BrutalChip(
                    text = if (sandboxOpen) "Hide Scratchpad" else "Open Scratchpad",
                    selected = sandboxOpen,
                    onClick = { sandboxOpen = !sandboxOpen },
                    testTag = "chapter_sandbox_toggle",
                )
                if (fullChapter?.condensedSlug != null) {
                    BrutalChip(
                        text = "Switch to Condensed",
                        onClick = { onOpenChapter(fullChapter.condensedSlug) },
                        testTag = "chapter_switch_condensed",
                    )
                }
            }
        }

        if (sandboxOpen) {
            item {
                BrutalCard(containerColor = MaterialTheme.colorScheme.surface) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Code,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp),
                        )
                        BrutalKicker(text = "In-Chapter Sandbox")
                    }
                    Spacer(Modifier.height(8.dp))
                    RustCodeEditor(
                        code = sandboxCode,
                        onCodeChange = { updated ->
                            sandboxCode = updated
                            scope.launch { viewModel.repository.saveDraft("book-playground", updated) }
                        },
                        title = "chapter_notes.rs",
                        minHeight = 140.dp,
                        isOnline = isOnline,
                        isRunning = sandboxRunning,
                        onRun = {
                            scope.launch {
                                sandboxRunning = true
                                sandboxResult = viewModel.repository.runPlaygroundCode(
                                    sandboxCode,
                                    "stable",
                                    "debug",
                                )
                                sandboxRunning = false
                            }
                        },
                    )
                    sandboxResult?.let { res ->
                        Spacer(Modifier.height(8.dp))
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

        // Body Content
        if (fullChapter != null) {
            items(mdBlocks.size) { idx ->
                BookMarkdownBlockView(
                    block = mdBlocks[idx],
                    repository = viewModel.repository,
                    isOnline = isOnline,
                )
            }
        } else if (condensedChapter != null) {
            items(condensedChapter.sections) { sec ->
                BrutalCard(containerColor = MaterialTheme.colorScheme.surface) {
                    if (!sec.heading.isNullOrBlank()) {
                        Text(
                            text = sec.heading,
                            style = MaterialTheme.typography.titleLarge,
                        )
                        Spacer(Modifier.height(8.dp))
                    }
                    sec.paragraphs.forEach { p ->
                        Text(
                            text = p,
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.padding(bottom = 8.dp),
                        )
                    }
                    if (!sec.code.isNullOrBlank()) {
                        var snippet by remember(sec.code) { mutableStateOf(sec.code) }
                        var running by remember { mutableStateOf(false) }
                        var res by remember { mutableStateOf<RunResult?>(null) }

                        RustCodeEditor(
                            code = snippet,
                            onCodeChange = { snippet = it },
                            title = sec.codeCaption ?: "example.rs",
                            minHeight = 80.dp,
                            maxHeight = 240.dp,
                            showQuickKeys = false,
                            isOnline = isOnline,
                            isRunning = running,
                            onRun = {
                                scope.launch {
                                    running = true
                                    res = viewModel.repository.runPlaygroundCode(snippet, "stable", "debug")
                                    running = false
                                }
                            },
                        )
                        res?.let { r ->
                            Spacer(Modifier.height(8.dp))
                            RustOutputConsole(
                                stdout = r.stdout,
                                stderr = r.stderr,
                                passed = if (r.offlineError) null else r.success,
                                offlineError = r.offlineError,
                            )
                        }
                    }
                    if (!sec.tip.isNullOrBlank()) {
                        Spacer(Modifier.height(8.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(brutal.highlight.copy(alpha = 0.25f))
                                .border(1.5.dp, brutal.border)
                                .padding(10.dp),
                        ) {
                            Text(
                                text = "TIP: ${sec.tip}",
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                            )
                        }
                    }
                }
            }
        }

        // Reference link to the official Rust Book underneath chapter content
        item {
            val officialUrl = if (fullChapter != null) {
                "https://doc.rust-lang.org/book/${fullChapter.file}.html"
            } else {
                "https://doc.rust-lang.org/book/"
            }
            BrutalCard(
                containerColor = brutal.sand,
                shadowOffset = 2.dp,
                contentPadding = PaddingValues(12.dp),
                testTag = "chapter_official_reference_card",
            ) {
                BrutalKicker(text = "Official Book Reference")
                Spacer(Modifier.height(4.dp))
                Text(
                    text = officialUrl,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(8.dp))
                BrutalButton(
                    text = "Check on Official Rust Book",
                    onClick = {
                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(officialUrl))
                        runCatching { context.startActivity(intent) }
                    },
                    containerColor = MaterialTheme.colorScheme.surface,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    shadowOffset = 2.dp,
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                    },
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "chapter_official_link_button",
                )
            }
        }

        // Bottom Controls: Mark Read + Prev/Next
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                BrutalButton(
                    text = if (isRead) "Marked as Read ✓ (Tap to Undo)" else "Mark Chapter as Read",
                    onClick = {
                        scope.launch { viewModel.repository.setBookChapterRead(slug, !isRead) }
                    },
                    containerColor = if (isRead) brutal.success else MaterialTheme.colorScheme.primary,
                    contentColor = Color.White,
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "chapter_mark_read_button",
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    BrutalButton(
                        text = "Prev",
                        onClick = { prevSlug?.let(onOpenChapter) },
                        enabled = prevSlug != null,
                        containerColor = brutal.sand,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                        },
                        modifier = Modifier.weight(1f),
                        testTag = "chapter_prev_button",
                    )
                    BrutalButton(
                        text = "Next",
                        onClick = { nextSlug?.let(onOpenChapter) },
                        enabled = nextSlug != null,
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                        },
                        modifier = Modifier.weight(1f),
                        testTag = "chapter_next_button",
                    )
                }
            }
        }
    }
}
