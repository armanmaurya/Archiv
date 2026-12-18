package com.armanmaurya.archiv.feature.documents.components

import android.app.Application
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.armanmaurya.archiv.KoinUiTestRule
import com.armanmaurya.archiv.core.theme.PDFScannerTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h915dp-xxhdpi", application = Application::class)
class FloatingNavBarUiTest {

    @get:Rule
    val koinRule = KoinUiTestRule()

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `bottom bar navigates destinations and expands expressive FAB menu`() {
        var navigated: NavDestination? = null
        var importedClicked = false
        var scanClicked = false

        composeRule.setContent {
            PDFScannerTheme(dynamicColor = false) {
                BottomBarWithFab(
                    currentDestination = NavDestination.DOCUMENTS,
                    onNavigate = { navigated = it },
                    onOpenScanner = { scanClicked = true },
                    onImportPdf = { importedClicked = true }
                )
            }
        }

        // Expand FAB menu
        composeRule.onNodeWithContentDescription("Add").performClick()
        composeRule.onNodeWithText("Import File").assertIsDisplayed()
        composeRule.onNodeWithText("Scan").assertIsDisplayed()

        composeRule.onNodeWithText("Import File").performClick()
        assertTrue(importedClicked)

        // Expand again and click Scan
        composeRule.onNodeWithContentDescription("Add").performClick()
        composeRule.onNodeWithText("Scan").performClick()
        assertTrue(scanClicked)

        // Navigate to Settings pill
        composeRule.onNodeWithContentDescription("Settings").performClick()
        assertEquals(NavDestination.SETTINGS, navigated)
    }
}
