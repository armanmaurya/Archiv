package com.armanmaurya.archiv.feature.settings

import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.armanmaurya.archiv.domain.model.ImportConflictStrategy
import com.armanmaurya.archiv.domain.repository.BackupRepository
import com.armanmaurya.archiv.domain.repository.SettingsRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.io.IOException

sealed class BackupExportEvent {
    data class Success(val documentCount: Int) : BackupExportEvent()
    data class Error(val message: String) : BackupExportEvent()
}

sealed class BackupImportEvent {
    data class Success(val imported: Int, val skipped: Int, val failed: Int) : BackupImportEvent()
    data class Error(val message: String) : BackupImportEvent()
}

class BackupViewModel(
    private val backupRepository: BackupRepository,
    private val settingsRepository: SettingsRepository
) : ViewModel() {

    var isExporting by mutableStateOf(false)
        private set

    var isImporting by mutableStateOf(false)
        private set

    var exportEvent by mutableStateOf<BackupExportEvent?>(null)
        private set

    var importEvent by mutableStateOf<BackupImportEvent?>(null)
        private set

    private var activeJob: Job? = null

    fun cancelOperation() {
        activeJob?.cancel()
        isExporting = false
        isImporting = false
    }

    fun exportBackup(destUri: Uri) {
        activeJob = viewModelScope.launch {
            isExporting = true
            try {
                val count = backupRepository.exportBackup(destUri)
                exportEvent = BackupExportEvent.Success(count)
            } catch (e: IOException) {
                exportEvent = BackupExportEvent.Error(e.message ?: "Export failed.")
            } catch (e: Exception) {
                exportEvent = BackupExportEvent.Error(e.message ?: "Export failed.")
            } finally {
                isExporting = false
            }
        }
    }

    fun importBackup(uri: Uri) {
        activeJob = viewModelScope.launch {
            isImporting = true
            try {
                val strategyString = settingsRepository.importConflictStrategy.first()
                val strategy = runCatching {
                    ImportConflictStrategy.valueOf(strategyString)
                }.getOrDefault(ImportConflictStrategy.RENAME)

                val result = backupRepository.importBackup(uri, strategy)
                importEvent = BackupImportEvent.Success(
                    imported = result.imported,
                    skipped = result.skipped,
                    failed = result.failed
                )
            } catch (e: IOException) {
                importEvent = BackupImportEvent.Error(e.message ?: "Import failed.")
            } catch (e: Exception) {
                importEvent = BackupImportEvent.Error(e.message ?: "Import failed.")
            } finally {
                isImporting = false
            }
        }
    }

    fun consumeExportEvent() { exportEvent = null }
    fun consumeImportEvent() { importEvent = null }
}
