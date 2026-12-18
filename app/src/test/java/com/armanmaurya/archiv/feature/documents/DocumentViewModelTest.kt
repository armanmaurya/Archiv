package com.armanmaurya.archiv.feature.documents

import android.net.Uri
import app.cash.turbine.test
import com.armanmaurya.archiv.MainDispatcherRule
import com.armanmaurya.archiv.core.coroutines.DispatcherProvider
import com.armanmaurya.archiv.domain.model.Document
import com.armanmaurya.archiv.domain.model.DocumentImportResult
import com.armanmaurya.archiv.domain.model.DocumentSort
import com.armanmaurya.archiv.domain.repository.DocumentLibraryRepository
import com.armanmaurya.archiv.domain.repository.HistoryRepository
import com.armanmaurya.archiv.domain.repository.SettingsRepository
import com.armanmaurya.archiv.domain.repository.TagRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class DocumentViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val testDispatchers = object : DispatcherProvider {
        override val main: CoroutineDispatcher = Dispatchers.Unconfined
        override val io: CoroutineDispatcher = Dispatchers.Unconfined
        override val default: CoroutineDispatcher = Dispatchers.Unconfined
    }

    private fun createViewModel(
        docRepo: DocumentLibraryRepository = mockk(relaxed = true),
        tagRepo: TagRepository = mockk(relaxed = true) {
            every { observeTagNames() } returns flowOf(emptyList())
        },
        historyRepo: HistoryRepository = mockk(relaxed = true),
        settingsRepo: SettingsRepository = mockk(relaxed = true) {
            every { documentListGridView } returns flowOf(true)
            every { documentSort } returns flowOf("RECENT")
            every { storageFolderUri } returns flowOf("content://saf/docs")
        }
    ) = DocumentViewModel(docRepo, tagRepo, historyRepo, settingsRepo, testDispatchers)

    @Test
    fun `documents flow reacts to search query, sort option, and tag filter changes`() = runTest {
        val sampleDoc = Document("a.pdf", "a.pdf", "/a.pdf", 10L, 100L, listOf("work"))
        val sortFlow = MutableStateFlow("RECENT")
        val docRepo = mockk<DocumentLibraryRepository>(relaxed = true) {
            every { observeDocuments(any(), any(), any()) } returns flowOf(listOf(sampleDoc))
        }
        val tagRepo = mockk<TagRepository>(relaxed = true) {
            every { observeTagNames() } returns flowOf(listOf("work"))
        }
        val settingsRepo = mockk<SettingsRepository>(relaxed = true) {
            every { documentListGridView } returns flowOf(true)
            every { documentSort } returns sortFlow
        }

        val viewModel = createViewModel(docRepo = docRepo, tagRepo = tagRepo, settingsRepo = settingsRepo)

        viewModel.documents.test {
            assertEquals(listOf(sampleDoc), expectMostRecentItem())
        }

        viewModel.setSearchQuery("invoice")
        viewModel.toggleTagFilter("work")
        sortFlow.value = "NAME_ASC"

        assertEquals(listOf("work"), viewModel.selectedTagsState.value)
        viewModel.clearTagFilters()
        assertEquals(emptyList<String>(), viewModel.selectedTagsState.value)
    }

    @Test
    fun `importDocuments reports imported and failed counts`() = runTest {
        val uri1 = mockk<Uri>()
        val uri2 = mockk<Uri>()
        val docRepo = mockk<DocumentLibraryRepository>(relaxed = true) {
            coEvery { importDocuments(listOf(uri1, uri2)) } returns
                DocumentImportResult(imported = 1, failed = 1)
        }
        val viewModel = createViewModel(docRepo = docRepo)

        viewModel.importDocuments(listOf(uri1, uri2))

        assertEquals("Imported 1 files, failed 1.", viewModel.infoMessage)
        viewModel.consumeInfoMessage()
        assertNull(viewModel.infoMessage)
    }

    @Test
    fun `deleteDocument sets error message on failure`() = runTest {
        val docRepo = mockk<DocumentLibraryRepository>(relaxed = true) {
            coEvery { deleteDocument("doc.pdf") } throws IOException("Disk error")
        }
        val viewModel = createViewModel(docRepo = docRepo)

        viewModel.deleteDocument("doc.pdf")

        assertEquals("Disk error", viewModel.errorMessage)
        viewModel.consumeErrorMessage()
        assertNull(viewModel.errorMessage)
    }

    @Test
    fun `renameDocument and updateDocumentTags delegate to repositories`() = runTest {
        val docRepo = mockk<DocumentLibraryRepository>(relaxed = true)
        val tagRepo = mockk<TagRepository>(relaxed = true) {
            every { observeTagNames() } returns flowOf(emptyList())
        }
        val viewModel = createViewModel(docRepo = docRepo, tagRepo = tagRepo)

        viewModel.renameDocument("old.pdf", "new")
        viewModel.updateDocumentTags("new.pdf", listOf("receipt"))

        coVerify { docRepo.renameDocument("old.pdf", "new") }
        coVerify { tagRepo.updateDocumentTags("new.pdf", listOf("receipt")) }
        assertEquals("Tags updated.", viewModel.infoMessage)
    }

    @Test
    fun `setSortOption saves sort enum name`() = runTest {
        val settingsRepo = mockk<SettingsRepository>(relaxed = true) {
            every { documentListGridView } returns flowOf(true)
            every { documentSort } returns flowOf("RECENT")
        }
        val viewModel = createViewModel(settingsRepo = settingsRepo)

        viewModel.setSortOption(DocumentSort.SIZE_DESC)

        coVerify { settingsRepo.setDocumentSort("SIZE_DESC") }
    }
}
