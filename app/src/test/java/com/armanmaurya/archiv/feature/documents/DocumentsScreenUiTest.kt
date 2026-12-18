package com.armanmaurya.archiv.feature.documents

import android.app.Application
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import org.junit.Assert.assertTrue
import org.junit.rules.TemporaryFolder
import java.io.File
import com.armanmaurya.archiv.KoinUiTestRule
import com.armanmaurya.archiv.core.coroutines.DispatcherProvider
import com.armanmaurya.archiv.core.format.DocumentFormat
import com.armanmaurya.archiv.core.theme.PDFScannerTheme
import com.armanmaurya.archiv.domain.model.Document
import com.armanmaurya.archiv.domain.repository.DocumentLibraryRepository
import com.armanmaurya.archiv.domain.repository.HistoryRepository
import com.armanmaurya.archiv.domain.repository.SettingsRepository
import com.armanmaurya.archiv.domain.repository.TagRepository
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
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
class DocumentsScreenUiTest {

    @get:Rule
    val koinRule = KoinUiTestRule()

    @get:Rule
    val composeRule = createComposeRule()

    @get:Rule
    val tempFolder = TemporaryFolder()

    private val testDispatchers = object : DispatcherProvider {
        override val main: CoroutineDispatcher = Dispatchers.Unconfined
        override val io: CoroutineDispatcher = Dispatchers.Unconfined
        override val default: CoroutineDispatcher = Dispatchers.Unconfined
    }

    private fun createViewModel(
        docs: List<Document>,
        docRepo: DocumentLibraryRepository = mockk(relaxed = true) {
            every { observeDocuments(any(), any(), any()) } returns flowOf(docs)
        },
        tagRepo: TagRepository = mockk(relaxed = true) {
            every { observeTagNames() } returns flowOf(listOf("finance", "notes"))
        },
        historyRepo: HistoryRepository = mockk(relaxed = true),
        settingsRepo: SettingsRepository = mockk(relaxed = true) {
            every { documentListGridView } returns MutableStateFlow(true)
            every { documentSort } returns MutableStateFlow("RECENT")
            every { storageFolderUri } returns MutableStateFlow("content://saf/docs")
        }
    ) = DocumentViewModel(docRepo, tagRepo, historyRepo, settingsRepo, testDispatchers)

    @Test
    fun `empty state displays scan prompt`() {
        val viewModel = createViewModel(emptyList())

        composeRule.setContent {
            PDFScannerTheme(dynamicColor = false) {
                DocumentsScreen(
                    viewModel = viewModel,
                    onOpenScanner = {},
                    onOpenSettings = {},
                    onOpenDocument = {},
                    onOpenExternalDocument = {}
                )
            }
        }

        composeRule.onNodeWithText("No scans yet. Scan now?").assertIsDisplayed()
    }

    @Test
    fun `populated multi-format list supports open, rename, and delete dialogs`() {
        val docs = listOf(
            Document(
                id = "invoice.pdf",
                fileName = "invoice.pdf",
                filePath = "/tmp/invoice.pdf",
                fileSizeBytes = 2048L,
                modifiedAtMillis = 1000L,
                tags = listOf("finance"),
                format = DocumentFormat.PDF,
                mimeType = "application/pdf"
            ),
            Document(
                id = "notes.md",
                fileName = "notes.md",
                filePath = "/tmp/notes.md",
                fileSizeBytes = 512L,
                modifiedAtMillis = 2000L,
                tags = listOf("work"),
                format = DocumentFormat.TEXT,
                mimeType = "text/markdown"
            ),
            Document(
                id = "bundle.zip",
                fileName = "bundle.zip",
                filePath = "/tmp/bundle.zip",
                fileSizeBytes = 4096L,
                modifiedAtMillis = 3000L,
                tags = emptyList(),
                format = DocumentFormat.ARCHIVE,
                mimeType = "application/zip"
            )
        )
        val docRepo = mockk<DocumentLibraryRepository>(relaxed = true) {
            every { observeDocuments(any(), any(), any()) } returns flowOf(docs)
        }
        val viewModel = createViewModel(docs, docRepo = docRepo)
        var openedId: String? = null

        composeRule.setContent {
            PDFScannerTheme(dynamicColor = false) {
                DocumentsScreen(
                    viewModel = viewModel,
                    onOpenScanner = {},
                    onOpenSettings = {},
                    onOpenDocument = { openedId = it },
                    onOpenExternalDocument = {}
                )
            }
        }

        composeRule.onNodeWithText("invoice").assertIsDisplayed()
        composeRule.onNodeWithText("notes").assertIsDisplayed()
        composeRule.onNodeWithText("bundle").assertIsDisplayed()
        composeRule.onNodeWithText("MD").assertIsDisplayed()
        composeRule.onNodeWithText("ZIP").assertIsDisplayed()

        // Tap document card to open
        composeRule.onNodeWithText("notes").performClick()
        assertEquals("notes.md", openedId)

        // Open overflow menu for first item and test Rename
        composeRule.onAllNodes(hasContentDescription("More actions"))[0].performClick()
        composeRule.onNodeWithText("Rename").performClick()
        composeRule.onNodeWithText("Rename document").assertIsDisplayed()
        composeRule.onNodeWithText("Name").performTextReplacement("tax_2026")
        composeRule.onNodeWithText("Save").performClick()
        coVerify { docRepo.renameDocument("invoice.pdf", "tax_2026") }

        // Open overflow menu and test Delete confirmation
        composeRule.onAllNodes(hasContentDescription("More actions"))[0].performClick()
        composeRule.onNodeWithText("Delete").performClick()
        composeRule.onNodeWithText("Delete document").assertIsDisplayed()
        composeRule.onNodeWithText("Delete").performClick()
        coVerify { docRepo.deleteDocument("invoice.pdf") }
    }

