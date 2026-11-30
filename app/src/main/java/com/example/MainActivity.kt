package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.ui.components.APP_TOUR_STOPS
import com.example.ui.components.CrabLogoMark
import com.example.ui.components.GuidedTourBanner
import com.example.ui.components.NetworkStatusPill
import com.example.ui.components.OnboardingWelcomeDialog
import com.example.ui.screens.AnalyticsScreen
import com.example.ui.screens.BookChapterScreen
import com.example.ui.screens.BookScreen
import com.example.ui.screens.CourseScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.LessonScreen
import com.example.ui.screens.OfflineCenterScreen
import com.example.ui.screens.PlaygroundScreen
import com.example.ui.screens.RustlingsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.GetRustyTheme
import com.example.ui.theme.LocalBrutalPalette
import com.example.ui.viewmodel.AppViewModel

object Routes {
    const val HOME = "home"
    const val COURSE = "course"
    const val RUSTLINGS = "rustlings"
    const val BOOK = "book"
    const val PLAYGROUND = "playground"
    const val ANALYTICS = "analytics"
    const val OFFLINE = "offline"
    const val SETTINGS = "settings"
    const val LESSON = "lesson/{position}"
    const val BOOK_CHAPTER = "book_chapter/{slug}"

    fun lesson(position: Int) = "lesson/$position"
    fun bookChapter(slug: String) = "book_chapter/$slug"
}

private data class TopTab(
    val route: String,
    val labelRes: Int,
    val icon: ImageVector,
    val testTag: String,
)

