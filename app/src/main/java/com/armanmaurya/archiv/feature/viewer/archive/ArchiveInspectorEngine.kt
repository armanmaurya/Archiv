package com.armanmaurya.archiv.feature.viewer.archive

import android.content.Context
import android.net.Uri
import com.armanmaurya.archiv.core.coroutines.DispatcherProvider
import kotlinx.coroutines.withContext
import net.lingala.zip4j.ZipFile
import net.lingala.zip4j.exception.ZipException
import org.apache.commons.compress.PasswordRequiredException
import org.apache.commons.compress.archivers.sevenz.SevenZFile
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream
import org.apache.commons.compress.compressors.bzip2.BZip2CompressorInputStream
import org.apache.commons.compress.compressors.gzip.GzipCompressorInputStream
import org.apache.commons.compress.compressors.xz.XZCompressorInputStream
import java.io.BufferedInputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream

sealed interface ArchiveInspectionResult {
    data class Success(
        val kind: ArchiveContainerKind,
        val entries: List<ArchiveEntryInfo>
    ) : ArchiveInspectionResult

    data class PasswordRequired(
        val kind: ArchiveContainerKind,
        val wrongPassword: Boolean
    ) : ArchiveInspectionResult
}

/**
 * Inspects and extracts single entries from FOSS archive formats (ZIP, CBZ, 7Z, TAR, TAR.GZ, TAR.BZ2,
 * TAR.XZ, GZ, BZ2, XZ) while guarding against Zip-Slip and unbounded extraction.
 */
