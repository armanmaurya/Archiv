package com.armanmaurya.archiv.feature.viewer.archive

enum class ArchiveContainerKind(val label: String) {
    ZIP("ZIP"),
    CBZ("CBZ"),
    SEVEN_Z("7Z"),
    TAR("TAR"),
    TAR_GZ("TAR.GZ"),
    TAR_BZ2("TAR.BZ2"),
    TAR_XZ("TAR.XZ"),
    GZIP("GZIP"),
    BZIP2("BZIP2"),
    XZ("XZ")
}

data class ArchiveEntryInfo(
    val path: String,
    val name: String,
    val sizeBytes: Long,
    val compressedSizeBytes: Long,
    val isDirectory: Boolean,
    val isEncrypted: Boolean = false
)

data class ArchiveBrowserNode(
    val name: String,
    val fullPath: String,
    val isDirectory: Boolean,
    val sizeBytes: Long,
    val compressedSizeBytes: Long,
    val isEncrypted: Boolean
)

/**
 * Pure-Kotlin path sanitization (Zip-Slip guard) and hierarchical folder browsing helpers.
 */
object ArchiveTreeHelper {

    fun sanitizeEntryPath(rawPath: String): String? {
        val normalized = rawPath.replace('\\', '/').trim('/')
        if (normalized.isEmpty()) return null
        val segments = normalized.split('/').filter { it.isNotEmpty() && it != "." }
        if (segments.isEmpty()) return null
        if (segments.any { it == ".." }) return null
        return segments.joinToString("/")
    }

    fun listChildren(
        entries: List<ArchiveEntryInfo>,
        currentPath: String,
        query: String
    ): List<ArchiveBrowserNode> {
        val trimmedQuery = query.trim()
        if (trimmedQuery.isNotEmpty()) {
            return entries
                .asSequence()
                .filter { !it.isDirectory && it.path.contains(trimmedQuery, ignoreCase = true) }
                .map {
                    ArchiveBrowserNode(
                        name = it.name,
                        fullPath = it.path,
                        isDirectory = false,
                        sizeBytes = it.sizeBytes,
                        compressedSizeBytes = it.compressedSizeBytes,
                        isEncrypted = it.isEncrypted
                    )
                }
                .sortedBy { it.name.lowercase() }
                .toList()
        }

        val prefix = currentPath.trim('/').let { if (it.isEmpty()) "" else "$it/" }
        val nodesByName = LinkedHashMap<String, ArchiveBrowserNode>()

        for (entry in entries) {
            if (!entry.path.startsWith(prefix)) continue
            val remainder = entry.path.removePrefix(prefix)
            if (remainder.isEmpty()) continue

            val slashIdx = remainder.indexOf('/')
            if (slashIdx >= 0) {
                val folderName = remainder.substring(0, slashIdx)
                val folderPath = "$prefix$folderName"
                nodesByName.putIfAbsent(
                    folderName,
                    ArchiveBrowserNode(
                        name = folderName,
                        fullPath = folderPath,
                        isDirectory = true,
                        sizeBytes = 0L,
                        compressedSizeBytes = 0L,
                        isEncrypted = false
                    )
                )
            } else {
                val existing = nodesByName[remainder]
                if (existing == null || (!entry.isDirectory && existing.isDirectory)) {
                    nodesByName[remainder] = ArchiveBrowserNode(
                        name = remainder,
                        fullPath = entry.path,
                        isDirectory = entry.isDirectory,
                        sizeBytes = entry.sizeBytes,
                        compressedSizeBytes = entry.compressedSizeBytes,
                        isEncrypted = entry.isEncrypted
                    )
                }
            }
        }

        return nodesByName.values.sortedWith(
            compareByDescending<ArchiveBrowserNode> { it.isDirectory }
                .thenBy { it.name.lowercase() }
        )
    }
}
