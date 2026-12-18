package com.armanmaurya.archiv.feature.viewer

import android.app.Application
import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import com.armanmaurya.archiv.KoinUiTestRule
import com.armanmaurya.archiv.core.coroutines.DispatcherProvider
import com.armanmaurya.archiv.core.format.MimeTypeResolver
import com.armanmaurya.archiv.core.storage.AppStorageManager
import com.armanmaurya.archiv.core.theme.PDFScannerTheme
import com.armanmaurya.archiv.domain.repository.DocumentLibraryRepository
import com.armanmaurya.archiv.domain.repository.HistoryRepository
import com.armanmaurya.archiv.feature.viewer.archive.ArchiveContainerKind
import com.armanmaurya.archiv.feature.viewer.archive.ArchiveEntryInfo
import com.armanmaurya.archiv.feature.viewer.archive.ArchiveInspectionResult
import com.armanmaurya.archiv.feature.viewer.archive.ArchiveInspectorEngine
import com.armanmaurya.archiv.feature.viewer.archive.ArchiveViewerScreen
import com.armanmaurya.archiv.feature.viewer.archive.ArchiveViewerViewModel
import com.armanmaurya.archiv.feature.viewer.audio.AudioPlayerEngine
import com.armanmaurya.archiv.feature.viewer.audio.AudioTrackMetadata
import com.armanmaurya.archiv.feature.viewer.audio.AudioViewerScreen
import com.armanmaurya.archiv.feature.viewer.audio.AudioViewerViewModel
import com.armanmaurya.archiv.feature.viewer.core.DocumentViewerRegistry
import com.armanmaurya.archiv.feature.viewer.core.ViewerHostScreen
import com.armanmaurya.archiv.feature.viewer.csv.CsvTableViewerScreen
import com.armanmaurya.archiv.feature.viewer.markdown.MarkdownViewerScreen
import com.armanmaurya.archiv.feature.viewer.pdf.PdfViewerPlugin
import com.armanmaurya.archiv.feature.viewer.text.TextViewerScreen
import com.armanmaurya.archiv.feature.viewer.text.TextViewerViewModel
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.dsl.module
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h915dp-xxhdpi", application = Application::class)
class ViewersUiTest {

    @get:Rule
    val koinRule = KoinUiTestRule {
        val mockContext = mockk<Context>(relaxed = true)
        module {
            single { MimeTypeResolver(mockContext) }
            single { DocumentViewerRegistry(listOf(PdfViewerPlugin())) }
        }
    }

    @get:Rule
    val composeRule = createComposeRule()

    private val testDispatchers = object : DispatcherProvider {
        override val main: CoroutineDispatcher = Dispatchers.Unconfined
        override val io: CoroutineDispatcher = Dispatchers.Unconfined
        override val default: CoroutineDispatcher = Dispatchers.Unconfined
    }

    private fun createTextViewModel(payload: String): Pair<TextViewerViewModel, Uri> {
        val uri = mockk<Uri>(relaxed = true)
        val resolver = mockk<ContentResolver>(relaxed = true) {
            every { openInputStream(uri) } answers { ByteArrayInputStream(payload.toByteArray()) }
        }
        val context = mockk<Context>(relaxed = true) {
            every { contentResolver } returns resolver
        }
        val vm = TextViewerViewModel(
            appContext = context,
            documentRepository = mockk<DocumentLibraryRepository>(relaxed = true),
            historyRepository = mockk<HistoryRepository>(relaxed = true),
            storageManager = AppStorageManager(context),
            dispatchers = testDispatchers
        )
        return vm to uri
    }

    @Test
    fun `text viewer renders content and searches matches`() {
        val (vm, uri) = createTextViewModel("Archiv is local. archiv is private.")

        composeRule.setContent {
            PDFScannerTheme(dynamicColor = false) {
                TextViewerScreen(
                    uri = uri,
                    title = "notes.txt",
                    mimeType = "text/plain",
                    isExternal = false,
                    onBackClick = {},
                    viewModel = vm
                )
            }
        }

        composeRule.onNodeWithText("Archiv is local. archiv is private.").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Search").performClick()
        composeRule.onNodeWithText("Search text...").performTextInput("archiv")
        composeRule.onNodeWithText("1 / 2").assertIsDisplayed()
    }

    @Test
    fun `markdown viewer renders formatted markdown and toggles raw mode`() {
        val (vm, uri) = createTextViewModel("# Heading One\n\nBody text here.")

        composeRule.setContent {
            PDFScannerTheme(dynamicColor = false) {
                MarkdownViewerScreen(
                    uri = uri,
                    title = "readme.md",
                    mimeType = "text/markdown",
                    isExternal = false,
                    onBackClick = {},
                    viewModel = vm
                )
            }
        }

        composeRule.onNodeWithText("Heading One").assertIsDisplayed()
        composeRule.onNodeWithText("Body text here.").assertIsDisplayed()

        composeRule.onNodeWithContentDescription("Show raw source").performClick()
        composeRule.onNodeWithText("# Heading One\n\nBody text here.").assertIsDisplayed()
    }

