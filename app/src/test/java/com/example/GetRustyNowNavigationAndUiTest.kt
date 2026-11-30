package com.example

import android.app.Application
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.CachedVideoEntity
import com.example.ui.components.OnboardingWelcomeDialog
import com.example.ui.screens.OfflineCenterScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.GetRustyTheme
import com.example.ui.viewmodel.AppViewModel
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-xxhdpi")
class GetRustyNowNavigationAndUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var app: GetRustyNowApp
    private lateinit var viewModel: AppViewModel

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        app = context as GetRustyNowApp
        runBlocking {
            app.repository.setOnboardingCompleted(true)
            app.repository.setDarkMode(false)
            app.repository.setOfflineOnlyMode(false)
            app.repository.setBatterySaverEnabled(true)
            app.repository.setSyncOnWifiOnly(false)
        }
        viewModel = AppViewModel(app)
    }

    @Test
    fun `looping through multiple lessons then pressing back returns directly to home`() {
        composeRule.setContent {
            GetRustyTheme(darkTheme = false) {
                GetRustyNowShell(viewModel = viewModel)
            }
        }

        // Wait until catalog finishes loading and Home dashboard renders
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("nav_course").fetchSemanticsNodes().isNotEmpty()
        }

        // Go to Course tab -> open Lesson #1 -> click Next -> Lesson #2 -> click Back
        composeRule.onNodeWithTag("nav_course").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("course_list").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("course_list").performScrollToNode(hasAnyDescendant(hasTestTag("course_lesson_row_1")))
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("course_lesson_row_1").assertIsDisplayed().performClick()

        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("lesson_list").fetchSemanticsNodes().isNotEmpty()
        }

        composeRule.onNodeWithTag("lesson_list").performScrollToNode(hasTestTag("lesson_next_button"))
        composeRule.onNodeWithTag("lesson_next_button").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("lesson_back_button").fetchSemanticsNodes().isNotEmpty()
        }

        // Scroll back to top of lesson_list so lesson_back_button is visible and click it
        composeRule.onNodeWithTag("lesson_list").performScrollToNode(hasTestTag("lesson_back_button"))
        composeRule.onNodeWithTag("lesson_back_button").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("dashboard_hero_card").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("dashboard_hero_card").assertIsDisplayed()
    }

    @Test
    fun `offline video library shows persistent offline banner and filters cached videos`() {
        runBlocking {
            app.repository.setOfflineOnlyMode(true)
            app.repository.dao().upsertCachedVideo(
                CachedVideoEntity(
                    lessonPosition = 1,
                    youtubeId = "id1",
                    title = "Rust Cargo Setup",
                    authorName = "Francesco Ciulla",
                    thumbnailUrl = "",
                    summaryText = "Intro to Cargo",
                    status = "READY",
                    progressPercent = 100,
                )
            )
            app.repository.dao().upsertCachedVideo(
                CachedVideoEntity(
                    lessonPosition = 6,
                    youtubeId = "id6",
                    title = "Ownership Rules",
                    authorName = "Francesco Ciulla",
                    thumbnailUrl = "",
                    summaryText = "Borrow checker",
                    status = "READY",
                    progressPercent = 100,
                )
            )
        }

        composeRule.setContent {
            GetRustyTheme(darkTheme = false) {
                OfflineCenterScreen(
                    viewModel = viewModel,
                    onNavigateBack = {},
                    onOpenLesson = {},
                )
            }
        }

        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("offline_persistent_banner").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("offline_persistent_banner").assertIsDisplayed()
        composeRule.onNodeWithText("Offline-only mode • Showing saved library").assertIsDisplayed()

        // Scroll to search card and filter cached videos by "Ownership"
        composeRule.onNodeWithTag("offline_list").performScrollToNode(hasTestTag("offline_search_card"))
        composeRule.onNodeWithTag("offline_search_input").performTextInput("Ownership")
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("offline_video_item_1").fetchSemanticsNodes().isEmpty()
        }
        composeRule.onNodeWithTag("offline_list").performScrollToNode(hasTestTag("offline_video_item_6"))
        composeRule.onNodeWithTag("offline_video_item_6").assertIsDisplayed()
    }

    @Test
    fun `settings screen toggles preferences and opens reset dialog`() {
        composeRule.setContent {
            GetRustyTheme(darkTheme = false) {
                SettingsScreen(
                    viewModel = viewModel,
                    onNavigateBack = {},
                    onOpenOfflineLibrary = {},
                    onStartAppTour = {},
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_list").performScrollToNode(hasTestTag("settings_power_network_card"))
        composeRule.onNodeWithTag("settings_offline_only_switch")
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()
        waitUntilCondition { viewModel.userPrefs.value.offlineOnlyMode }
        assertTrue(viewModel.userPrefs.value.offlineOnlyMode)

        composeRule.onNodeWithTag("settings_battery_saver_switch")
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()
        waitUntilCondition { !viewModel.userPrefs.value.batterySaverEnabled }
        assertFalse(viewModel.userPrefs.value.batterySaverEnabled)

        composeRule.onNodeWithTag("settings_wifi_only_switch")
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()
        waitUntilCondition { viewModel.userPrefs.value.syncOnWifiOnly }
        assertTrue(viewModel.userPrefs.value.syncOnWifiOnly)

        composeRule.onNodeWithTag("settings_list").performScrollToNode(hasTestTag("settings_actions_card"))
        composeRule.onNodeWithTag("settings_reset_progress_button").performScrollTo().performClick()
        composeRule.onNodeWithTag("settings_confirm_reset_button").assertIsDisplayed()
    }

    @Test
    fun `onboarding next and finish buttons stay visible without scrolling even on compact screens`() {
        var dismissed = false
        var startedTour = false

        // Simulate a compact/short phone screen (320dp x 480dp)
        composeRule.setContent {
            GetRustyTheme(darkTheme = false) {
                Box(modifier = Modifier.size(width = 320.dp, height = 480.dp)) {
                    OnboardingWelcomeDialog(
                        onDismissFinish = { dismissed = true },
                        onStartGuidedTour = { startedTour = true },
                    )
                }
            }
        }

        composeRule.onNodeWithTag("onboarding_skip_button").assertIsDisplayed()
        composeRule.onNodeWithTag("onboarding_live_tour_shortcut").assertIsDisplayed()
        composeRule.onNodeWithTag("onboarding_next_button").assertIsDisplayed()

        // Step through all slides using Next without any manual scrolling
        repeat(4) {
            composeRule.onNodeWithTag("onboarding_next_button").assertIsDisplayed().performClick()
            composeRule.waitForIdle()
        }

        composeRule.onNodeWithTag("onboarding_back_button").assertIsDisplayed()
        composeRule.onNodeWithTag("onboarding_start_tour_button").assertIsDisplayed().performClick()
        assertTrue(startedTour)
        assertFalse(dismissed)
    }

    @Test
    fun `viewmodel factory creates AppViewModel with repository and loads catalog uiState`() {
        val factory = AppViewModel.provideFactory(app.repository)
        val created = factory.create(AppViewModel::class.java)
        waitUntilCondition { !created.uiState.value.loading }
        assertTrue(created.uiState.value.course.lessons.size >= 50)
    }

    private fun waitUntilCondition(timeoutMillis: Long = 5_000L, condition: () -> Boolean) {
        val deadline = System.currentTimeMillis() + timeoutMillis
        while (!condition()) {
            if (System.currentTimeMillis() >= deadline) {
                throw AssertionError("Timed out after ${timeoutMillis}ms waiting for condition")
            }
            Thread.sleep(25)
            composeRule.waitForIdle()
        }
    }
}
