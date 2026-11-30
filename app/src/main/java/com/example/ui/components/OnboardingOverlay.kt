package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.School
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalBrutalPalette
import kotlinx.coroutines.launch

private data class OnboardingSlide(
    val kicker: String,
    val title: String,
    val subtitle: String,
    val icon: ImageVector?,
    val accent: Color,
    val highlights: List<Pair<String, String>>,
)

private val ONBOARDING_SLIDES = listOf(
    OnboardingSlide(
        kicker = "Welcome",
        title = "Say Hello to Rust",
        subtitle = "A friendly space to learn step by step — watch videos, solve tiny puzzles, and read the book offline.",
        icon = null,
        accent = Color(0xFFE05324),
        highlights = listOf(
            "Works Without Internet" to "Every lesson guide, book page, and coding puzzle is already saved inside your app.",
            "Picks Up Where You Left Off" to "Videos remember your exact spot automatically so you never lose your place.",
            "Friendly Help Anytime" to "Tap the ? button at the top right whenever you want to see this tour again.",
        ),
    ),
    OnboardingSlide(
        kicker = "Home Screen",
        title = "Your Simple Starting Point",
        subtitle = "No need to guess what to do next — just tap the big orange button on Home.",
        icon = Icons.Rounded.Home,
        accent = Color(0xFFE05324),
        highlights = listOf(
            "Start / Continue Button" to "Takes you straight to your next lesson.",
            "4 Easy Tiles" to "Jump into Lessons, Puzzles, the Book, or the Code Sandbox in one tap.",
            "Top Bar Icons" to "Tap Online/Offline for saved videos, the chart icon for progress, or Settings for preferences.",
        ),
    ),
    OnboardingSlide(
        kicker = "Lessons & Video",
        title = "Watch & Try One Step at a Time",
        subtitle = "Each lesson splits big ideas into small, calm steps.",
        icon = Icons.Rounded.School,
        accent = Color(0xFF1E8759),
        highlights = listOf(
            "Video Buttons" to "Tap Full Screen for bigger video, Save Offline for travel, or Attach MP4 for your own file.",
            "3 Simple Steps" to "Follow 1. Try It, 2. Code Check, and 3. Wrap Up at your own pace.",
            "Auto Resume" to "Downloaded videos start right back at the second you paused.",
        ),
    ),
    OnboardingSlide(
        kicker = "Puzzles & Book",
        title = "Practice & Official Guide",
        subtitle = "Fix fun mini-programs and read The Rust Book whenever you want.",
        icon = Icons.AutoMirrored.Rounded.MenuBook,
        accent = Color(0xFF2563EB),
        highlights = listOf(
            "Puzzles (Rustlings)" to "Tap Exercises to pick a puzzle, Check to test it, or View Solution if you get stuck.",
            "Full or Quick Summary" to "Pick Quick Summary for short explanations or Full for the complete book.",
            "Official Book Link" to "At the bottom of the book you can always tap the link to open doc.rust-lang.org.",
        ),
    ),
    OnboardingSlide(
        kicker = "Sandbox & Offline",
        title = "Play With Code & Saved Videos",
        subtitle = "Write real Rust code in full screen and find saved videos fast.",
        icon = Icons.Rounded.Code,
        accent = Color(0xFF9333EA),
        highlights = listOf(
            "Full Screen Sandbox" to "Tap Full Screen to hide everything else and focus purely on your code.",
            "Search Saved Videos" to "Use the search box in the Offline Library to filter saved videos instantly.",
            "Swipe Down to Refresh" to "Pull down in the Offline Library to check for fresh video info when online.",
        ),
    ),
)

data class TourStop(
    val route: String,
    val title: String,
    val summary: String,
    val buttonTips: List<String>,
)

