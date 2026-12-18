package com.armanmaurya.archiv.feature.scanner

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.armanmaurya.archiv.KoinUiTestRule
import com.armanmaurya.archiv.core.theme.PDFScannerTheme
import com.armanmaurya.archiv.domain.repository.DocumentLibraryRepository
import com.armanmaurya.archiv.feature.scanner.pdf.ScannedPdfGenerator
import io.mockk.mockk
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.io.FileOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h915dp-xxhdpi", application = Application::class)
class ScannerAndEditorUiTest {

    @get:Rule(order = 0)
    val koinRule = KoinUiTestRule()

    @get:Rule(order = 1)
    val tempFolder = TemporaryFolder()

    @get:Rule(order = 2)
    val composeRule = createComposeRule()

    private fun createViewModel(): ScannerViewModel = ScannerViewModel(
        pdfGenerator = mockk<ScannedPdfGenerator>(relaxed = true),
        documentRepository = mockk<DocumentLibraryRepository>(relaxed = true)
    )

    private fun createTempPngUri(name: String = "page.png"): Uri {
        val file = File(tempFolder.root, name)
        val bitmap = Bitmap.createBitmap(120, 160, Bitmap.Config.ARGB_8888)
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        return Uri.fromFile(file)
    }

    @Test
    fun scannerScreen_showsCameraPermissionPromptWhenDenied() {
        val viewModel = createViewModel()

        composeRule.setContent {
            PDFScannerTheme {
                ScannerScreen(
                    viewModel = viewModel,
                    onOpenEditor = {},
                    onExitScanner = {},
                    onOpenDocumentList = {}
                )
            }
        }

        composeRule.onNodeWithText("Camera permission is required to scan documents.")
            .assertIsDisplayed()
        composeRule.onNodeWithText("Grant permission")
            .assertIsDisplayed()
    }

    @Test
    fun editorScreen_whenPagesEmpty_invokesOnBack() {
        val viewModel = createViewModel()
        var backCalled = false

        composeRule.setContent {
            PDFScannerTheme {
                EditorScreen(
                    viewModel = viewModel,
                    initialPage = 0,
                    onBack = { backCalled = true },
                    onOpenDocumentList = {}
                )
            }
        }

        composeRule.waitUntil(timeoutMillis = 3_000) { backCalled }
        assertTrue(backCalled)
    }

    @Test
    fun editorScreen_displaysToolsTransitionsModesAndDeleteDialog() {
        val viewModel = createViewModel()
        viewModel.addPage(createTempPngUri())

        composeRule.setContent {
            PDFScannerTheme {
                EditorScreen(
                    viewModel = viewModel,
                    initialPage = 0,
                    onBack = {},
                    onOpenDocumentList = {}
                )
            }
        }

        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule.onAllNodesWithText("Crop & Rotate").fetchSemanticsNodes().isNotEmpty()
        }

        composeRule.onNodeWithText("Crop & Rotate").assertIsDisplayed()
        composeRule.onNodeWithText("Filter").assertIsDisplayed()
        composeRule.onNodeWithText("Delete").assertIsDisplayed()

        // Switch to Crop mode and verify Crop controls + Done button
        composeRule.onNodeWithText("Crop & Rotate").performClick()
        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule.onAllNodesWithText("No crop").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("No crop").assertIsDisplayed()
        composeRule.onNodeWithText("Rotate").assertIsDisplayed()
        composeRule.onNodeWithText("Done").performClick()

        // Back in default mode -> switch to Filter mode
        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule.onAllNodesWithText("Filter").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("Filter").performClick()
        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule.onAllNodesWithText("B&W").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("B&W").assertIsDisplayed()
        composeRule.onNodeWithText("Sepia").assertIsDisplayed()
        composeRule.onNodeWithText("Done").performClick()

        // Delete confirmation flow
        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule.onAllNodesWithText("Delete").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("Delete").performClick()
        composeRule.onNodeWithText("Delete this page?").assertIsDisplayed()
        composeRule.onNodeWithText("Cancel").performClick()
        assertEquals(1, viewModel.pages.size)
    }
}
