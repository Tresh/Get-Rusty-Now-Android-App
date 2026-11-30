package com.example.ui.screens

import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.SaveAlt
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.PlaygroundExamples
import com.example.data.model.RunResult
import com.example.ui.components.BrutalButton
import com.example.ui.components.BrutalCard
import com.example.ui.components.BrutalChip
import com.example.ui.components.BrutalKicker
import com.example.ui.components.RustCodeEditor
import com.example.ui.components.RustOutputConsole
import com.example.ui.theme.LocalBrutalPalette
import com.example.ui.viewmodel.AppViewModel
import kotlinx.coroutines.launch

@Composable
fun PlaygroundScreen(
    viewModel: AppViewModel,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val prefs by viewModel.userPrefs.collectAsStateWithLifecycle()
    val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()
    val brutal = LocalBrutalPalette.current
    val scope = rememberCoroutineScope()

    var code by remember { mutableStateOf(PlaygroundExamples.items.first().code) }
    var running by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<RunResult?>(null) }
    var isFullScreen by remember { mutableStateOf(false) }
    var showCompilerOptions by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        viewModel.repository.getDraft("playground-main")?.let { saved ->
            if (saved.isNotBlank()) code = saved
        }
    }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/x-rust"),
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use {
                    it.write(code)
                }
                Toast.makeText(context, "Exported .rs file", Toast.LENGTH_SHORT).show()
            }.onFailure {
                Toast.makeText(context, "Could not save file", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val runCode: () -> Unit = {
        scope.launch {
            running = true
            result = viewModel.repository.runPlaygroundCode(
                code = code,
                channel = prefs.playgroundChannel,
                mode = prefs.playgroundMode,
                edition = prefs.playgroundEdition,
            )
            running = false
        }
    }

    // True Full-Screen Playground Overlay (covers TopAppBar & NavigationBar)
    if (isFullScreen) {
        Dialog(
            onDismissRequest = { isFullScreen = false },
            properties = DialogProperties(
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = false,
            ),
        ) {
            BackHandler { isFullScreen = false }
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .imePadding()
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(16.dp))
                        .border(1.dp, brutal.border, RoundedCornerShape(16.dp))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        BrutalKicker(text = "Full Screen Sandbox")
                        Text(
                            text = "${prefs.playgroundChannel} • ${prefs.playgroundMode} • ${prefs.playgroundEdition}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    BrutalButton(
                        text = "Exit",
                        onClick = { isFullScreen = false },
                        containerColor = brutal.sand,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.FullscreenExit,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                        },
                        testTag = "playground_exit_fullscreen",
                    )
                }

                RustCodeEditor(
                    code = code,
                    onCodeChange = { updated ->
                        code = updated
                        scope.launch { viewModel.repository.saveDraft("playground-main", updated) }
                    },
                    title = "main.rs",
                    minHeight = 300.dp,
                    maxHeight = 520.dp,
                    isOnline = isOnline,
                    isRunning = running,
                    onReset = {
                        code = PlaygroundExamples.items.first().code
                        result = null
                        scope.launch { viewModel.repository.deleteDraft("playground-main") }
                    },
                    onRun = runCode,
                    modifier = Modifier.weight(1f),
                )

                result?.let { r ->
                    RustOutputConsole(
                        stdout = r.stdout,
                        stderr = r.stderr,
                        passed = if (r.offlineError) null else r.success,
                        offlineError = r.offlineError,
                    )
                }
            }
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            BrutalCard(
                containerColor = MaterialTheme.colorScheme.surface,
                contentPadding = PaddingValues(14.dp),
                testTag = "playground_controls_card",
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        BrutalKicker(text = "Code Sandbox")
                        Text(
                            text = "Try Rust Code",
                            style = MaterialTheme.typography.titleLarge,
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        BrutalChip(
                            text = if (showCompilerOptions) "Hide" else "Options",
                            selected = showCompilerOptions,
                            onClick = { showCompilerOptions = !showCompilerOptions },
                        )
                        BrutalButton(
                            text = "Full Screen",
                            onClick = { isFullScreen = true },
                            containerColor = brutal.sand,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.Fullscreen,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                            },
                            testTag = "playground_fullscreen_button",
                        )
                    }
                }

                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    PlaygroundExamples.items.forEach { ex ->
                        BrutalChip(
                            text = ex.title,
                            onClick = {
                                code = ex.code
                                result = null
                                scope.launch {
                                    viewModel.repository.saveDraft("playground-main", ex.code)
                                }
                            },
                            testTag = "playground_example_${ex.id}",
                        )
                    }
                }

                AnimatedVisibility(visible = showCompilerOptions) {
                    Column {
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            listOf("stable", "beta", "nightly").forEach { ch ->
                                BrutalChip(
                                    text = ch,
                                    selected = prefs.playgroundChannel == ch,
                                    onClick = {
                                        scope.launch { viewModel.repository.setPlaygroundChannel(ch) }
                                    },
                                    testTag = "playground_channel_$ch",
                                )
                            }
                            listOf("debug", "release").forEach { m ->
                                BrutalChip(
                                    text = m,
                                    selected = prefs.playgroundMode == m,
                                    onClick = {
                                        scope.launch { viewModel.repository.setPlaygroundMode(m) }
                                    },
                                    testTag = "playground_mode_$m",
                                )
                            }
                            listOf("2021", "2024").forEach { ed ->
                                BrutalChip(
                                    text = ed,
                                    selected = prefs.playgroundEdition == ed,
                                    onClick = { viewModel.setPlaygroundEdition(ed) },
                                    testTag = "playground_edition_$ed",
                                )
                            }
                        }
                    }
                }
            }
        }

        item {
            RustCodeEditor(
                code = code,
                onCodeChange = { updated ->
                    code = updated
                    scope.launch { viewModel.repository.saveDraft("playground-main", updated) }
                },
                title = "main.rs (${prefs.playgroundChannel}/${prefs.playgroundMode}/${prefs.playgroundEdition})",
                minHeight = 250.dp,
                maxHeight = 380.dp,
                isOnline = isOnline,
                isRunning = running,
                onReset = {
                    code = PlaygroundExamples.items.first().code
                    result = null
                    scope.launch { viewModel.repository.deleteDraft("playground-main") }
                },
                onRun = runCode,
            )
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                BrutalButton(
                    text = "Share Code",
                    onClick = {
                        val sendIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_SUBJECT, "main.rs")
                            putExtra(Intent.EXTRA_TEXT, code)
                        }
                        context.startActivity(Intent.createChooser(sendIntent, "Share Rust code"))
                    },
                    containerColor = brutal.sand,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Share,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                    },
                    modifier = Modifier.weight(1f),
                    testTag = "playground_share_button",
                )
                BrutalButton(
                    text = "Save .rs",
                    onClick = { exportLauncher.launch("main.rs") },
                    containerColor = MaterialTheme.colorScheme.surface,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.SaveAlt,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                    },
                    modifier = Modifier.weight(1f),
                    testTag = "playground_export_button",
                )
            }
        }

        result?.let { r ->
            item {
                RustOutputConsole(
                    stdout = r.stdout,
                    stderr = r.stderr,
                    passed = if (r.offlineError) null else r.success,
                    offlineError = r.offlineError,
                )
            }
        }
    }
}
