package com.armanmaurya.archiv.feature.crash

import android.app.Application
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.armanmaurya.archiv.KoinUiTestRule
import com.armanmaurya.archiv.core.theme.PDFScannerTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h915dp-xxhdpi", application = Application::class)
class CrashScreenUiTest {

    @get:Rule
    val koinRule = KoinUiTestRule()

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `crash screen displays log and invokes share copy and restart callbacks`() {
        var shared = false
        var copied = false
        var restarted = false

        composeRule.setContent {
            PDFScannerTheme(dynamicColor = false) {
                CrashScreen(
                    crashLog = "java.lang.IllegalStateException: Boom!",
                    onCopyClick = { copied = true },
                    onShareClick = { shared = true },
                    onRestartClick = { restarted = true }
                )
            }
        }

        composeRule.onNodeWithText("Whoops!").assertIsDisplayed()
        composeRule.onNodeWithText("java.lang.IllegalStateException: Boom!").assertIsDisplayed()

        composeRule.onNodeWithText("Share crash logs").performClick()
        assertTrue(shared)

        composeRule.onNodeWithText("Copy to clipboard").performClick()
        assertTrue(copied)

        composeRule.onNodeWithText("Restart application").performClick()
        assertTrue(restarted)
    }
}
