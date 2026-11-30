package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.components.BrutalButton
import com.example.ui.components.BrutalCard
import com.example.ui.components.BrutalChip
import com.example.ui.components.BrutalKicker
import com.example.ui.components.BrutalProgressBar
import com.example.ui.theme.LocalBrutalPalette
import com.example.ui.viewmodel.AppViewModel

@Composable
fun BookScreen(
    viewModel: AppViewModel,
    onOpenChapter: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val catalog by viewModel.catalog.collectAsStateWithLifecycle()
    val prefs by viewModel.userPrefs.collectAsStateWithLifecycle()
    val readSlugs by viewModel.readBookSlugs.collectAsStateWithLifecycle()
    val brutal = LocalBrutalPalette.current
    val context = LocalContext.current

    val isFull = prefs.bookEdition != "condensed"
    val fullChapters = catalog.fullBook.flatMap { it.chapters }
    val condensedChapters = catalog.condensedBook.flatMap { it.chapters }

    val totalCount = if (isFull) fullChapters.size else condensedChapters.size
    val readCount = if (isFull) {
        fullChapters.count { readSlugs.contains(it.slug) }
    } else {
        condensedChapters.count { readSlugs.contains(it.slug) }
    }

    val continueSlug = if (isFull) {
        fullChapters.firstOrNull { !readSlugs.contains(it.slug) }?.slug
            ?: fullChapters.firstOrNull()?.slug
    } else {
        condensedChapters.firstOrNull { !readSlugs.contains(it.slug) }?.slug
            ?: condensedChapters.firstOrNull()?.slug
    }

    var expandedParts by remember { mutableStateOf(setOf(1)) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            BrutalCard(
                containerColor = MaterialTheme.colorScheme.surface,
                contentPadding = PaddingValues(14.dp),
                testTag = "book_overview_card",
            ) {
                BrutalKicker(text = "The Rust Programming Language • Offline")
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "$readCount of $totalCount chapters read",
                    style = MaterialTheme.typography.titleLarge,
                )
                Spacer(Modifier.height(8.dp))
                BrutalProgressBar(
                    progress = if (totalCount > 0) readCount.toFloat() / totalCount else 0f,
                    height = 10.dp,
                )
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    BrutalChip(
                        text = "Full (${fullChapters.size})",
                        selected = isFull,
                        onClick = { viewModel.setBookEdition("full") },
                        modifier = Modifier.weight(1f),
                        testTag = "book_edition_full",
                    )
                    BrutalChip(
                        text = "Condensed (${condensedChapters.size})",
                        selected = !isFull,
                        onClick = { viewModel.setBookEdition("condensed") },
                        modifier = Modifier.weight(1f),
                        testTag = "book_edition_condensed",
                    )
                }
                if (continueSlug != null) {
                    Spacer(Modifier.height(12.dp))
                    BrutalButton(
                        text = if (readCount == 0) "Start Reading" else "Continue Reading",
                        onClick = { onOpenChapter(continueSlug) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.MenuBook,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(18.dp),
                            )
                        },
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "book_continue_button",
                    )
                }
            }
        }

        if (isFull) {
            items(catalog.fullBook, key = { it.n }) { mod ->
                val modRead = mod.chapters.count { readSlugs.contains(it.slug) }
                val isExpanded = expandedParts.contains(mod.n)

                BrutalCard(
                    containerColor = MaterialTheme.colorScheme.surface,
                    shadowOffset = 3.dp,
                    contentPadding = PaddingValues(0.dp),
                    testTag = "book_full_module_${mod.n}",
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(if (isExpanded) brutal.sand else MaterialTheme.colorScheme.surface)
                            .clickable {
                                expandedParts = if (isExpanded) expandedParts - mod.n else expandedParts + mod.n
                            }
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Part %02d • $modRead/${mod.chapters.size} read".format(mod.n),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Text(text = mod.title, style = MaterialTheme.typography.titleMedium)
                        }
                        Icon(
                            imageVector = if (isExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = if (isExpanded) "Collapse part" else "Expand part",
                        )
                    }

                    AnimatedVisibility(visible = isExpanded) {
                        Column {
                            mod.chapters.forEach { ch ->
                                val isRead = readSlugs.contains(ch.slug)
                                val label = if (ch.chapter == 0 && ch.section == 0) "Intro"
                                else if (ch.chapter >= 22) "App"
                                else "${ch.chapter}.${ch.section}"

                                HorizontalDivider(thickness = 0.5.dp, color = brutal.border.copy(alpha = 0.6f))
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .defaultMinSize(minHeight = 50.dp)
                                        .testTag("book_chapter_row_${ch.slug}")
                                        .clickable { onOpenChapter(ch.slug) }
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .width(46.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(if (isRead) brutal.success else brutal.sand)
                                            .padding(vertical = 4.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        if (isRead) {
                                            Icon(
                                                imageVector = Icons.Rounded.Check,
                                                contentDescription = "Read",
                                                tint = Color.White,
                                                modifier = Modifier.size(15.dp),
                                            )
                                        } else {
                                            Text(
                                                text = label,
                                                style = MaterialTheme.typography.labelSmall,
                                            )
                                        }
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Text(
                                        text = ch.title,
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        } else {
            items(catalog.condensedBook, key = { it.n }) { mod ->
                val modRead = mod.chapters.count { readSlugs.contains(it.slug) }
                val isExpanded = expandedParts.contains(mod.n)

                BrutalCard(
                    containerColor = MaterialTheme.colorScheme.surface,
                    shadowOffset = 3.dp,
                    contentPadding = PaddingValues(0.dp),
                    testTag = "book_condensed_module_${mod.n}",
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(if (isExpanded) brutal.sand else MaterialTheme.colorScheme.surface)
                            .clickable {
                                expandedParts = if (isExpanded) expandedParts - mod.n else expandedParts + mod.n
                            }
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Module %02d • $modRead/${mod.chapters.size} read".format(mod.n),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Text(text = mod.title, style = MaterialTheme.typography.titleMedium)
                        }
                        Icon(
                            imageVector = if (isExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = if (isExpanded) "Collapse module" else "Expand module",
                        )
                    }

                    AnimatedVisibility(visible = isExpanded) {
                        Column {
                            mod.chapters.forEach { ch ->
                                val isRead = readSlugs.contains(ch.slug)
                                HorizontalDivider(thickness = 0.5.dp, color = brutal.border.copy(alpha = 0.6f))
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .defaultMinSize(minHeight = 54.dp)
                                        .testTag("book_chapter_row_${ch.slug}")
                                        .clickable { onOpenChapter(ch.slug) }
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(CircleShape)
                                            .background(if (isRead) brutal.success else brutal.sand),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        if (isRead) {
                                            Icon(
                                                imageVector = Icons.Rounded.Check,
                                                contentDescription = "Read",
                                                tint = Color.White,
                                                modifier = Modifier.size(15.dp),
                                            )
                                        } else {
                                            Text(
                                                text = "${ch.n}",
                                                style = MaterialTheme.typography.labelSmall,
                                            )
                                        }
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = ch.title,
                                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                        )
                                        Text(
                                            text = "${ch.minutes} min read",
                                            style = MaterialTheme.typography.bodySmall,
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

        // Official Rust Book Reference Link underneath
        item {
            BrutalCard(
                containerColor = brutal.sand,
                shadowOffset = 2.dp,
                contentPadding = PaddingValues(14.dp),
                testTag = "book_official_reference_card",
            ) {
                BrutalKicker(text = "Official Online Reference")
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Want to double-check errata or the newest edition online? Open the official Rust Programming Language book anytime.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(10.dp))
                BrutalButton(
                    text = "Open doc.rust-lang.org/book",
                    onClick = {
                        val intent = Intent(
                            Intent.ACTION_VIEW,
                            Uri.parse("https://doc.rust-lang.org/book/"),
                        )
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
                    testTag = "book_official_link_button",
                )
            }
        }
    }
}
