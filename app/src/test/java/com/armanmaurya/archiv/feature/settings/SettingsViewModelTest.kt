package com.armanmaurya.archiv.feature.settings

import app.cash.turbine.test
import com.armanmaurya.archiv.MainDispatcherRule
import com.armanmaurya.archiv.domain.repository.SettingsRepository
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SettingsViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun `uiState combines settings flows and delegates updates`() = runTest {
        val themeFlow = MutableStateFlow("System")
        val pureBlackFlow = MutableStateFlow(false)
        val dynamicFlow = MutableStateFlow(true)
        val languageFlow = MutableStateFlow("System")
        val conflictFlow = MutableStateFlow("RENAME")
        val storageFolderFlow = MutableStateFlow<String?>(null)
        val disableUpdateFlow = MutableStateFlow(false)

        val repository = mockk<SettingsRepository>(relaxed = true) {
            every { appTheme } returns themeFlow
            every { pureBlack } returns pureBlackFlow
            every { dynamicTheme } returns dynamicFlow
            every { appLanguage } returns languageFlow
            every { importConflictStrategy } returns conflictFlow
            every { storageFolderUri } returns storageFolderFlow
            every { disableUpdateCheck } returns disableUpdateFlow
        }

        val viewModel = SettingsViewModel(repository)

        viewModel.uiState.test {
            assertEquals(SettingsUiState(), awaitItem())

            themeFlow.value = "Dark"
            pureBlackFlow.value = true
            dynamicFlow.value = false
            conflictFlow.value = "OVERWRITE"

            advanceUntilIdle()
            val latest = expectMostRecentItem()
            assertEquals("Dark", latest.appTheme)
            assertEquals(true, latest.pureBlack)
            assertEquals(false, latest.dynamicTheme)
            assertEquals("OVERWRITE", latest.importConflictStrategy)
        }

        viewModel.setAppTheme("Light")
        viewModel.setPureBlack(true)
        viewModel.setDynamicTheme(false)
        viewModel.setImportConflictStrategy("SKIP")
        advanceUntilIdle()

        coVerify { repository.setAppTheme("Light") }
        coVerify { repository.setPureBlack(true) }
        coVerify { repository.setDynamicTheme(false) }
        coVerify { repository.setImportConflictStrategy("SKIP") }
    }
}
