package com.armanmaurya.archiv.core.format

import android.content.Context
import android.net.Uri
import android.webkit.MimeTypeMap
import java.io.File

class MimeTypeResolver(
    private val appContext: Context
) {
    fun resolveMimeType(file: File): String {
        return resolveMimeTypeFromFileName(file.name)
    }

    fun resolveMimeTypeFromFileName(fileName: String): String {
        val ext = fileName.substringAfterLast('.', "").lowercase()
        if (ext.isBlank()) return "application/octet-stream"
        return EXTENSION_MIME_OVERRIDES[ext]
            ?: runCatching { MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) }.getOrNull()
            ?: "application/octet-stream"
    }

    fun resolveMimeType(uri: Uri, fallbackName: String? = null): String {
        val fromResolver = runCatching { appContext.contentResolver.getType(uri) }.getOrNull()
        if (!fromResolver.isNullOrBlank() && fromResolver != "application/octet-stream") {
            return fromResolver
        }
        val candidateName = fallbackName ?: uri.lastPathSegment.orEmpty()
        return resolveMimeTypeFromFileName(candidateName)
    }

    fun resolveFormat(fileName: String, mimeType: String? = null): DocumentFormat {
        val byMime = DocumentFormat.fromMimeType(mimeType)
        if (byMime != DocumentFormat.OTHER) return byMime
        val ext = fileName.substringAfterLast('.', "")
        return DocumentFormat.fromExtension(ext)
    }

    fun resolveFormat(uri: Uri, fallbackName: String? = null): DocumentFormat {
        val mime = resolveMimeType(uri, fallbackName)
        val byMime = DocumentFormat.fromMimeType(mime)
        if (byMime != DocumentFormat.OTHER) return byMime
        val name = fallbackName ?: uri.lastPathSegment.orEmpty()
        return DocumentFormat.fromExtension(name.substringAfterLast('.', ""))
    }

    fun extensionForMimeType(mimeType: String?, fallback: String = "pdf"): String {
        val normalized = mimeType?.lowercase()?.substringBefore(';')?.trim() ?: return fallback
        return MIME_EXTENSION_OVERRIDES[normalized]
            ?: runCatching { MimeTypeMap.getSingleton().getExtensionFromMimeType(normalized) }.getOrNull()
            ?: fallback
    }

    companion object {
        private val EXTENSION_MIME_OVERRIDES = mapOf(
            "pdf" to "application/pdf",
            "md" to "text/markdown",
            "markdown" to "text/markdown",
            "txt" to "text/plain",
            "log" to "text/plain",
            "csv" to "text/csv",
            "tsv" to "text/tab-separated-values",
            "json" to "application/json",
            "xml" to "application/xml",
            "jpg" to "image/jpeg",
            "jpeg" to "image/jpeg",
            "png" to "image/png",
            "webp" to "image/webp",
            "gif" to "image/gif",
            "bmp" to "image/bmp",
            "heic" to "image/heic",
            "heif" to "image/heif",
            "svg" to "image/svg+xml",
            "mp3" to "audio/mpeg",
            "m4a" to "audio/mp4",
            "aac" to "audio/aac",
            "ogg" to "audio/ogg",
            "oga" to "audio/ogg",
            "opus" to "audio/opus",
            "flac" to "audio/flac",
            "wav" to "audio/wav",
            "zip" to "application/zip",
            "cbz" to "application/vnd.comicbook+zip",
            "7z" to "application/x-7z-compressed",
            "tar" to "application/x-tar",
            "tgz" to "application/gzip",
            "tbz2" to "application/x-bzip2",
            "txz" to "application/x-xz",
            "gz" to "application/gzip",
            "bz2" to "application/x-bzip2",
            "xz" to "application/x-xz",
            "rtf" to "application/rtf",
            "doc" to "application/msword",
            "docx" to "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
            "xls" to "application/vnd.ms-excel",
            "xlsx" to "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
            "ppt" to "application/vnd.ms-powerpoint",
            "pptx" to "application/vnd.openxmlformats-officedocument.presentationml.presentation",
            "odt" to "application/vnd.oasis.opendocument.text",
            "ods" to "application/vnd.oasis.opendocument.spreadsheet",
            "odp" to "application/vnd.oasis.opendocument.presentation",
            "epub" to "application/epub+zip"
        )

        private val MIME_EXTENSION_OVERRIDES = EXTENSION_MIME_OVERRIDES
            .entries
            .associate { (ext, mime) -> mime to ext } + mapOf(
            "image/jpeg" to "jpg",
            "text/plain" to "txt",
            "text/markdown" to "md"
        )
    }
}
