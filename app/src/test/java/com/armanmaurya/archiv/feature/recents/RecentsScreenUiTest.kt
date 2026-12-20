package com.armanmaurya.archiv.feature.recents

import android.app.Application
import android.net.Uri
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.armanmaurya.archiv.KoinUiTestRule
import com.armanmaurya.archiv.core.theme.PDFScannerTheme
import com.armanmaurya.archiv.domain.model.RecentEntry
import com.armanmaurya.archiv.domain.repository.HistoryRepository
import com.armanmaurya.archiv.domain.repository.SettingsRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h915dp-xxhdpi", application = Application::class)
class RecentsScreenUiTest {

    @get:Rule
    val koinRule = KoinUiTestRule()

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `empty recents screen renders empty state message`() {
        val repo = mockk<HistoryRepository>(relaxed = true) {
            every { observeRecentHistory() } returns flowOf(emptyList())
        }
        val settingsRepo = mockk<SettingsRepository>(relaxed = true) {
            every { recentsGridView } returns flowOf(true)
        }
        val viewModel = RecentsViewModel(repo, settingsRepo)

        composeRule.setContent {
            PDFScannerTheme(dynamicColor = false) {
                RecentsScreen(
                    viewModel = viewModel,
                    onOpenDocument = {},
                    onOpenExternalDocument = {}
                )
            }
        }

        composeRule.onNodeWithText("Recent").assertIsDisplayed()
        composeRule.onNodeWithText("No recent documents").assertIsDisplayed()
    }

    @Test
    fun `populated recents screen toggles view mode, opens items, and deletes entry`() {
        val entries = listOf(
            RecentEntry(
                uri = "song.mp3",
                displayName = "song.mp3",
                fileSizeBytes = 3072L,
                accessedAtMillis = 5000L,
                isExternal = false,
                filePath = "/tmp/song.mp3"
            ),
            RecentEntry(
                uri = "content://downloads/report.csv",
                displayName = "report.csv",
                fileSizeBytes = 1024L,
                accessedAtMillis = 4000L,
                isExternal = true,
                filePath = "content://downloads/report.csv"
            )
        )
        val repo = mockk<HistoryRepository>(relaxed = true) {
            every { observeRecentHistory() } returns flowOf(entries)
        }
        val gridViewFlow = MutableStateFlow(true)
        val settingsRepo = mockk<SettingsRepository>(relaxed = true) {
            every { recentsGridView } returns gridViewFlow
            coEvery { setRecentsGridView(any()) } answers { gridViewFlow.value = firstArg() }
        }
        val viewModel = RecentsViewModel(repo, settingsRepo)
        var openedDoc: String? = null
        var openedExt: Uri? = null

        composeRule.setContent {
            PDFScannerTheme(dynamicColor = false) {
                RecentsScreen(
                    viewModel = viewModel,
                    onOpenDocument = { openedDoc = it },
                    onOpenExternalDocument = { openedExt = it }
                )
            }
        }

        composeRule.onNodeWithText("song").assertIsDisplayed()
        composeRule.onNodeWithText("report").assertIsDisplayed()

        // Toggle compact grid -> list view
        composeRule.onNodeWithContentDescription("Switch to List View").performClick()
        composeRule.onNodeWithContentDescription("Switch to Grid View").assertIsDisplayed()

        // Open internal document
        composeRule.onNodeWithText("song").performClick()
        assertEquals("song.mp3", openedDoc)

        // Open external document
        composeRule.onNodeWithText("report").performClick()
        assertEquals("content://downloads/report.csv", openedExt.toString())

        // Delete first entry via overflow menu
        composeRule.onAllNodes(androidx.compose.ui.test.hasContentDescription("More actions"))[0].performClick()
        composeRule.onNodeWithText("Delete").performClick()
        coVerify { repo.removeFromHistory("song.mp3") }
    }
}
