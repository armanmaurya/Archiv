package com.armanmaurya.archiv.feature.viewer.archive

import android.net.Uri
import com.armanmaurya.archiv.MainDispatcherRule
import com.armanmaurya.archiv.core.coroutines.DispatcherProvider
import com.armanmaurya.archiv.core.format.MimeTypeResolver
import com.armanmaurya.archiv.core.storage.AppStorageManager
import com.armanmaurya.archiv.domain.repository.DocumentLibraryRepository
import com.armanmaurya.archiv.domain.repository.HistoryRepository
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class ArchiveViewerViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val testDispatchers = object : DispatcherProvider {
        override val main: CoroutineDispatcher = Dispatchers.Unconfined
        override val io: CoroutineDispatcher = Dispatchers.Unconfined
        override val default: CoroutineDispatcher = Dispatchers.Unconfined
    }

    @Test
    fun `load unlocks password protected archive and navigates folders`() = runTest {
        val uri = mockk<Uri>()
        val entries = listOf(
            ArchiveEntryInfo("docs/a.pdf", "a.pdf", 100L, 50L, isDirectory = false),
            ArchiveEntryInfo("readme.txt", "readme.txt", 20L, 10L, isDirectory = false)
        )
        val engine = mockk<ArchiveInspectorEngine>(relaxed = true) {
            coEvery { openAndInspect(uri, "secret.zip", null) } returns
                ArchiveInspectionResult.PasswordRequired(ArchiveContainerKind.ZIP, wrongPassword = false)
            coEvery { openAndInspect(uri, "secret.zip", "open") } returns
                ArchiveInspectionResult.Success(ArchiveContainerKind.ZIP, entries)
        }
        val viewModel = ArchiveViewerViewModel(
            engine = engine,
            documentRepository = mockk<DocumentLibraryRepository>(relaxed = true),
            historyRepository = mockk<HistoryRepository>(relaxed = true),
            storageManager = mockk<AppStorageManager>(relaxed = true),
            mimeTypeResolver = mockk<MimeTypeResolver>(relaxed = true),
            dispatchers = testDispatchers
        )

        viewModel.load(uri, "secret.zip", isExternal = false)
        assertTrue(viewModel.isPasswordPromptVisible)

        viewModel.submitPassword("open")
        assertFalse(viewModel.isPasswordPromptVisible)
        assertEquals(2, viewModel.totalFilesCount)
        assertEquals(listOf("docs", "readme.txt"), viewModel.visibleNodes.map { it.name })

        viewModel.navigateInto("docs")
        assertEquals("docs", viewModel.currentPath)
        assertEquals(listOf("a.pdf"), viewModel.visibleNodes.map { it.name })

        assertTrue(viewModel.navigateUp())
        assertEquals("", viewModel.currentPath)
        assertFalse(viewModel.navigateUp())
    }
}