private val TOP_TABS = listOf(
    TopTab(Routes.HOME, R.string.nav_home, Icons.Rounded.Home, "nav_home"),
    TopTab(Routes.COURSE, R.string.nav_course, Icons.Rounded.School, "nav_course"),
    TopTab(Routes.RUSTLINGS, R.string.nav_rustlings, Icons.Rounded.Extension, "nav_rustlings"),
    TopTab(Routes.BOOK, R.string.nav_book, Icons.AutoMirrored.Rounded.MenuBook, "nav_book"),
    TopTab(Routes.PLAYGROUND, R.string.nav_playground, Icons.Rounded.Code, "nav_playground"),
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val app = LocalContext.current.applicationContext as GetRustyNowApp
            val viewModel: AppViewModel = viewModel(
                factory = AppViewModel.provideFactory(app.repository),
            )
            val prefs by viewModel.userPrefs.collectAsStateWithLifecycle()
            GetRustyTheme(darkTheme = prefs.isDarkMode) {
                GetRustyNowShell(viewModel = viewModel)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun GetRustyNowShell(viewModel: AppViewModel) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()
    val onboardingCompleted by viewModel.onboardingCompleted.collectAsStateWithLifecycle()
    val brutal = LocalBrutalPalette.current

    var showOnboardingSlides by remember { mutableStateOf(false) }
    var autoTriggeredOnce by remember { mutableStateOf(false) }
    var tourStopIndex by remember { mutableStateOf<Int?>(null) }

    LaunchedEffect(onboardingCompleted) {
        if (onboardingCompleted == false && !autoTriggeredOnce) {
            autoTriggeredOnce = true
            showOnboardingSlides = true
        }
    }

    val showPrimaryNav = currentRoute in TOP_TABS.map { it.route }

    fun navigateTopTab(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    fun navigateToTourStop(index: Int) {
        val clamped = index.coerceIn(0, APP_TOUR_STOPS.lastIndex)
        tourStopIndex = clamped
        val route = APP_TOUR_STOPS[clamped].route
        if (route == Routes.OFFLINE) {
            navController.navigate(Routes.OFFLINE) {
                launchSingleTop = true
            }
        } else {
            navigateTopTab(route)
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            topBar = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.background),
                ) {
                    TopAppBar(
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.background,
                            titleContentColor = MaterialTheme.colorScheme.onSurface,
                        ),
                        title = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                CrabLogoMark(size = 32.dp)
                                Text(
                                    text = stringResource(id = R.string.app_name),
                                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                )
                            }
                        },
                        actions = {
                            NetworkStatusPill(
                                isOnline = isOnline,
                                onClick = { navController.navigate(Routes.OFFLINE) },
                            )
                            IconButton(
                                onClick = { showOnboardingSlides = true },
                                modifier = Modifier.testTag("topbar_tour_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.HelpOutline,
                                    contentDescription = stringResource(id = R.string.cd_app_tour),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            IconButton(
                                onClick = { navController.navigate(Routes.ANALYTICS) },
                                modifier = Modifier.testTag("topbar_analytics_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Insights,
                                    contentDescription = stringResource(id = R.string.cd_analytics),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            IconButton(
                                onClick = { navController.navigate(Routes.SETTINGS) { launchSingleTop = true } },
                                modifier = Modifier.testTag("topbar_settings_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Settings,
                                    contentDescription = stringResource(id = R.string.cd_settings),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        },
                    )
                    HorizontalDivider(thickness = 1.dp, color = brutal.border)
                }
            },
            bottomBar = {
                if (showPrimaryNav && !useRail) {
                    Column {
                        HorizontalDivider(thickness = 1.dp, color = brutal.border)
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface,
                            tonalElevation = 0.dp,
                        ) {
                            TOP_TABS.forEach { tab ->
                                val selected = currentRoute == tab.route
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { navigateTopTab(tab.route) },
                                    icon = {
                                        Icon(
                                            imageVector = tab.icon,
                                            contentDescription = stringResource(id = tab.labelRes),
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = stringResource(id = tab.labelRes),
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                letterSpacing = 0.sp,
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                            ),
                                            maxLines = 1,
                                        )
                                    },
                                    modifier = Modifier.testTag(tab.testTag),
                                )
                            }
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
                    .padding(innerPadding),
            ) {
                if (showPrimaryNav && useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxHeight(),
                    ) {
                        Spacer(Modifier.size(8.dp))
                        TOP_TABS.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTopTab(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = tab.icon,
                                        contentDescription = stringResource(id = tab.labelRes),
                                    )
                                },
                                label = {
                                    Text(
                                        text = stringResource(id = tab.labelRes),
                                        style = MaterialTheme.typography.labelSmall,
                                    )
                                },
                                modifier = Modifier.testTag(tab.testTag),
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    NavHost(
                        navController = navController,
                        startDestination = Routes.HOME,
                        modifier = Modifier
                            .fillMaxHeight()
                            .widthIn(max = 960.dp)
                            .fillMaxWidth(),
                    ) {
                        composable(Routes.HOME) {
                            DashboardScreen(
                                viewModel = viewModel,
                                onOpenCourse = { navigateTopTab(Routes.COURSE) },
                                onOpenLesson = { pos -> navController.navigate(Routes.lesson(pos)) },
                                onOpenBook = { navigateTopTab(Routes.BOOK) },
                                onOpenRustlings = { navigateTopTab(Routes.RUSTLINGS) },
                                onOpenPlayground = { navigateTopTab(Routes.PLAYGROUND) },
                                onOpenAnalytics = { navController.navigate(Routes.ANALYTICS) },
                                onOpenOfflineCenter = { navController.navigate(Routes.OFFLINE) },
                            )
                        }

                        composable(Routes.COURSE) {
                            CourseScreen(
                                viewModel = viewModel,
                                onOpenLesson = { pos -> navController.navigate(Routes.lesson(pos)) },
                            )
                        }

                        composable(Routes.RUSTLINGS) {
                            RustlingsScreen(viewModel = viewModel)
                        }

                        composable(Routes.BOOK) {
                            BookScreen(
                                viewModel = viewModel,
                                onOpenChapter = { slug -> navController.navigate(Routes.bookChapter(slug)) },
                            )
                        }

                        composable(Routes.PLAYGROUND) {
                            PlaygroundScreen(viewModel = viewModel)
                        }

                        composable(Routes.ANALYTICS) {
                            AnalyticsScreen(
                                viewModel = viewModel,
                                onNavigateBack = { navController.popBackStack() },
                                onOpenLesson = { pos -> navController.navigate(Routes.lesson(pos)) },
                            )
                        }

                        composable(Routes.OFFLINE) {
                            OfflineCenterScreen(
                                viewModel = viewModel,
                                onNavigateBack = { navController.popBackStack() },
                                onOpenLesson = { pos -> navController.navigate(Routes.lesson(pos)) },
                                onStartAppTour = { navigateToTourStop(0) },
                                onOpenSettings = { navController.navigate(Routes.SETTINGS) { launchSingleTop = true } },
                            )
                        }

                        composable(Routes.SETTINGS) {
                            SettingsScreen(
                                viewModel = viewModel,
                                onNavigateBack = { navController.popBackStack() },
                                onOpenOfflineLibrary = {
                                    navController.navigate(Routes.OFFLINE) { launchSingleTop = true }
                                },
                                onStartAppTour = { navigateToTourStop(0) },
                            )
                        }

                        composable(
                            route = Routes.LESSON,
                            arguments = listOf(navArgument("position") { type = NavType.IntType }),
                        ) { entry ->
                            val pos = entry.arguments?.getInt("position") ?: 1
                            LessonScreen(
                                position = pos,
                                viewModel = viewModel,
                                onNavigateBack = {
                                    if (!navController.popBackStack(Routes.HOME, inclusive = false)) {
                                        navigateTopTab(Routes.HOME)
                                    }
                                },
                                onOpenLesson = { nextPos ->
                                    navController.navigate(Routes.lesson(nextPos)) {
                                        popUpTo(Routes.LESSON) { inclusive = true }
                                    }
                                },
                                onOpenBookChapter = { slug ->
                                    navController.navigate(Routes.bookChapter(slug))
                                },
                            )
                        }

                        composable(
                            route = Routes.BOOK_CHAPTER,
                            arguments = listOf(navArgument("slug") { type = NavType.StringType }),
                        ) { entry ->
                            val slug = entry.arguments?.getString("slug") ?: "01-01-installation"
                            BookChapterScreen(
                                slug = slug,
                                viewModel = viewModel,
                                onNavigateBack = { navController.popBackStack() },
                                onOpenChapter = { nextSlug ->
                                    navController.navigate(Routes.bookChapter(nextSlug)) {
                                        popUpTo(Routes.BOOK_CHAPTER) { inclusive = true }
                                    }
                                },
                            )
                        }
                    }

                    androidx.compose.animation.AnimatedVisibility(
                        visible = tourStopIndex != null,
                        enter = slideInVertically { it } + fadeIn(),
                        exit = slideOutVertically { it } + fadeOut(),
                        modifier = Modifier.align(Alignment.BottomCenter),
                    ) {
                        val idx = tourStopIndex ?: 0
                        GuidedTourBanner(
                            stopIndex = idx,
                            totalStops = APP_TOUR_STOPS.size,
                            stop = APP_TOUR_STOPS[idx],
                            onPrev = {
                                if (idx > 0) navigateToTourStop(idx - 1)
                            },
                            onNext = {
                                if (idx < APP_TOUR_STOPS.lastIndex) {
                                    navigateToTourStop(idx + 1)
                                } else {
                                    tourStopIndex = null
                                }
                            },
                            onFinish = {
                                tourStopIndex = null
                                viewModel.setOnboardingCompleted(true)
                            },
                        )
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = showOnboardingSlides,
            enter = fadeIn(),
            exit = fadeOut(),
        ) {
            OnboardingWelcomeDialog(
                onDismissFinish = {
                    showOnboardingSlides = false
                    viewModel.setOnboardingCompleted(true)
                },
                onStartGuidedTour = {
                    showOnboardingSlides = false
                    viewModel.setOnboardingCompleted(true)
                    navigateToTourStop(0)
                },
            )
        }
    }
}
