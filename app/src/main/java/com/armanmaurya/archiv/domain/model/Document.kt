package com.armanmaurya.archiv.domain.model

import com.armanmaurya.archiv.core.format.DocumentFormat

data class Document(
    val id: String,
    val fileName: String,
    val filePath: String,
    val fileSizeBytes: Long,
    val modifiedAtMillis: Long,
    val tags: List<String> = emptyList(),
    val format: DocumentFormat = DocumentFormat.fromExtension(fileName.substringAfterLast('.', "")),
    val mimeType: String = format.defaultMimeType
)
