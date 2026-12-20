package com.armanmaurya.archiv.data.repository

import android.net.Uri
import androidx.core.net.toUri
import com.armanmaurya.archiv.core.coroutines.DispatcherProvider
import com.armanmaurya.archiv.core.format.MimeTypeResolver
import com.armanmaurya.archiv.core.storage.AppStorageManager
import com.armanmaurya.archiv.core.storage.DownloadsExporter
import com.armanmaurya.archiv.core.storage.StorageFolderNotSetException
import com.armanmaurya.archiv.data.local.dao.DocumentDao
import com.armanmaurya.archiv.data.local.dao.DocumentTagDao
import com.armanmaurya.archiv.data.local.dao.TagDao
import com.armanmaurya.archiv.data.local.entities.DocumentEntity
import com.armanmaurya.archiv.data.local.mappers.toDomainDocument
import com.armanmaurya.archiv.domain.model.Document
import com.armanmaurya.archiv.domain.model.DocumentImportResult
import com.armanmaurya.archiv.domain.model.DocumentSort
import com.armanmaurya.archiv.domain.repository.DocumentLibraryRepository
import com.armanmaurya.archiv.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.IOException

class RoomDocumentLibraryRepository(
    private val documentDao: DocumentDao,
    private val tagDao: TagDao,
    private val documentTagDao: DocumentTagDao,
    private val storageManager: AppStorageManager,
    private val downloadsExporter: DownloadsExporter,
    private val mimeTypeResolver: MimeTypeResolver,
    private val settingsRepository: SettingsRepository,
    private val dispatchers: DispatcherProvider
) : DocumentLibraryRepository {

    private val syncMutex = Mutex()

    override fun observeDocuments(
        searchQuery: String,
        sort: DocumentSort,
        selectedTags: List<String>
    ): Flow<List<Document>> {
        val query = searchQuery.trim().ifBlank { "" }
        val tags = normalizeTagNames(selectedTags)
        val source = if (tags.isEmpty()) {
            when (sort) {
                DocumentSort.RECENT -> documentDao.observeByRecent(query)
                DocumentSort.NAME_ASC -> documentDao.observeByNameAsc(query)
                DocumentSort.SIZE_DESC -> documentDao.observeBySizeDesc(query)
            }
        } else {
            val tagCount = tags.size
            when (sort) {
                DocumentSort.RECENT -> documentDao.observeByRecentWithTags(query, tags, tagCount)
                DocumentSort.NAME_ASC -> documentDao.observeByNameAscWithTags(query, tags, tagCount)
                DocumentSort.SIZE_DESC -> documentDao.observeBySizeDescWithTags(query, tags, tagCount)
            }
        }
        return source.map { rows -> rows.map { it.toDomainDocument() } }
    }

    override suspend fun savePdf(pdfBytes: ByteArray): Uri {
        return savePdf(pdfBytes, storageManager.buildDefaultName("pdf"))
    }

    override suspend fun savePdf(pdfBytes: ByteArray, desiredName: String): Uri =
        withContext(dispatchers.io) {
            val fileName = storageManager.ensureExtension(desiredName, "pdf")
            val treeUri = settingsRepository.storageFolderUri.first()
            val saved = storageManager.writeBytesToSafFolder(
                treeUriString = treeUri,
                bytes = pdfBytes,
                desiredName = fileName,
                mimeType = "application/pdf"
            )
            val entity = DocumentEntity(
                id = saved.uri.toString(),
                fileName = saved.displayName,
                filePath = saved.uri.toString(),
                fileSizeBytes = saved.sizeBytes,
                modifiedAtMillis = saved.lastModifiedMillis,
                lastOpenedAtMillis = System.currentTimeMillis(),
                mimeType = saved.mimeType
            )
            documentDao.upsert(entity)
            saved.uri
        }

    override suspend fun importDocument(uri: Uri) = withContext(dispatchers.io) {
        val treeUri = settingsRepository.storageFolderUri.first()
        if (storageManager.resolveTreeFolder(treeUri) == null) {
            throw StorageFolderNotSetException()
        }

        val displayName = storageManager.getUriDisplayName(uri)
        val mimeType = mimeTypeResolver.resolveMimeType(uri, displayName)
        val fallbackExtension = mimeTypeResolver.extensionForMimeType(mimeType, fallback = "")
        val targetName = storageManager.resolveImportedFileName(displayName, fallbackExtension)

        val saved = storageManager.copyUriToSafFolder(
            treeUriString = treeUri,
            sourceUri = uri,
            desiredName = targetName,
            mimeType = mimeType
        )
        val uriString = saved.uri.toString()

        val entity = DocumentEntity(
            id = uriString,
            fileName = saved.displayName,
            filePath = uriString,
            fileSizeBytes = saved.sizeBytes,
            modifiedAtMillis = saved.lastModifiedMillis,
            lastOpenedAtMillis = System.currentTimeMillis(),
            mimeType = saved.mimeType
        )
        documentDao.upsert(entity)
    }

    override suspend fun importDocuments(uris: List<Uri>): DocumentImportResult =
        withContext(dispatchers.io) {
            var importedCount = 0
            var failedCount = 0
            for (uri in uris) {
                val imported = runCatching { importDocument(uri) }.isSuccess
                if (imported) importedCount++ else failedCount++
            }
            DocumentImportResult(imported = importedCount, failed = failedCount)
        }

    override suspend fun deleteDocument(documentId: String) = withContext(dispatchers.io) {
        val uri = resolveDocumentUri(documentId)
        if (uri != null) {
            storageManager.deleteSafDocument(uri)
        }
        documentDao.deleteById(documentId)
        tagDao.deleteOrphanedTags()
    }

    override suspend fun renameDocument(oldDocumentId: String, desiredName: String): Uri =
        withContext(dispatchers.io) {
            val existingEntity = documentDao.getById(oldDocumentId)
                ?: throw IOException("Document not found.")
            val oldUri = resolveDocumentUri(oldDocumentId)
                ?: throw IOException("Document URI is invalid.")

            val originalExtension = existingEntity.fileName.substringAfterLast('.', "").ifBlank {
                mimeTypeResolver.extensionForMimeType(existingEntity.mimeType, fallback = "")
            }
            val targetName = storageManager.ensureExtension(desiredName, originalExtension)
            val newUri = storageManager.renameSafDocument(oldUri, targetName) ?: oldUri
            val newId = newUri.toString()

            val newEntity = DocumentEntity(
                id = newId,
                fileName = targetName,
                filePath = newId,
                fileSizeBytes = storageManager.getUriFileSize(newUri).takeIf { it > 0L }
                    ?: existingEntity.fileSizeBytes,
                modifiedAtMillis = storageManager.getUriLastModified(newUri).takeIf { it > 0L }
                    ?: System.currentTimeMillis(),
                lastOpenedAtMillis = existingEntity.lastOpenedAtMillis,
                mimeType = existingEntity.mimeType
            )
            documentDao.upsert(newEntity)
            if (newId != oldDocumentId) {
                runCatching { documentTagDao.updateDocumentId(oldDocumentId, newId) }
                documentDao.deleteById(oldDocumentId)
            }
            newUri
        }

    override suspend fun updateLastOpened(documentId: String) = withContext(dispatchers.io) {
        documentDao.updateLastOpened(documentId, System.currentTimeMillis())
    }

    override suspend fun syncStorageFolder() = withContext(dispatchers.io) {
        syncMutex.withLock {
            val treeUriString = settingsRepository.storageFolderUri.first()
            val folder = storageManager.resolveTreeFolder(treeUriString) ?: return@withLock

            // 0. Automatically migrate any legacy in-app files into the user-chosen SAF folder
            migrateLegacyFilesToSafFolder(treeUriString)

            val safFiles = runCatching {
                folder.listFiles().filter { it.isFile && !it.name.isNullOrBlank() }
            }.getOrDefault(emptyList())

            val safById = safFiles.associateBy { it.uri.toString() }
            val existingDocs = documentDao.getAll().map { it.document }
            val existingById = existingDocs.associateBy { it.id }

            // 1. Add new files & refresh modified metadata for existing files inside SAF folder
            for (docFile in safFiles) {
                val uri = docFile.uri
                val id = uri.toString()
                val displayName = docFile.name ?: storageManager.getUriDisplayName(uri) ?: continue
                val size = docFile.length().takeIf { it > 0L } ?: storageManager.getUriFileSize(uri)
                val modified = docFile.lastModified().takeIf { it > 0L }
                    ?: storageManager.getUriLastModified(uri).takeIf { it > 0L }
                    ?: System.currentTimeMillis()
                val existing = existingById[id]

                if (existing == null) {
                    val mimeType = docFile.type
                        ?.takeIf { it.isNotBlank() }
                        ?: mimeTypeResolver.resolveMimeType(uri, displayName)
                    documentDao.upsert(
                        DocumentEntity(
                            id = id,
                            fileName = displayName,
                            filePath = id,
                            fileSizeBytes = size,
                            modifiedAtMillis = modified,
                            lastOpenedAtMillis = null,
                            mimeType = mimeType
                        )
                    )
                } else if (
                    existing.fileName != displayName ||
                    existing.fileSizeBytes != size ||
                    existing.modifiedAtMillis != modified
                ) {
                    documentDao.upsert(
                        existing.copy(
                            fileName = displayName,
                            fileSizeBytes = size,
                            modifiedAtMillis = modified
                        )
                    )
                }
            }

            // 2. Automatically clean up entries deleted externally (only SAF/content URIs; preserve legacy rows)
            var removedAny = false
            for (existing in existingDocs) {
                if (existing.id in safById) continue
                val isLegacyEntry = !existing.id.startsWith("content://")
                if (isLegacyEntry) continue
                val uri = resolveDocumentUri(existing.id)
                val stillExists = uri != null && storageManager.isUriAccessible(uri)
                if (!stillExists) {
                    documentDao.deleteById(existing.id)
                    removedAny = true
                }
            }
            if (removedAny) {
                tagDao.deleteOrphanedTags()
            }
        }
    }

    private suspend fun migrateLegacyFilesToSafFolder(treeUriString: String?) {
        val migratedPaths = mutableSetOf<String>()
        val existingDocs = documentDao.getAll().map { it.document }

        // A. Migrate legacy non-content:// rows tracked in Room (preserving tags & lastOpened)
        for (legacy in existingDocs) {
            if (legacy.id.startsWith("content://")) continue
            val legacyFile = storageManager.resolveLegacyFile(legacy.filePath)
                ?: storageManager.resolveLegacyFile(legacy.id)
                ?: continue
            if (!legacyFile.exists()) continue
            runCatching {
                val bytes = legacyFile.readBytes()
                if (bytes.isEmpty()) return@runCatching
                val saved = storageManager.writeBytesToSafFolder(
                    treeUriString = treeUriString,
                    bytes = bytes,
                    desiredName = legacy.fileName.ifBlank { legacyFile.name },
                    mimeType = legacy.mimeType.ifBlank { mimeTypeResolver.resolveMimeType(legacyFile) }
                )
                val newId = saved.uri.toString()
                documentDao.upsert(
                    DocumentEntity(
                        id = newId,
                        fileName = saved.displayName,
                        filePath = newId,
                        fileSizeBytes = saved.sizeBytes,
                        modifiedAtMillis = saved.lastModifiedMillis,
                        lastOpenedAtMillis = legacy.lastOpenedAtMillis,
                        mimeType = saved.mimeType
                    )
                )
                if (newId != legacy.id) {
                    runCatching { documentTagDao.updateDocumentId(legacy.id, newId) }
                    documentDao.deleteById(legacy.id)
                }
                legacyFile.delete()
                migratedPaths.add(legacyFile.absolutePath)
            }
        }

        // B. Migrate any orphaned legacy files still sitting inside getExternalFilesDir("documents")
        for (legacyFile in storageManager.listLegacyFiles()) {
            if (legacyFile.absolutePath in migratedPaths || !legacyFile.exists()) continue
            runCatching {
                val bytes = legacyFile.readBytes()
                if (bytes.isEmpty()) return@runCatching
                val mimeType = mimeTypeResolver.resolveMimeType(legacyFile)
                val saved = storageManager.writeBytesToSafFolder(
                    treeUriString = treeUriString,
                    bytes = bytes,
                    desiredName = legacyFile.name,
                    mimeType = mimeType
                )
                val newId = saved.uri.toString()
                documentDao.upsert(
                    DocumentEntity(
                        id = newId,
                        fileName = saved.displayName,
                        filePath = newId,
                        fileSizeBytes = saved.sizeBytes,
                        modifiedAtMillis = saved.lastModifiedMillis,
                        lastOpenedAtMillis = null,
                        mimeType = saved.mimeType
                    )
                )
                legacyFile.delete()
            }
        }
    }

    override suspend fun isDocumentSaved(fileName: String, fileSize: Long): Boolean =
        withContext(dispatchers.io) {
            documentDao.getByFileNameAndSize(fileName, fileSize) != null
        }

    override suspend fun saveExternalToDownloadsIfNeeded(uri: Uri): Uri {
        return downloadsExporter.saveExternalToDownloadsIfNeeded(uri)
    }

    override fun resolveDocumentUri(documentId: String): Uri? {
        val parsed = runCatching { Uri.parse(documentId) }.getOrNull()
        if (parsed != null && (parsed.scheme == "content" || parsed.scheme == "file")) {
            return parsed
        }
        return storageManager.resolveLegacyFile(documentId)?.toUri()
    }

    override fun getShareUri(documentId: String): Uri {
        return storageManager.resolveShareUri(documentId)
    }

    override fun getMimeType(documentId: String): String {
        val uri = resolveDocumentUri(documentId)
        return if (uri != null) {
            mimeTypeResolver.resolveMimeType(uri, storageManager.getUriDisplayName(uri) ?: documentId)
        } else {
            mimeTypeResolver.resolveMimeTypeFromFileName(documentId)
        }
    }

    override fun exportDocument(documentId: String): Uri {
        val uri = resolveDocumentUri(documentId)
            ?: throw IOException("Document is no longer accessible.")
        val legacyFile = storageManager.resolveLegacyFile(documentId)
        if (legacyFile != null) {
            return downloadsExporter.exportFile(legacyFile)
        }
        val displayName = storageManager.getUriDisplayName(uri)
            ?: storageManager.buildDefaultName("")
        val mimeType = mimeTypeResolver.resolveMimeType(uri, displayName)
        return downloadsExporter.exportUri(uri, displayName, mimeType)
    }

    private fun normalizeTagNames(rawTags: List<String>): List<String> {
        if (rawTags.isEmpty()) return emptyList()
        val seen = LinkedHashSet<String>()
        rawTags.forEach { tag ->
            val normalized = tag.trim()
            if (normalized.isNotEmpty()) seen.add(normalized)
        }
        return seen.toList()
    }
}