    @Test
    fun `format-specific grid cards show live previews and distinct heights`() {
        val mdFile = File(tempFolder.root, "journal.md").apply {
            writeText("# Weekly Plan\nFinish redesign today.")
        }
        val csvFile = File(tempFolder.root, "expenses.csv").apply {
            writeText("Item,Cost\nCoffee,4.50\nBook,18.00")
        }
        val docs = listOf(
            Document(
                id = "scan.pdf",
                fileName = "scan.pdf",
                filePath = "/tmp/scan.pdf",
                fileSizeBytes = 2048L,
                modifiedAtMillis = 1000L,
                format = DocumentFormat.PDF,
                mimeType = "application/pdf"
            ),
            Document(
                id = "song.mp3",
                fileName = "song.mp3",
                filePath = "/tmp/song.mp3",
                fileSizeBytes = 4096L,
                modifiedAtMillis = 2000L,
                format = DocumentFormat.AUDIO,
                mimeType = "audio/mpeg"
            ),
            Document(
                id = "journal.md",
                fileName = "journal.md",
                filePath = mdFile.absolutePath,
                fileSizeBytes = mdFile.length(),
                modifiedAtMillis = 3000L,
                format = DocumentFormat.TEXT,
                mimeType = "text/markdown"
            ),
            Document(
                id = "expenses.csv",
                fileName = "expenses.csv",
                filePath = csvFile.absolutePath,
                fileSizeBytes = csvFile.length(),
                modifiedAtMillis = 4000L,
                format = DocumentFormat.TEXT,
                mimeType = "text/csv"
            ),
            Document(
                id = "archive.zip",
                fileName = "archive.zip",
                filePath = "/tmp/archive.zip",
                fileSizeBytes = 8192L,
                modifiedAtMillis = 5000L,
                format = DocumentFormat.ARCHIVE,
                mimeType = "application/zip"
            )
        )
        val viewModel = createViewModel(docs)

        composeRule.setContent {
            PDFScannerTheme(dynamicColor = false) {
                DocumentsScreen(
                    viewModel = viewModel,
                    onOpenScanner = {},
                    onOpenSettings = {},
                    onOpenDocument = {},
                    onOpenExternalDocument = {}
                )
            }
        }

        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule.onAllNodesWithText("Coffee").fetchSemanticsNodes().isNotEmpty()
        }

        composeRule.onNodeWithText("PDF").assertIsDisplayed()
        composeRule.onNodeWithText("MP3").assertIsDisplayed()
        composeRule.onNodeWithText("MD").assertIsDisplayed()
        composeRule.onNodeWithText("CSV").assertIsDisplayed()
        composeRule.onNodeWithText("ZIP").assertIsDisplayed()
        composeRule.onNodeWithText("Finish redesign today.", substring = true).assertIsDisplayed()
        composeRule.onNodeWithText("Coffee").assertIsDisplayed()
        composeRule.onNodeWithText("18.00").assertIsDisplayed()

        // Verify distinct visual proportion: PDF portrait card is taller than compact Audio card
        val pdfBounds = composeRule.onNodeWithText("scan").getUnclippedBoundsInRoot()
        val audioBounds = composeRule.onNodeWithText("song").getUnclippedBoundsInRoot()
        assertTrue(
            "Expected PDF card bottom (${pdfBounds.bottom}) to sit lower than compact Audio card (${audioBounds.bottom})",
            pdfBounds.bottom > audioBounds.bottom
        )
    }

    @Test
    fun `missing storage folder shows blocking choose folder dialog`() {
        val settingsRepo = mockk<SettingsRepository>(relaxed = true) {
            every { documentListGridView } returns MutableStateFlow(true)
            every { documentSort } returns MutableStateFlow("RECENT")
            every { storageFolderUri } returns MutableStateFlow(null)
        }
        val viewModel = createViewModel(emptyList(), settingsRepo = settingsRepo)

        composeRule.setContent {
            PDFScannerTheme(dynamicColor = false) {
                DocumentsScreen(
                    viewModel = viewModel,
                    onOpenScanner = {},
                    onOpenSettings = {},
                    onOpenDocument = {},
                    onOpenExternalDocument = {}
                )
            }
        }

        composeRule.onNodeWithText("Choose a storage folder").assertIsDisplayed()
        composeRule.onNodeWithText("Choose folder").assertIsDisplayed()
    }
}