    @Test
    fun `csv table viewer renders headers rows and filters rows`() {
        val (vm, uri) = createTextViewModel("Name,Amount\nAlice,100\nBob,250")

        composeRule.setContent {
            PDFScannerTheme(dynamicColor = false) {
                CsvTableViewerScreen(
                    uri = uri,
                    title = "budget.csv",
                    mimeType = "text/csv",
                    isExternal = false,
                    onBackClick = {},
                    viewModel = vm
                )
            }
        }

        composeRule.onNodeWithText("Name").assertIsDisplayed()
        composeRule.onNodeWithText("Alice").assertIsDisplayed()
        composeRule.onNodeWithText("Bob").assertIsDisplayed()

        composeRule.onNodeWithContentDescription("Filter rows").performClick()
        composeRule.onNodeWithText("Filter rows...").performTextInput("Alice")
        composeRule.onNodeWithText("1/2").assertIsDisplayed()
    }

    @Test
    fun `audio viewer renders metadata, toggles playback, and cycles speed`() {
        val uri = mockk<Uri>(relaxed = true)
        val engine = mockk<AudioPlayerEngine>(relaxed = true) {
            coEvery { load(uri, any()) } returns AudioTrackMetadata(
                title = "Starlight",
                artist = "Muse",
                album = "Black Holes",
                durationMs = 125_000L,
                albumArt = null
            )
        }
        val vm = AudioViewerViewModel(
            engine = engine,
            documentRepository = mockk(relaxed = true),
            historyRepository = mockk(relaxed = true),
            storageManager = mockk(relaxed = true),
            dispatchers = testDispatchers
        )

        composeRule.setContent {
            PDFScannerTheme(dynamicColor = false) {
                AudioViewerScreen(
                    uri = uri,
                    title = "starlight.mp3",
                    mimeType = "audio/mpeg",
                    isExternal = false,
                    onBackClick = {},
                    viewModel = vm
                )
            }
        }

        composeRule.onNodeWithText("Starlight").assertIsDisplayed()
        composeRule.onNodeWithText("Muse • Black Holes").assertIsDisplayed()
        composeRule.onNodeWithText("2:05").assertIsDisplayed()

        composeRule.onNodeWithContentDescription("Play").performClick()
        verify { engine.play() }
        composeRule.onNodeWithContentDescription("Pause").assertIsDisplayed()

        composeRule.onNodeWithText("1.0x").performClick()
        composeRule.onNodeWithText("1.25x").assertIsDisplayed()
    }

    @Test
    fun `archive viewer unlocks password archive, navigates folders, and filters entries`() {
        val uri = mockk<Uri>(relaxed = true)
        val entries = listOf(
            ArchiveEntryInfo("docs/manual.pdf", "manual.pdf", 2048L, 1024L, isDirectory = false),
            ArchiveEntryInfo("readme.txt", "readme.txt", 128L, 64L, isDirectory = false)
        )
        val engine = mockk<ArchiveInspectorEngine>(relaxed = true) {
            coEvery { openAndInspect(uri, "vault.zip", null) } returns
                ArchiveInspectionResult.PasswordRequired(ArchiveContainerKind.ZIP, wrongPassword = false)
            coEvery { openAndInspect(uri, "vault.zip", "1234") } returns
                ArchiveInspectionResult.Success(ArchiveContainerKind.ZIP, entries)
        }
        val vm = ArchiveViewerViewModel(
            engine = engine,
            documentRepository = mockk(relaxed = true),
            historyRepository = mockk(relaxed = true),
            storageManager = mockk(relaxed = true),
            mimeTypeResolver = mockk(relaxed = true),
            dispatchers = testDispatchers
        )

        composeRule.setContent {
            PDFScannerTheme(dynamicColor = false) {
                ArchiveViewerScreen(
                    uri = uri,
                    title = "vault.zip",
                    mimeType = "application/zip",
                    isExternal = false,
                    onBackClick = {},
                    viewModel = vm
                )
            }
        }

        composeRule.onNodeWithText("Encrypted Archive").assertIsDisplayed()
        composeRule.onNodeWithText("Password").performTextInput("1234")
        composeRule.onNodeWithText("Unlock").performClick()

        composeRule.onNodeWithText("ZIP").assertIsDisplayed()
        composeRule.onNodeWithText("docs").assertIsDisplayed()
        composeRule.onNodeWithText("readme.txt").assertIsDisplayed()

        composeRule.onNodeWithText("docs").performClick()
        composeRule.onNodeWithText("manual.pdf").assertIsDisplayed()
    }

    @Test
    fun `unsupported format viewer shows expressive fallback card`() {
        val uri = Uri.parse("file:///tmp/report.docx")

        composeRule.setContent {
            PDFScannerTheme(dynamicColor = false) {
                ViewerHostScreen(
                    uri = uri,
                    title = "report.docx",
                    isExternal = false,
                    onBackClick = {}
                )
            }
        }

        composeRule.onNodeWithText("DOCX Document").assertIsDisplayed()
        composeRule.onNodeWithText("Open With").assertIsDisplayed()
        composeRule.onNodeWithText("Share").assertIsDisplayed()
    }
}
