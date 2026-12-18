package com.armanmaurya.archiv.core.storage

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.annotation.RequiresApi
import androidx.core.net.toUri
import com.armanmaurya.archiv.core.coroutines.DispatcherProvider
import com.armanmaurya.archiv.core.format.MimeTypeResolver
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.IOException

/**
 * Exports internal or external documents to the public Downloads directory across Android API levels.
 */
class DownloadsExporter(
    private val appContext: Context,
    private val storageManager: AppStorageManager,
    private val mimeTypeResolver: MimeTypeResolver,
    private val dispatchers: DispatcherProvider
) {
    fun exportFile(sourceFile: File): Uri {
        if (!sourceFile.exists() || !sourceFile.isFile) {
            throw IOException("Source document does not exist.")
        }
        val mimeType = mimeTypeResolver.resolveMimeType(sourceFile)
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            exportToMediaStore(sourceFile, mimeType)
        } else {
            exportToLegacyDownloads(sourceFile, mimeType)
        }
    }

    fun exportUri(sourceUri: Uri, displayName: String, mimeType: String): Uri {
        val safeName = displayName.ifBlank { storageManager.buildDefaultName("") }
        val tempFile = File(appContext.cacheDir, "export_${System.nanoTime()}_$safeName")
        try {
            appContext.contentResolver.openInputStream(sourceUri)?.use { input ->
                FileOutputStream(tempFile).use { output ->
                    input.copyTo(output)
                    output.flush()
                }
            } ?: throw IOException("Unable to open source document.")
            if (!tempFile.exists() || tempFile.length() == 0L) {
                throw IOException("Source document is empty.")
            }
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                exportToMediaStore(tempFile, mimeType, targetName = safeName)
            } else {
                exportToLegacyDownloads(tempFile, mimeType, targetName = safeName)
            }
        } finally {
            runCatching { tempFile.delete() }
        }
    }

    suspend fun saveExternalToDownloadsIfNeeded(uri: Uri): Uri = withContext(dispatchers.io) {
        val resolver = appContext.contentResolver
        val displayName = storageManager.getUriDisplayName(uri)
            ?: uri.lastPathSegment
            ?: storageManager.buildDefaultName("pdf")
        val mimeType = mimeTypeResolver.resolveMimeType(uri, displayName)
        val ext = mimeTypeResolver.extensionForMimeType(mimeType, fallback = "pdf")
        val desiredName = storageManager.ensureExtension(displayName, ext)
        val fileSize = storageManager.getUriFileSize(uri)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val projection = arrayOf(MediaStore.Downloads._ID, MediaStore.Downloads.SIZE)
            val selection = "${MediaStore.Downloads.DISPLAY_NAME} = ?"
            val selectionArgs = arrayOf(desiredName)

            try {
                resolver.query(
                    MediaStore.Downloads.EXTERNAL_CONTENT_URI,
                    projection,
                    selection,
                    selectionArgs,
                    null
                )?.use { cursor ->
                    val idIndex = cursor.getColumnIndexOrThrow(MediaStore.Downloads._ID)
                    val sizeIndex = cursor.getColumnIndexOrThrow(MediaStore.Downloads.SIZE)
                    while (cursor.moveToNext()) {
                        val size = cursor.getLong(sizeIndex)
                        if (size == fileSize || fileSize == 0L) {
                            val id = cursor.getLong(idIndex)
                            return@withContext ContentUris.withAppendedId(
                                MediaStore.Downloads.EXTERNAL_CONTENT_URI,
                                id
                            )
                        }
                    }
                }
            } catch (_: Exception) {
                // Ignore query issues and attempt export
            }
        } else {
            @Suppress("DEPRECATION")
            val downloadsDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
            val existingFile = File(downloadsDir, desiredName)
            if (existingFile.exists() && (existingFile.length() == fileSize || fileSize == 0L)) {
                return@withContext existingFile.toUri()
            }
        }

        try {
            val tempFile = File(appContext.cacheDir, desiredName)
            resolver.openInputStream(uri)?.use { input ->
                FileOutputStream(tempFile).use { output ->
                    input.copyTo(output)
                }
            }
            if (tempFile.exists() && tempFile.length() > 0) {
                val newUri = exportFile(tempFile)
                tempFile.delete()
                return@withContext newUri
            }
        } catch (_: Exception) {
            // Fall back to original URI if export fails
        }
        uri
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    private fun exportToMediaStore(sourceFile: File, mimeType: String, targetName: String = sourceFile.name): Uri {
        val resolver = appContext.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, targetName)
            put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
            put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }

        val destinationUri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
            ?: throw IOException("Unable to create export destination in Downloads.")

        try {
            sourceFile.inputStream().use { inputStream ->
                resolver.openOutputStream(destinationUri, "w")?.use { outputStream ->
                    inputStream.copyTo(outputStream)
                    outputStream.flush()
                } ?: throw IOException("Unable to open export destination output stream.")
            }

            values.clear()
            values.put(MediaStore.MediaColumns.IS_PENDING, 0)
            resolver.update(destinationUri, values, null, null)
        } catch (error: IOException) {
            resolver.delete(destinationUri, null, null)
            throw error
        } catch (error: SecurityException) {
            resolver.delete(destinationUri, null, null)
            throw error
        }

        return destinationUri
    }

    @Suppress("DEPRECATION")
    private fun exportToLegacyDownloads(sourceFile: File, mimeType: String, targetName: String = sourceFile.name): Uri {
        val downloadsDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
            ?: throw IOException("Downloads directory is unavailable.")
        if (!downloadsDir.exists() && !downloadsDir.mkdirs()) {
            throw IOException("Unable to create Downloads directory.")
        }

        val destinationFile = buildUniqueLocalFile(downloadsDir, targetName)
        sourceFile.inputStream().use { inputStream ->
            FileOutputStream(destinationFile).use { outputStream ->
                inputStream.copyTo(outputStream)
                outputStream.flush()
            }
        }

        if (destinationFile.length() == 0L) {
            destinationFile.delete()
            throw IOException("Exported document is empty.")
        }

        MediaScannerConnection.scanFile(
            appContext,
            arrayOf(destinationFile.absolutePath),
            arrayOf(mimeType),
            null
        )

        return destinationFile.toUri()
    }

    private fun buildUniqueLocalFile(directory: File, desiredName: String): File {
        val hasDot = desiredName.contains('.') && !desiredName.endsWith('.')
        val baseName = if (hasDot) desiredName.substringBeforeLast('.') else desiredName
        val extension = if (hasDot) desiredName.substringAfterLast('.') else ""
        fun fileFor(stem: String): File =
            if (extension.isBlank()) File(directory, stem) else File(directory, "$stem.$extension")
        var candidate = fileFor(baseName)
        var index = 1
        while (candidate.exists()) {
            candidate = fileFor("${baseName}_$index")
            index++
        }
        return candidate
    }
}
