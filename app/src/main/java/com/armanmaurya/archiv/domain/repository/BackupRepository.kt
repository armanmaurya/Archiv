package com.armanmaurya.archiv.domain.repository

import android.net.Uri
import com.armanmaurya.archiv.domain.model.BackupImportResult
import com.armanmaurya.archiv.domain.model.ImportConflictStrategy

interface BackupRepository {
    suspend fun exportBackup(destUri: Uri): Int
    suspend fun importBackup(uri: Uri, strategy: ImportConflictStrategy): BackupImportResult
}
