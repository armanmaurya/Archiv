package com.armanmaurya.archiv.core.storage

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import androidx.documentfile.provider.DocumentFile
import java.io.File
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class StorageFolderNotSetException(
    message: String = "Please choose a storage folder in Settings before saving files."
) : IOException(message)

data class SafSavedFile(
    val uri: Uri,
    val displayName: String,
    val sizeBytes: Long,
    val lastModifiedMillis: Long,
    val mimeType: String
)

/**
 * Manages user-owned Storage Access Framework (SAF) folders, persistable content:// URI
 * permissions, and safe filename/metadata helpers. No user document files are stored inside
 * app-private storage.
 */
class AppStorageManager(
    private val appContext: Context
) {
    fun takePersistablePermissions(uri: Uri, write: Boolean = false) {
        if (uri.scheme != "content") return
        val flags = if (write) {
            Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        } else {
            Intent.FLAG_GRANT_READ_URI_PERMISSION
        }
        runCatching {
            appContext.contentResolver.takePersistableUriPermission(uri, flags)
        }.onFailure {
            if (write) {
                runCatching {
                    appContext.contentResolver.takePersistableUriPermission(
                        uri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                }
            }
        }
    }

    fun resolveTreeFolder(treeUriString: String?): DocumentFile? {
        if (treeUriString.isNullOrBlank()) return null
        val treeUri = runCatching { Uri.parse(treeUriString) }.getOrNull() ?: return null
        val folder = DocumentFile.fromTreeUri(appContext, treeUri) ?: return null
        return if (folder.exists() && folder.isDirectory && folder.canWrite()) folder else null
    }

    fun writeBytesToSafFolder(
        treeUriString: String?,
        bytes: ByteArray,
        desiredName: String,
        mimeType: String
    ): SafSavedFile {
        if (bytes.isEmpty()) {
            throw IOException("Generated document is empty.")
        }
        val folder = resolveTreeFolder(treeUriString)
            ?: throw StorageFolderNotSetException()
        val uniqueName = buildUniqueSafName(folder, desiredName)
        val target = folder.createFile(mimeType, uniqueName)
            ?: throw IOException("Unable to create file in the selected storage folder.")

        try {
            appContext.contentResolver.openOutputStream(target.uri, "wt")?.use { out ->
                out.write(bytes)
                out.flush()
            } ?: throw IOException("Unable to open output stream for selected storage folder.")
        } catch (ex: Exception) {
            runCatching { target.delete() }
            throw if (ex is IOException) ex else IOException("Unable to save document: ${ex.message}", ex)
        }

        val now = System.currentTimeMillis()
        val actualName = getUriDisplayName(target.uri) ?: target.name ?: uniqueName
        val actualSize = getUriFileSize(target.uri).takeIf { it > 0L } ?: bytes.size.toLong()
        val actualModified = getUriLastModified(target.uri).takeIf { it > 0L } ?: now
        return SafSavedFile(
            uri = target.uri,
            displayName = actualName,
            sizeBytes = actualSize,
            lastModifiedMillis = actualModified,
            mimeType = mimeType
        )
    }

    fun copyUriToSafFolder(
        treeUriString: String?,
        sourceUri: Uri,
        desiredName: String,
        mimeType: String
    ): SafSavedFile {
        val folder = resolveTreeFolder(treeUriString)
            ?: throw StorageFolderNotSetException()
        val uniqueName = buildUniqueSafName(folder, desiredName, defaultExtension = "")
        val target = folder.createFile(mimeType, uniqueName)
            ?: throw IOException("Unable to create file in the selected storage folder.")

        try {
            appContext.contentResolver.openInputStream(sourceUri)?.use { input ->
                appContext.contentResolver.openOutputStream(target.uri, "wt")?.use { out ->
                    input.copyTo(out)
                    out.flush()
                } ?: throw IOException("Unable to open output stream for selected storage folder.")
            } ?: throw IOException("Unable to read selected document.")
        } catch (ex: Exception) {
            runCatching { target.delete() }
            throw if (ex is IOException) ex else IOException("Unable to import document: ${ex.message}", ex)
        }

        val now = System.currentTimeMillis()
        val actualName = getUriDisplayName(target.uri) ?: target.name ?: uniqueName
        val actualSize = getUriFileSize(target.uri)
        val actualModified = getUriLastModified(target.uri).takeIf { it > 0L } ?: now
        return SafSavedFile(
            uri = target.uri,
            displayName = actualName,
            sizeBytes = actualSize,
            lastModifiedMillis = actualModified,
            mimeType = mimeType
        )
    }

    fun renameSafDocument(documentUri: Uri, desiredName: String): Uri? {
        if (documentUri.scheme == "content") {
            val docFile = DocumentFile.fromSingleUri(appContext, documentUri)
            if (docFile != null && docFile.renameTo(desiredName)) {
                return docFile.uri
            }
            return runCatching {
                DocumentsContract.renameDocument(appContext.contentResolver, documentUri, desiredName)
            }.getOrNull()
        }
        return null
    }

    fun deleteSafDocument(documentUri: Uri): Boolean {
        return if (documentUri.scheme == "content") {
            val deletedViaDocFile = runCatching {
                DocumentFile.fromSingleUri(appContext, documentUri)?.delete() == true
            }.getOrDefault(false)
            deletedViaDocFile || runCatching {
                DocumentsContract.deleteDocument(appContext.contentResolver, documentUri)
            }.getOrDefault(false)
        } else {
            val file = resolveLegacyFile(documentUri.toString())
            file?.delete() ?: false
        }
    }

    fun listLegacyFiles(): List<File> {
        val legacyDir = appContext.getExternalFilesDir("documents") ?: return emptyList()
        return legacyDir.listFiles()?.filter { it.isFile } ?: emptyList()
    }

    fun resolveLegacyFile(documentIdOrPath: String): File? {
        val rawPath = when {
            documentIdOrPath.startsWith("file://") -> documentIdOrPath.removePrefix("file://")
            documentIdOrPath.startsWith("/") -> documentIdOrPath
            !documentIdOrPath.contains('/') && !documentIdOrPath.contains('\\') && !documentIdOrPath.contains(':') -> {
                val legacyDir = appContext.getExternalFilesDir("documents") ?: return null
                return File(legacyDir, documentIdOrPath).takeIf { it.exists() && it.isFile }
            }
            else -> return null
        }
        val file = File(rawPath)
        return if (file.exists() && file.isFile) file else null
    }

    fun resolveShareUri(documentIdOrUri: String): Uri {
        val parsed = runCatching { Uri.parse(documentIdOrUri) }.getOrNull()
        if (parsed != null && parsed.scheme == "content") {
            return parsed
        }
        val legacyFile = resolveLegacyFile(documentIdOrUri)
            ?: throw IOException("Document is no longer accessible.")
        return FileProvider.getUriForFile(
            appContext,
            "${appContext.packageName}.fileprovider",
            legacyFile
        )
    }

    fun isUriAccessible(uri: Uri): Boolean {
        if (uri.scheme == "file") {
            val path = uri.path ?: return false
            return File(path).exists()
        }
        val existsViaDocFile = runCatching {
            DocumentFile.fromSingleUri(appContext, uri)?.exists() == true
        }.getOrDefault(false)
        if (existsViaDocFile) return true

        return runCatching {
            appContext.contentResolver.openInputStream(uri)?.use { true } ?: false
        }.getOrDefault(false)
    }

    fun getUriDisplayName(uri: Uri): String? {
        if (uri.scheme == "file") {
            return uri.lastPathSegment?.takeIf { it.isNotBlank() }
        }
        try {
            appContext.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (index >= 0 && cursor.moveToFirst()) {
                    val name = cursor.getString(index)
                    if (!name.isNullOrBlank()) return name
                }
            }
        } catch (_: Exception) {
            // Ignore provider query errors and let caller fall back
        }
        val path = uri.path ?: return null
        val cut = path.lastIndexOf('/')
        return if (cut != -1) path.substring(cut + 1).takeIf { it.isNotBlank() } else path.takeIf { it.isNotBlank() }
    }

    fun getUriFileSize(uri: Uri): Long {
        if (uri.scheme == "file") {
            return uri.path?.let { File(it).length() } ?: 0L
        }
        try {
            appContext.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { cursor ->
                val index = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (index >= 0 && cursor.moveToFirst()) {
                    return cursor.getLong(index)
                }
            }
        } catch (_: Exception) {
            // Ignore provider query errors
        }
        return 0L
    }

    fun getUriLastModified(uri: Uri): Long {
        if (uri.scheme == "file") {
            return uri.path?.let { File(it).lastModified() } ?: 0L
        }
        try {
            appContext.contentResolver.query(
                uri,
                arrayOf(DocumentsContract.Document.COLUMN_LAST_MODIFIED),
                null,
                null,
                null
            )?.use { cursor ->
                val index = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_LAST_MODIFIED)
                if (index >= 0 && cursor.moveToFirst() && !cursor.isNull(index)) {
                    return cursor.getLong(index)
                }
            }
        } catch (_: Exception) {
            // Ignore provider query errors
        }
        return 0L
    }

    fun buildUniqueSafName(directory: DocumentFile, desiredName: String, defaultExtension: String = "pdf"): String {
        val sanitizedName = desiredName.ifBlank { buildDefaultName(defaultExtension) }
        val hasDot = sanitizedName.contains('.') && !sanitizedName.endsWith('.')
        val baseName = if (hasDot) sanitizedName.substringBeforeLast('.') else sanitizedName
        val extension = if (hasDot) sanitizedName.substringAfterLast('.') else defaultExtension

        val existingNames = runCatching {
            directory.listFiles().mapNotNull { it.name?.lowercase(Locale.ROOT) }.toSet()
        }.getOrDefault(emptySet())

        fun nameFor(stem: String): String =
            if (extension.isBlank()) stem else "$stem.$extension"

        var candidate = nameFor(baseName)
        var index = 1
        while (candidate.lowercase(Locale.ROOT) in existingNames) {
            candidate = nameFor("${baseName}_$index")
            index++
        }
        return candidate
    }

    fun buildDefaultName(extension: String = "pdf"): String {
        val timestamp = SimpleDateFormat("dd MMMM yyyy hh-mm a", Locale.ENGLISH)
            .format(Date())
        return if (extension.isBlank()) "Archiv $timestamp" else "Archiv $timestamp.$extension"
    }

    fun ensureExtension(name: String, extension: String = "pdf"): String {
        val trimmed = name.trim()
        if (trimmed.isBlank()) {
            return buildDefaultName(extension)
        }
        if (extension.isBlank()) return trimmed
        val suffix = ".$extension"
        return if (trimmed.endsWith(suffix, ignoreCase = true)) {
            trimmed
        } else {
            "$trimmed$suffix"
        }
    }

    fun resolveImportedFileName(desiredName: String?, fallbackExtension: String): String {
        val trimmed = desiredName?.trim().orEmpty()
        if (trimmed.isBlank()) {
            return buildDefaultName(fallbackExtension)
        }
        val existingExt = trimmed.substringAfterLast('.', "")
        return if (existingExt.isNotBlank() && trimmed.contains('.')) {
            trimmed
        } else {
            ensureExtension(trimmed, fallbackExtension)
        }
    }
}