val APP_TOUR_STOPS = listOf(
    TourStop(
        route = "home",
        title = "1. Home",
        summary = "Your starting page. Everything important is right here.",
        buttonTips = listOf(
            "Big orange button -> Starts or continues your current lesson",
            "4 tiles -> Open Lessons, Puzzles, Book, or Sandbox",
            "Online/Offline pill at top -> Opens your Offline Video Library",
        ),
    ),
    TourStop(
        route = "course",
        title = "2. Lessons",
        summary = "All 54 lessons grouped into tidy folders that open one at a time.",
        buttonTips = listOf(
            "Search box & pills -> Quickly find lessons you haven't finished yet",
            "Tap any lesson -> Opens the video and step-by-step practice",
        ),
    ),
    TourStop(
        route = "rustlings",
        title = "3. Puzzles",
        summary = "Short, friendly Rust puzzles where you fix small pieces of code.",
        buttonTips = listOf(
            "Exercises button -> Pick any topic folder",
            "Check button -> Tests your fix and shows helpful hints",
            "View Official Solution -> Shows the answer if you need a clue",
        ),
    ),
    TourStop(
        route = "book",
        title = "4. Book",
        summary = "The Rust Programming Language book — readable anytime offline.",
        buttonTips = listOf(
            "Full / Quick Summary -> Choose detailed chapters or fast overviews",
            "Bottom link -> Opens the official doc.rust-lang.org book online",
        ),
    ),
    TourStop(
        route = "playground",
        title = "5. Sandbox",
        summary = "Your open notebook for experimenting with Rust code.",
        buttonTips = listOf(
            "Full Screen button -> Expands the editor across the whole screen",
            "Run button -> Compiles and prints your program output below",
            "Share & Save .rs -> Keep or send your code files",
        ),
    ),
    TourStop(
        route = "offline",
        title = "6. Offline Videos",
        summary = "Search your saved videos and pick up right where you stopped.",
        buttonTips = listOf(
            "Search bar -> Filters saved video titles and notes from Room",
            "Pull down -> Refreshes video info in the background when online",
            "Resume button -> Jumps straight back to your saved timestamp",
        ),
    ),
)

/**
 * Full-screen responsive onboarding overlay rendered inside the main Activity window so
 * edge-to-edge WindowInsets are respected and the pinned Next/Back/Skip buttons stay
 * completely visible without scrolling on any phone, landscape, or tablet screen.
 */
