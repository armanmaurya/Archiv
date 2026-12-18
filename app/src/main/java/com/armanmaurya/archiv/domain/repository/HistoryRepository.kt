package com.armanmaurya.archiv.domain.repository

import com.armanmaurya.archiv.domain.model.RecentEntry
import kotlinx.coroutines.flow.Flow

interface HistoryRepository {
    fun observeRecentHistory(): Flow<List<RecentEntry>>
    suspend fun logAccess(documentId: String, displayName: String, fileSizeBytes: Long)
    suspend fun logExternalAccess(externalUri: String, displayName: String, fileSizeBytes: Long)
    suspend fun removeFromHistory(uri: String)
    suspend fun clearHistory()
}