class ArchiveInspectorEngine(
    private val appContext: Context,
    private val dispatchers: DispatcherProvider
) {
    private var archiveFile: File? = null
    private var extractDir: File? = null
    private var detectedKind: ArchiveContainerKind? = null

    suspend fun openAndInspect(
        uri: Uri,
        fileName: String,
        password: String? = null
    ): ArchiveInspectionResult = withContext(dispatchers.io) {
        val localFile = ensureLocalArchiveFile(uri, fileName)
        val kind = detectedKind ?: detectKind(localFile, fileName).also { detectedKind = it }

        when (kind) {
            ArchiveContainerKind.ZIP, ArchiveContainerKind.CBZ -> inspectZip(localFile, kind, password)
            ArchiveContainerKind.SEVEN_Z -> inspectSevenZ(localFile, password)
            ArchiveContainerKind.TAR,
            ArchiveContainerKind.TAR_GZ,
            ArchiveContainerKind.TAR_BZ2,
            ArchiveContainerKind.TAR_XZ -> inspectTar(localFile, kind)
            ArchiveContainerKind.GZIP,
            ArchiveContainerKind.BZIP2,
            ArchiveContainerKind.XZ -> inspectSingleCompressed(localFile, kind, fileName)
        }
    }

    suspend fun extractEntry(
        entryPath: String,
        fileName: String,
        password: String? = null
    ): File = withContext(dispatchers.io) {
        val localFile = archiveFile ?: throw IOException("Archive not opened.")
        val kind = detectedKind ?: detectKind(localFile, fileName)
        val safePath = ArchiveTreeHelper.sanitizeEntryPath(entryPath)
            ?: throw IOException("Unsafe archive entry path.")

        val rootDir = extractDir ?: File(
            appContext.cacheDir,
            "archive_extract_${System.currentTimeMillis()}"
        ).apply { mkdirs() }.also { extractDir = it }

        val targetFile = File(rootDir, safePath)
        val canonicalRoot = rootDir.canonicalFile
        val canonicalTarget = targetFile.canonicalFile
        if (!canonicalTarget.path.startsWith(canonicalRoot.path + File.separator)) {
            throw IOException("Blocked unsafe path traversal.")
        }
        canonicalTarget.parentFile?.mkdirs()

        when (kind) {
            ArchiveContainerKind.ZIP, ArchiveContainerKind.CBZ -> extractFromZip(localFile, safePath, canonicalTarget, password)
            ArchiveContainerKind.SEVEN_Z -> extractFromSevenZ(localFile, safePath, canonicalTarget, password)
            ArchiveContainerKind.TAR,
            ArchiveContainerKind.TAR_GZ,
            ArchiveContainerKind.TAR_BZ2,
            ArchiveContainerKind.TAR_XZ -> extractFromTar(localFile, kind, safePath, canonicalTarget)
            ArchiveContainerKind.GZIP,
            ArchiveContainerKind.BZIP2,
            ArchiveContainerKind.XZ -> extractSingleCompressed(localFile, kind, canonicalTarget)
        }

        canonicalTarget
    }

    fun close() {
        runCatching { archiveFile?.delete() }
        runCatching { extractDir?.deleteRecursively() }
        archiveFile = null
        extractDir = null
        detectedKind = null
    }

    private fun ensureLocalArchiveFile(uri: Uri, fileName: String): File {
        archiveFile?.takeIf { it.exists() }?.let { return it }
        val ext = fileName.substringAfterLast('.', "bin").take(12)
        val temp = File(appContext.cacheDir, "archive_src_${System.currentTimeMillis()}.$ext")
        appContext.contentResolver.openInputStream(uri)?.use { input ->
            FileOutputStream(temp).use { output ->
                input.copyTo(output)
            }
        } ?: throw IOException("Unable to read archive stream.")
        archiveFile = temp
        return temp
    }

    private fun inspectZip(
        file: File,
        kind: ArchiveContainerKind,
        password: String?
    ): ArchiveInspectionResult {
        val zipFile = ZipFile(file)
        if (zipFile.isEncrypted) {
            if (password.isNullOrEmpty()) {
                return ArchiveInspectionResult.PasswordRequired(kind, wrongPassword = false)
            }
            zipFile.setPassword(password.toCharArray())
            val firstEncrypted = zipFile.fileHeaders.firstOrNull { !it.isDirectory && it.isEncrypted }
            if (firstEncrypted != null) {
                try {
                    zipFile.getInputStream(firstEncrypted).use { stream ->
                        val probe = ByteArray(1024)
                        stream.read(probe)
                    }
                } catch (e: ZipException) {
                    if (e.type == ZipException.Type.WRONG_PASSWORD) {
                        return ArchiveInspectionResult.PasswordRequired(kind, wrongPassword = true)
                    }
                    throw e
                }
            }
        }

        val entries = zipFile.fileHeaders.mapNotNull { header ->
            val safePath = ArchiveTreeHelper.sanitizeEntryPath(header.fileName) ?: return@mapNotNull null
            val name = safePath.substringAfterLast('/')
            ArchiveEntryInfo(
                path = safePath,
                name = name,
                sizeBytes = header.uncompressedSize.coerceAtLeast(0L),
                compressedSizeBytes = header.compressedSize.coerceAtLeast(0L),
                isDirectory = header.isDirectory,
                isEncrypted = header.isEncrypted
            )
        }
        return ArchiveInspectionResult.Success(kind, entries)
    }

    private fun inspectSevenZ(file: File, password: String?): ArchiveInspectionResult {
        return try {
            val builder = SevenZFile.builder().setFile(file)
            if (!password.isNullOrEmpty()) {
                builder.setPassword(password.toCharArray())
            }
            builder.get().use { sevenZ ->
                val entries = mutableListOf<ArchiveEntryInfo>()
                var entry = sevenZ.nextEntry
                while (entry != null) {
                    val safePath = ArchiveTreeHelper.sanitizeEntryPath(entry.name)
                    if (safePath != null) {
                        entries.add(
                            ArchiveEntryInfo(
                                path = safePath,
                                name = safePath.substringAfterLast('/'),
                                sizeBytes = entry.size.coerceAtLeast(0L),
                                compressedSizeBytes = entry.size.coerceAtLeast(0L),
                                isDirectory = entry.isDirectory,
                                isEncrypted = !password.isNullOrEmpty()
                            )
                        )
                    }
                    entry = sevenZ.nextEntry
                }
                ArchiveInspectionResult.Success(ArchiveContainerKind.SEVEN_Z, entries)
            }
        } catch (_: PasswordRequiredException) {
            ArchiveInspectionResult.PasswordRequired(
                ArchiveContainerKind.SEVEN_Z,
                wrongPassword = !password.isNullOrEmpty()
            )
        } catch (e: IOException) {
            val msg = e.message?.lowercase().orEmpty()
            if (msg.contains("password") || msg.contains("corrupt input")) {
                ArchiveInspectionResult.PasswordRequired(
                    ArchiveContainerKind.SEVEN_Z,
                    wrongPassword = !password.isNullOrEmpty()
                )
            } else {
                throw e
            }
        }
    }

    private fun inspectTar(file: File, kind: ArchiveContainerKind): ArchiveInspectionResult {
        val entries = mutableListOf<ArchiveEntryInfo>()
        openTarStream(file, kind).use { tar ->
            var entry = tar.nextEntry
            while (entry != null) {
                val safePath = ArchiveTreeHelper.sanitizeEntryPath(entry.name)
                if (safePath != null) {
                    entries.add(
                        ArchiveEntryInfo(
                            path = safePath,
                            name = safePath.substringAfterLast('/'),
                            sizeBytes = entry.size.coerceAtLeast(0L),
                            compressedSizeBytes = entry.size.coerceAtLeast(0L),
                            isDirectory = entry.isDirectory
                        )
                    )
                }
                entry = tar.nextEntry
            }
        }
        return ArchiveInspectionResult.Success(kind, entries)
    }

    private fun inspectSingleCompressed(
        file: File,
        kind: ArchiveContainerKind,
        fileName: String
    ): ArchiveInspectionResult {
        val innerName = stripCompressionSuffix(fileName)
        val safePath = ArchiveTreeHelper.sanitizeEntryPath(innerName) ?: "decompressed_file"
        val entry = ArchiveEntryInfo(
            path = safePath,
            name = safePath,
            sizeBytes = file.length(),
            compressedSizeBytes = file.length(),
            isDirectory = false
        )
        return ArchiveInspectionResult.Success(kind, listOf(entry))
    }

    private fun extractFromZip(
        archive: File,
        entryPath: String,
        target: File,
        password: String?
    ) {
        val zipFile = ZipFile(archive)
        if (!password.isNullOrEmpty()) {
            zipFile.setPassword(password.toCharArray())
        }
        val header = zipFile.fileHeaders.firstOrNull {
            ArchiveTreeHelper.sanitizeEntryPath(it.fileName) == entryPath && !it.isDirectory
        } ?: throw IOException("Archive entry not found: $entryPath")

        zipFile.getInputStream(header).use { input ->
            copyBounded(input, target)
        }
    }

    private fun extractFromSevenZ(
        archive: File,
        entryPath: String,
        target: File,
        password: String?
    ) {
        val builder = SevenZFile.builder().setFile(archive)
        if (!password.isNullOrEmpty()) {
            builder.setPassword(password.toCharArray())
        }
        builder.get().use { sevenZ ->
            var entry = sevenZ.nextEntry
            while (entry != null) {
                val safePath = ArchiveTreeHelper.sanitizeEntryPath(entry.name)
                if (safePath == entryPath && !entry.isDirectory) {
                    sevenZ.getInputStream(entry).use { input ->
                        copyBounded(input, target)
                    }
                    return
                }
                entry = sevenZ.nextEntry
            }
        }
        throw IOException("Archive entry not found: $entryPath")
    }

    private fun extractFromTar(
        archive: File,
        kind: ArchiveContainerKind,
        entryPath: String,
        target: File
    ) {
        openTarStream(archive, kind).use { tar ->
            var entry = tar.nextEntry
            while (entry != null) {
                val safePath = ArchiveTreeHelper.sanitizeEntryPath(entry.name)
                if (safePath == entryPath && !entry.isDirectory) {
                    copyBounded(tar, target)
                    return
                }
                entry = tar.nextEntry
            }
        }
        throw IOException("Archive entry not found: $entryPath")
    }

    private fun extractSingleCompressed(
        archive: File,
        kind: ArchiveContainerKind,
        target: File
    ) {
        val compressedStream = openCompressedStream(archive, kind)
        compressedStream.use { input ->
            copyBounded(input, target)
        }
    }

    private fun openTarStream(file: File, kind: ArchiveContainerKind): TarArchiveInputStream {
        val raw = BufferedInputStream(FileInputStream(file))
        val wrapped: InputStream = when (kind) {
            ArchiveContainerKind.TAR_GZ -> GzipCompressorInputStream(raw)
            ArchiveContainerKind.TAR_BZ2 -> BZip2CompressorInputStream(raw)
            ArchiveContainerKind.TAR_XZ -> XZCompressorInputStream(raw)
            else -> raw
        }
        return TarArchiveInputStream(wrapped)
    }

    private fun openCompressedStream(file: File, kind: ArchiveContainerKind): InputStream {
        val raw = BufferedInputStream(FileInputStream(file))
        return when (kind) {
            ArchiveContainerKind.GZIP -> GzipCompressorInputStream(raw)
            ArchiveContainerKind.BZIP2 -> BZip2CompressorInputStream(raw)
            ArchiveContainerKind.XZ -> XZCompressorInputStream(raw)
            else -> raw
        }
    }

    private fun copyBounded(input: InputStream, target: File) {
        var total = 0L
        val buffer = ByteArray(8192)
        FileOutputStream(target).use { output ->
            while (true) {
                val read = input.read(buffer)
                if (read == -1) break
                total += read
                if (total > MAX_EXTRACTED_ENTRY_BYTES) {
                    throw IOException("Extracted file exceeds 250 MB safety limit.")
                }
                output.write(buffer, 0, read)
            }
            output.flush()
        }
    }

    private fun detectKind(file: File, fileName: String): ArchiveContainerKind {
        val lower = fileName.lowercase()
        return when {
            lower.endsWith(".tar.gz") || lower.endsWith(".tgz") -> ArchiveContainerKind.TAR_GZ
            lower.endsWith(".tar.bz2") || lower.endsWith(".tbz2") -> ArchiveContainerKind.TAR_BZ2
            lower.endsWith(".tar.xz") || lower.endsWith(".txz") -> ArchiveContainerKind.TAR_XZ
            lower.endsWith(".cbz") -> ArchiveContainerKind.CBZ
            lower.endsWith(".zip") -> ArchiveContainerKind.ZIP
            lower.endsWith(".7z") -> ArchiveContainerKind.SEVEN_Z
            lower.endsWith(".tar") -> ArchiveContainerKind.TAR
            lower.endsWith(".gz") -> ArchiveContainerKind.GZIP
            lower.endsWith(".bz2") -> ArchiveContainerKind.BZIP2
            lower.endsWith(".xz") -> ArchiveContainerKind.XZ
            else -> detectByMagicBytes(file)
        }
    }

    private fun detectByMagicBytes(file: File): ArchiveContainerKind {
        val header = ByteArray(6)
        val count = runCatching { FileInputStream(file).use { it.read(header) } }.getOrDefault(0)
        if (count >= 2 && header[0] == 0x50.toByte() && header[1] == 0x4B.toByte()) {
            return ArchiveContainerKind.ZIP
        }
        if (count >= 6 &&
            header[0] == 0x37.toByte() && header[1] == 0x7A.toByte() &&
            header[2] == 0xBC.toByte() && header[3] == 0xAF.toByte() &&
            header[4] == 0x27.toByte() && header[5] == 0x1C.toByte()
        ) {
            return ArchiveContainerKind.SEVEN_Z
        }
        if (count >= 2 && header[0] == 0x1F.toByte() && header[1] == 0x8B.toByte()) {
            return ArchiveContainerKind.GZIP
        }
        if (count >= 3 && header[0] == 0x42.toByte() && header[1] == 0x5A.toByte() && header[2] == 0x68.toByte()) {
            return ArchiveContainerKind.BZIP2
        }
        if (count >= 6 &&
            header[0] == 0xFD.toByte() && header[1] == 0x37.toByte() &&
            header[2] == 0x7A.toByte() && header[3] == 0x58.toByte() &&
            header[4] == 0x5A.toByte() && header[5] == 0x00.toByte()
        ) {
            return ArchiveContainerKind.XZ
        }
        return ArchiveContainerKind.ZIP
    }

    private fun stripCompressionSuffix(fileName: String): String {
        val lower = fileName.lowercase()
        val stripped = when {
            lower.endsWith(".gz") -> fileName.dropLast(3)
            lower.endsWith(".bz2") -> fileName.dropLast(4)
            lower.endsWith(".xz") -> fileName.dropLast(3)
            else -> fileName
        }
        return stripped.ifBlank { "extracted_file" }
    }

    companion object {
        private const val MAX_EXTRACTED_ENTRY_BYTES = 250L * 1024L * 1024L
    }
}
