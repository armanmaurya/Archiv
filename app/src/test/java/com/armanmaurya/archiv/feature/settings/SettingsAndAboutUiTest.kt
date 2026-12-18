package com.armanmaurya.archiv.feature.settings

import android.app.Application
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.armanmaurya.archiv.KoinUiTestRule
import com.armanmaurya.archiv.core.theme.PDFScannerTheme
import com.armanmaurya.archiv.domain.repository.BackupRepository
import com.armanmaurya.archiv.domain.repository.SettingsRepository
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h915dp-xxhdpi", application = Application::class)
class SettingsAndAboutUiTest {

    @get:Rule
    val koinRule = KoinUiTestRule()

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `settings screen expands theme options, toggles switches, and navigates to about`() {
        val settingsRepo = mockk<SettingsRepository>(relaxed = true) {
            every { appTheme } returns MutableStateFlow("System")
            every { pureBlack } returns MutableStateFlow(false)
            every { dynamicTheme } returns MutableStateFlow(true)
            every { appLanguage } returns MutableStateFlow("System")
            every { importConflictStrategy } returns MutableStateFlow("RENAME")
            every { storageFolderUri } returns MutableStateFlow(null)
            every { disableUpdateCheck } returns MutableStateFlow(false)
        }
        val backupRepo = mockk<BackupRepository>(relaxed = true)
        val settingsVm = SettingsViewModel(settingsRepo)
        val backupVm = BackupViewModel(backupRepo, settingsRepo)
        var aboutClicked = false

        composeRule.setContent {
            PDFScannerTheme(dynamicColor = false) {
                SettingsScreen(
                    viewModel = settingsVm,
                    backupViewModel = backupVm,
                    onAboutClick = { aboutClicked = true }
                )
            }
        }

        composeRule.onNodeWithText("Settings").assertIsDisplayed()
        composeRule.onNodeWithText("Data & Backup").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Export Backup").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Import Backup").performScrollTo().assertIsDisplayed()

        // Expand theme options and pick Dark
        composeRule.onNodeWithText("Theme").performScrollTo().performClick()
        composeRule.onNodeWithText("Dark").performScrollTo().performClick()
        coVerify { settingsRepo.setAppTheme("DARK") }

        // Toggle Pure black
        composeRule.onNodeWithText("Pure black").performScrollTo().performClick()
        coVerify { settingsRepo.setPureBlack(true) }

        // Click About us
        composeRule.onNodeWithText("About us").performScrollTo().performClick()
        assertTrue(aboutClicked)
    }

    @Test
    fun `about screen displays app info and back navigation`() {
        var backed = false

        composeRule.setContent {
            PDFScannerTheme(dynamicColor = false) {
                AboutScreen(onBackClick = { backed = true })
            }
        }

        composeRule.onNodeWithText("Archiv").assertIsDisplayed()
        composeRule.onNodeWithText("View on GitHub").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("View contributors").performScrollTo().assertIsDisplayed()

        composeRule.onNodeWithContentDescription("Back").performClick()
        assertTrue(backed)
    }
}
