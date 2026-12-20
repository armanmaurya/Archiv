package com.armanmaurya.archiv.feature.recents

import app.cash.turbine.test
import com.armanmaurya.archiv.MainDispatcherRule
import com.armanmaurya.archiv.domain.model.RecentEntry
import com.armanmaurya.archiv.domain.repository.HistoryRepository
import com.armanmaurya.archiv.domain.repository.SettingsRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class RecentsViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun `recentEntries streams history and supports removal`() = runTest {
        val internal = RecentEntry(
            uri = "doc1.pdf",
            displayName = "doc1.pdf",
            fileSizeBytes = 1024L,
            accessedAtMillis = 1000L,
            isExternal = false,
            filePath = "/tmp/archiv_docs/doc1.pdf"
        )
        val external = RecentEntry(
            uri = "content://downloads/doc2.pdf",
            displayName = "doc2.pdf",
            fileSizeBytes = 2048L,
            accessedAtMillis = 2000L,
            isExternal = true,
            filePath = "content://downloads/doc2.pdf"
        )
        val repo = mockk<HistoryRepository>(relaxed = true) {
            every { observeRecentHistory() } returns flowOf(listOf(external, internal))
        }

        val gridViewFlow = MutableStateFlow(true)
        val settingsRepo = mockk<SettingsRepository>(relaxed = true) {
            every { recentsGridView } returns gridViewFlow
            coEvery { setRecentsGridView(any()) } answers { gridViewFlow.value = firstArg() }
        }

        val viewModel = RecentsViewModel(repo, settingsRepo)

        viewModel.recentEntries.test {
            val mapped = expectMostRecentItem()
            assertEquals(2, mapped.size)
            assertTrue(mapped[0].isExternal)
            assertFalse(mapped[1].isExternal)
        }

        assertTrue(viewModel.isCompactView.value)
        viewModel.toggleViewMode()
        assertFalse(viewModel.isCompactView.value)

        viewModel.removeFromHistory("doc1.pdf")
        viewModel.clearHistory()

        coVerify { settingsRepo.setRecentsGridView(false) }
        coVerify { repo.removeFromHistory("doc1.pdf") }
        coVerify { repo.clearHistory() }
    }
}