@Composable
fun OnboardingWelcomeDialog(
    onDismissFinish: () -> Unit,
    onStartGuidedTour: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val brutal = LocalBrutalPalette.current
    val pagerState = rememberPagerState(pageCount = { ONBOARDING_SLIDES.size })
    val scope = rememberCoroutineScope()
    val isLast = pagerState.currentPage == ONBOARDING_SLIDES.lastIndex

    BackHandler(onBack = onDismissFinish)

    Surface(
        modifier = modifier
            .fillMaxSize()
            .testTag("onboarding_overlay"),
        color = MaterialTheme.colorScheme.background,
    ) {
        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            containerColor = MaterialTheme.colorScheme.background,
            topBar = {
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    Row(
                        modifier = Modifier
                            .widthIn(max = 580.dp)
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            CrabLogoMark(size = 32.dp)
                            Text(
                                text = "GetRustyNow",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            )
                        }
                        TextButton(
                            onClick = onDismissFinish,
                            modifier = Modifier.testTag("onboarding_skip_button"),
                        ) {
                            Text("Skip", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            },
            bottomBar = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.background),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    HorizontalDivider(thickness = 1.dp, color = brutal.border)
                    Column(
                        modifier = Modifier
                            .widthIn(max = 580.dp)
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        // Smooth Animated Pill Dots
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            repeat(ONBOARDING_SLIDES.size) { index ->
                                val selected = pagerState.currentPage == index
                                val width by animateDpAsState(if (selected) 26.dp else 9.dp, label = "dotW")
                                val color by animateColorAsState(
                                    if (selected) MaterialTheme.colorScheme.primary else brutal.border,
                                    label = "dotC",
                                )
                                Box(
                                    modifier = Modifier
                                        .padding(horizontal = 4.dp)
                                        .width(width)
                                        .height(9.dp)
                                        .clip(CircleShape)
                                        .background(color)
                                        .clickable {
                                            scope.launch { pagerState.animateScrollToPage(index) }
                                        },
                                )
                            }
                        }

                        // Action Buttons pinned cleanly at bottom
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            if (pagerState.currentPage > 0) {
                                BrutalButton(
                                    text = "Back",
                                    onClick = {
                                        scope.launch { pagerState.animateScrollToPage(pagerState.currentPage - 1) }
                                    },
                                    containerColor = brutal.sand,
                                    contentColor = MaterialTheme.colorScheme.onSurface,
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    },
                                    modifier = Modifier.weight(1f),
                                    testTag = "onboarding_back_button",
                                )
                            } else {
                                BrutalButton(
                                    text = "Live Tour",
                                    onClick = onStartGuidedTour,
                                    containerColor = brutal.sand,
                                    contentColor = MaterialTheme.colorScheme.onSurface,
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Rounded.Explore,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    },
                                    modifier = Modifier.weight(1f),
                                    testTag = "onboarding_live_tour_shortcut",
                                )
                            }

                            if (!isLast) {
                                BrutalButton(
                                    text = "Next",
                                    onClick = {
                                        scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onPrimary,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    },
                                    modifier = Modifier.weight(1f),
                                    testTag = "onboarding_next_button",
                                )
                            } else {
                                BrutalButton(
                                    text = "Start Tour",
                                    onClick = onStartGuidedTour,
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary,
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Rounded.Explore,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onPrimary,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    },
                                    modifier = Modifier.weight(1.15f),
                                    testTag = "onboarding_start_tour_button",
                                )
                            }
                        }
                    }
                }
            },
        ) { innerPadding ->
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                contentAlignment = Alignment.TopCenter,
            ) {
                val isCompactHeight = maxHeight < 420.dp
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier
                        .widthIn(max = 580.dp)
                        .fillMaxSize(),
                ) { page ->
                    val slide = ONBOARDING_SLIDES[page]
                    BrutalCard(
                        containerColor = MaterialTheme.colorScheme.surface,
                        contentPadding = PaddingValues(if (isCompactHeight) 14.dp else 20.dp),
                        modifier = Modifier.fillMaxSize(),
                        testTag = "onboarding_slide_$page",
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(if (isCompactHeight) 10.dp else 14.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                if (slide.icon == null) {
                                    CrabLogoMark(size = if (isCompactHeight) 44.dp else 54.dp)
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .size(if (isCompactHeight) 44.dp else 52.dp)
                                            .clip(CircleShape)
                                            .background(slide.accent.copy(alpha = 0.12f)),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = slide.icon,
                                            contentDescription = null,
                                            tint = slide.accent,
                                            modifier = Modifier.size(if (isCompactHeight) 22.dp else 26.dp),
                                        )
                                    }
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    BrutalKicker(text = slide.kicker, color = slide.accent)
                                    Text(
                                        text = slide.title,
                                        style = if (isCompactHeight) {
                                            MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                                        } else {
                                            MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold)
                                        },
                                    )
                                }
                            }

                            Text(
                                text = slide.subtitle,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )

                            slide.highlights.forEach { (heading, desc) ->
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(brutal.sand)
                                        .padding(if (isCompactHeight) 11.dp else 14.dp),
                                    verticalArrangement = Arrangement.spacedBy(3.dp),
                                ) {
                                    Text(
                                        text = heading,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = desc,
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
}

@Composable
fun GuidedTourBanner(
    stopIndex: Int,
    totalStops: Int,
    stop: TourStop,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onFinish: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val brutal = LocalBrutalPalette.current
    val isLast = stopIndex >= totalStops - 1

    BoxWithConstraints(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.BottomCenter,
    ) {
        val maxCardHeight = (maxHeight * 0.65f).coerceAtLeast(220.dp)

        Surface(
            modifier = Modifier
                .widthIn(max = 580.dp)
                .fillMaxWidth()
                .heightIn(max = maxCardHeight)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, brutal.border),
            shadowElevation = 6.dp,
        ) {
            AnimatedContent(targetState = stop, label = "tourStop") { current ->
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            BrutalBadge(
                                text = "${stopIndex + 1} / $totalStops",
                                backgroundColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                                textColor = MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                text = current.title,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        IconButton(
                            onClick = onFinish,
                            modifier = Modifier
                                .size(36.dp)
                                .testTag("tour_close_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Close guided tour",
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }

                    Column(
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = current.summary,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(brutal.sand)
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            current.buttonTips.forEach { tip ->
                                Text(
                                    text = "• $tip",
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (stopIndex > 0) {
                            BrutalButton(
                                text = "Back",
                                onClick = onPrev,
                                containerColor = brutal.sand,
                                contentColor = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f),
                                testTag = "tour_prev_button",
                            )
                        } else {
                            BrutalButton(
                                text = "Close",
                                onClick = onFinish,
                                containerColor = brutal.sand,
                                contentColor = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f),
                                testTag = "tour_skip_button",
                            )
                        }
                        BrutalButton(
                            text = if (isLast) "Done" else "Next",
                            onClick = if (isLast) onFinish else onNext,
                            containerColor = if (isLast) brutal.success else MaterialTheme.colorScheme.primary,
                            contentColor = Color.White,
                            modifier = Modifier.weight(1.4f),
                            testTag = "tour_next_button",
                        )
                    }
                }
            }
        }
    }
}
