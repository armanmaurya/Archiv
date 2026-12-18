package com.armanmaurya.archiv.feature.viewer.text

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import com.armanmaurya.archiv.MainDispatcherRule
import com.armanmaurya.archiv.core.coroutines.DispatcherProvider
import com.armanmaurya.archiv.core.storage.AppStorageManager
import com.armanmaurya.archiv.domain.repository.DocumentLibraryRepository
import com.armanmaurya.archiv.domain.repository.HistoryRepository
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.ByteArrayInputStream

class TextViewerViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val testDispatchers = object : DispatcherProvider {
        override val main: CoroutineDispatcher = Dispatchers.Unconfined
        override val io: CoroutineDispatcher = Dispatchers.Unconfined
        override val default: CoroutineDispatcher = Dispatchers.Unconfined
    }

    @Test
    fun `load reads text and supports case-insensitive search navigation`() = runTest {
        val uri = mockk<Uri>(relaxed = true)
        val resolver = mockk<ContentResolver>(relaxed = true) {
            every { openInputStream(uri) } returns ByteArrayInputStream("Archiv rock! archiv is fast.".toByteArray())
        }
        val context = mockk<Context>(relaxed = true) {
            every { contentResolver } returns resolver
        }
        val viewModel = TextViewerViewModel(
            appContext = context,
            documentRepository = mockk<DocumentLibraryRepository>(relaxed = true),
            historyRepository = mockk<HistoryRepository>(relaxed = true),
            storageManager = AppStorageManager(context),
            dispatchers = testDispatchers
        )

        viewModel.load(uri = uri, title = "notes.txt", isExternal = false)

        assertFalse(viewModel.isLoading)
        assertFalse(viewModel.isError)
        assertFalse(viewModel.isMonospace)
        assertEquals("Archiv rock! archiv is fast.", viewModel.content)

        viewModel.openSearch()
        viewModel.onSearchQueryChanged("archiv")
        assertEquals(2, viewModel.matches.size)
        assertEquals(0, viewModel.currentMatchIndex)

        viewModel.nextMatch()
        assertEquals(1, viewModel.currentMatchIndex)

        viewModel.nextMatch()
        assertEquals(0, viewModel.currentMatchIndex)

        viewModel.previousMatch()
        assertEquals(1, viewModel.currentMatchIndex)

        viewModel.closeSearch()
        assertTrue(viewModel.matches.isEmpty())
    }

    @Test
    fun `load enables monospace automatically for structured text files`() = runTest {
        val uri = mockk<Uri>(relaxed = true)
        val resolver = mockk<ContentResolver>(relaxed = true) {
            every { openInputStream(uri) } returns ByteArrayInputStream("{\"ok\":true}".toByteArray())
        }
        val context = mockk<Context>(relaxed = true) {
            every { contentResolver } returns resolver
        }
        val viewModel = TextViewerViewModel(
            appContext = context,
            documentRepository = mockk(relaxed = true),
            historyRepository = mockk(relaxed = true),
            storageManager = AppStorageManager(context),
            dispatchers = testDispatchers
        )

        viewModel.load(uri = uri, title = "config.json", isExternal = false)

        assertTrue(viewModel.isMonospace)
    }
}
