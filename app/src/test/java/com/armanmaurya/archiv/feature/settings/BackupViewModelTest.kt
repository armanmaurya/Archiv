package com.armanmaurya.archiv.feature.settings

import android.net.Uri
import com.armanmaurya.archiv.MainDispatcherRule
import com.armanmaurya.archiv.domain.model.BackupImportResult
import com.armanmaurya.archiv.domain.model.ImportConflictStrategy
import com.armanmaurya.archiv.domain.repository.BackupRepository
import com.armanmaurya.archiv.domain.repository.SettingsRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class BackupViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun `exportBackup emits Success event with exported count`() = runTest {
        val uri = mockk<Uri>()
        val backupRepo = mockk<BackupRepository> {
            coEvery { exportBackup(uri) } returns 5
        }
        val settingsRepo = mockk<SettingsRepository>(relaxed = true)
        val viewModel = BackupViewModel(backupRepo, settingsRepo)

        viewModel.exportBackup(uri)

        assertEquals(BackupExportEvent.Success(5), viewModel.exportEvent)
        assertFalse(viewModel.isExporting)

        viewModel.consumeExportEvent()
        assertNull(viewModel.exportEvent)
    }

    @Test
    fun `exportBackup emits Error event on IOException`() = runTest {
        val uri = mockk<Uri>()
        val backupRepo = mockk<BackupRepository> {
            coEvery { exportBackup(uri) } throws IOException("No documents to export.")
        }
        val settingsRepo = mockk<SettingsRepository>(relaxed = true)
        val viewModel = BackupViewModel(backupRepo, settingsRepo)

        viewModel.exportBackup(uri)

        assertEquals(BackupExportEvent.Error("No documents to export."), viewModel.exportEvent)
        assertFalse(viewModel.isExporting)
    }

    @Test
    fun `importBackup uses configured conflict strategy and emits Success`() = runTest {
        val uri = mockk<Uri>()
        val backupRepo = mockk<BackupRepository> {
            coEvery { importBackup(uri, ImportConflictStrategy.OVERWRITE) } returns
                BackupImportResult(imported = 3, skipped = 1, failed = 0)
        }
        val settingsRepo = mockk<SettingsRepository> {
            every { importConflictStrategy } returns flowOf("OVERWRITE")
        }
        val viewModel = BackupViewModel(backupRepo, settingsRepo)

        viewModel.importBackup(uri)

        coVerify { backupRepo.importBackup(uri, ImportConflictStrategy.OVERWRITE) }
        assertEquals(BackupImportEvent.Success(imported = 3, skipped = 1, failed = 0), viewModel.importEvent)
        assertFalse(viewModel.isImporting)
    }
}
