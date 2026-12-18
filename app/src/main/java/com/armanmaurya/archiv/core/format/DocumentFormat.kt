package com.armanmaurya.archiv.core.format

/**
 * Canonical document categories understood by Archiv's storage, thumbnail, and viewer pipelines.
 * New file types can be added here and wired to a ViewerPlugin / ThumbnailStrategy without modifying callers.
 */
enum class DocumentFormat(
    val displayLabel: String,
    val defaultExtension: String,
    val defaultMimeType: String
) {
    PDF(displayLabel = "PDF", defaultExtension = "pdf", defaultMimeType = "application/pdf"),
    IMAGE(displayLabel = "Image", defaultExtension = "jpg", defaultMimeType = "image/*"),
    TEXT(displayLabel = "Text", defaultExtension = "txt", defaultMimeType = "text/plain"),
    AUDIO(displayLabel = "Audio", defaultExtension = "mp3", defaultMimeType = "audio/*"),
    ARCHIVE(displayLabel = "Archive", defaultExtension = "zip", defaultMimeType = "application/zip"),
    OTHER(displayLabel = "Document", defaultExtension = "", defaultMimeType = "application/octet-stream");

    companion object {
        private val ARCHIVE_MIME_TYPES = setOf(
            "application/zip",
            "application/x-zip-compressed",
            "application/x-7z-compressed",
            "application/x-tar",
            "application/gzip",
            "application/x-gzip",
            "application/x-bzip2",
            "application/x-xz",
            "application/vnd.comicbook+zip",
            "application/x-cbz"
        )

        fun fromMimeType(mimeType: String?): DocumentFormat {
            val normalized = mimeType?.lowercase()?.substringBefore(';')?.trim().orEmpty()
            return when {
                normalized == "application/pdf" -> PDF
                normalized.startsWith("image/") -> IMAGE
                normalized.startsWith("audio/") -> AUDIO
                normalized in ARCHIVE_MIME_TYPES -> ARCHIVE
                normalized.startsWith("text/") ||
                    normalized == "application/json" ||
                    normalized == "application/xml" -> TEXT
                else -> OTHER
            }
        }

        fun fromExtension(extension: String?): DocumentFormat {
            return when (extension?.lowercase()?.trimStart('.').orEmpty()) {
                "pdf" -> PDF
                "jpg", "jpeg", "png", "webp", "bmp", "gif", "heic", "heif", "svg" -> IMAGE
                "txt", "md", "markdown", "csv", "tsv", "json", "xml", "log" -> TEXT
                "mp3", "m4a", "aac", "ogg", "oga", "opus", "flac", "wav", "amr", "mid", "midi" -> AUDIO
                "zip", "cbz", "7z", "tar", "tgz", "tbz2", "txz", "gz", "bz2", "xz" -> ARCHIVE
                else -> OTHER
            }
        }
    }
}
