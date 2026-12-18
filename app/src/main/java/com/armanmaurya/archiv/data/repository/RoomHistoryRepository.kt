package com.armanmaurya.archiv.data.repository

import com.armanmaurya.archiv.core.coroutines.DispatcherProvider
import com.armanmaurya.archiv.data.local.dao.DocumentHistoryDao
import com.armanmaurya.archiv.data.local.entities.DocumentHistoryEntity
import com.armanmaurya.archiv.domain.model.RecentEntry
import com.armanmaurya.archiv.domain.repository.HistoryRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

class RoomHistoryRepository(
    private val documentHistoryDao: DocumentHistoryDao,
    private val dispatchers: DispatcherProvider
) : HistoryRepository {

    override fun observeRecentHistory(): Flow<List<RecentEntry>> {
        return documentHistoryDao.observeAll().map { entities ->
            entities.map { entity ->
                RecentEntry(
                    uri = entity.uri,
                    displayName = entity.displayName,
                    fileSizeBytes = entity.fileSizeBytes,
                    accessedAtMillis = entity.accessedAtMillis,
                    isExternal = entity.externalUri != null,
                    filePath = entity.uri
                )
            }
        }
    }

    override suspend fun logAccess(documentId: String, displayName: String, fileSizeBytes: Long) =
        withContext(dispatchers.io) {
            documentHistoryDao.upsert(
                DocumentHistoryEntity(
                    uri = documentId,
                    displayName = displayName,
                    fileSizeBytes = fileSizeBytes,
                    accessedAtMillis = System.currentTimeMillis(),
                    externalUri = null
                )
            )
        }

    override suspend fun logExternalAccess(externalUri: String, displayName: String, fileSizeBytes: Long) =
        withContext(dispatchers.io) {
            documentHistoryDao.upsert(
                DocumentHistoryEntity(
                    uri = externalUri,
                    displayName = displayName,
                    fileSizeBytes = fileSizeBytes,
                    accessedAtMillis = System.currentTimeMillis(),
                    externalUri = externalUri
                )
            )
        }

    override suspend fun removeFromHistory(uri: String) = withContext(dispatchers.io) {
        documentHistoryDao.delete(uri)
    }

    override suspend fun clearHistory() = withContext(dispatchers.io) {
        documentHistoryDao.clearAll()
    }
}
