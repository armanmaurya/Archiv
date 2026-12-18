package com.armanmaurya.archiv.data.local.mappers

import com.armanmaurya.archiv.core.format.DocumentFormat
import com.armanmaurya.archiv.data.local.entities.DocumentEntity
import com.armanmaurya.archiv.data.local.relations.DocumentWithTags
import com.armanmaurya.archiv.domain.model.Document
import java.io.File

fun DocumentEntity.toDomainDocument(tags: List<String> = emptyList()): Document {
    val byMime = DocumentFormat.fromMimeType(mimeType)
    val format = if (byMime != DocumentFormat.OTHER) {
        byMime
    } else {
        DocumentFormat.fromExtension(fileName.substringAfterLast('.', ""))
    }
    return Document(
        id = id,
        fileName = fileName,
        filePath = filePath,
        fileSizeBytes = fileSizeBytes,
        modifiedAtMillis = modifiedAtMillis,
        tags = tags,
        format = format,
        mimeType = mimeType
    )
}

fun DocumentWithTags.toDomainDocument(): Document {
    return document.toDomainDocument(tags = tags.map { it.name })
}

fun File.toDocumentEntity(
    lastOpenedAtMillis: Long?,
    mimeType: String = "application/pdf"
): DocumentEntity {
    return DocumentEntity(
        id = name,
        fileName = name,
        filePath = absolutePath,
        fileSizeBytes = length(),
        modifiedAtMillis = lastModified(),
        lastOpenedAtMillis = lastOpenedAtMillis,
        mimeType = mimeType
    )
}
