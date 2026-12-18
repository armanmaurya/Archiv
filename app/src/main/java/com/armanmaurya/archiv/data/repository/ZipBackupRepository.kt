package com.armanmaurya.archiv.data.repository

import android.content.Context
import android.net.Uri
import com.armanmaurya.archiv.core.coroutines.DispatcherProvider
import com.armanmaurya.archiv.data.local.dao.DocumentDao
import com.armanmaurya.archiv.data.local.dao.DocumentTagDao
import com.armanmaurya.archiv.data.local.dao.TagDao
import com.armanmaurya.archiv.data.local.entities.DocumentEntity
import com.armanmaurya.archiv.data.local.entities.TagEntity
import com.armanmaurya.archiv.domain.model.BackupImportResult
import com.armanmaurya.archiv.domain.model.ImportConflictStrategy
import com.armanmaurya.archiv.domain.repository.BackupRepository as BackupRepositoryContract
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

@Serializable
data class BackupManifest(
    val version: Int = 2,
    val exportedAt: String,
    val documents: List<BackupDocumentMeta>
)

@Serializable
data class BackupDocumentMeta(
    val id: String,
    val name: String,
    val tags: List<String> = emptyList(),
    val file: String = "",
    val uri: String? = null,
    val fileSizeBytes: Long = 0L,
    val modifiedAtMillis: Long = 0L,
    val mimeType: String? = null
)

/**
 * Metadata-only backup repository: exports/imports document URI references, names, sizes,
 * timestamps, MIME types, and tags without duplicating document binaries inside the app.
 */
class ZipBackupRepository(
    private val appContext: Context,
    private val documentDao: DocumentDao,
    private val tagDao: TagDao,
    private val documentTagDao: DocumentTagDao,
    private val dispatchers: DispatcherProvider,
    private val json: Json = defaultJson
) : BackupRepositoryContract {

    override suspend fun exportBackup(destUri: Uri): Int = withContext(dispatchers.io) {
        val allDocs = documentDao.getAll()
        if (allDocs.isEmpty()) throw IOException("No documents to export.")

        val manifest = BackupManifest(
            version = 2,
            exportedAt = isoNow(),
            documents = allDocs.map { dwt ->
                BackupDocumentMeta(
                    id = dwt.document.id,
                    name = dwt.document.fileName,
                    tags = dwt.tags.map { it.name },
                    file = dwt.document.filePath,
                    uri = dwt.document.filePath,
                    fileSizeBytes = dwt.document.fileSizeBytes,
                    modifiedAtMillis = dwt.document.modifiedAtMillis,
                    mimeType = dwt.document.mimeType
                )
            }
        )

        val resolver = appContext.contentResolver
        resolver.openOutputStream(destUri)
            ?.buffered()
            ?.let { outputStream ->
                ZipOutputStream(outputStream).use { zos ->
                    zos.putNextEntry(ZipEntry(METADATA_ENTRY))
                    zos.write(json.encodeToString(manifest).toByteArray(Charsets.UTF_8))
                    zos.closeEntry()
                }
            } ?: throw IOException("Cannot open output stream for backup file.")

        allDocs.size
    }

    override suspend fun importBackup(uri: Uri, strategy: ImportConflictStrategy): BackupImportResult =
        withContext(dispatchers.io) {
            val resolver = appContext.contentResolver
            var imported = 0
            var skipped = 0
            var failed = 0

            val metaBytes = resolver.openInputStream(uri)?.use { inputStream ->
                ZipInputStream(inputStream.buffered()).use { zis ->
                    var entry = zis.nextEntry
                    var result: ByteArray? = null
                    while (entry != null) {
                        if (!entry.isDirectory && entry.name == METADATA_ENTRY) {
                            result = zis.readBytes()
                            break
                        }
                        zis.closeEntry()
                        entry = zis.nextEntry
                    }
                    result
                }
            } ?: throw IOException("Cannot open backup file.")
            metaBytes ?: throw IOException("Invalid backup: $METADATA_ENTRY missing.")

            val manifest = json.decodeFromString<BackupManifest>(String(metaBytes, Charsets.UTF_8))
            for (meta in manifest.documents) {
                currentCoroutineContext().ensureActive()
                try {
                    val targetUri = meta.uri?.takeIf { it.isNotBlank() } ?: meta.id
                    val existing = documentDao.getById(meta.id)
                    when {
                        existing != null && strategy == ImportConflictStrategy.SKIP -> {
                            skipped++
                        }
                        else -> {
                            val entityId = if (existing != null && strategy == ImportConflictStrategy.RENAME) {
                                "${meta.id}#${System.nanoTime()}"
                            } else {
                                meta.id
                            }
                            val entity = DocumentEntity(
                                id = entityId,
                                fileName = meta.name,
                                filePath = targetUri,
                                fileSizeBytes = meta.fileSizeBytes,
                                modifiedAtMillis = meta.modifiedAtMillis.takeIf { it > 0L }
                                    ?: System.currentTimeMillis(),
                                lastOpenedAtMillis = null,
                                mimeType = meta.mimeType ?: "application/octet-stream"
                            )
                            documentDao.upsert(entity)

                            if (meta.tags.isNotEmpty()) {
                                tagDao.insertAll(meta.tags.map { TagEntity(name = it) })
                                val storedTags = tagDao.getByNames(meta.tags)
                                documentTagDao.replaceTags(entity.id, storedTags.map { it.id })
                                tagDao.deleteOrphanedTags()
                            }
                            imported++
                        }
                    }
                } catch (_: Exception) {
                    failed++
                }
            }

            BackupImportResult(imported = imported, skipped = skipped, failed = failed)
        }

    private fun isoNow(): String =
        SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US)
            .apply { timeZone = TimeZone.getTimeZone("UTC") }
            .format(Date())

    companion object {
        private const val METADATA_ENTRY = "metadata.json"
        val defaultJson = Json {
            ignoreUnknownKeys = true
            prettyPrint = true
        }
    }
}
