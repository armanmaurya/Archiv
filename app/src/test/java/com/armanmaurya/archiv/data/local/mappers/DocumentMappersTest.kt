package com.armanmaurya.archiv.data.local.mappers

import com.armanmaurya.archiv.data.local.entities.DocumentEntity
import com.armanmaurya.archiv.data.local.entities.TagEntity
import com.armanmaurya.archiv.data.local.relations.DocumentWithTags
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class DocumentMappersTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun `DocumentEntity maps to domain Document preserving fields and tags`() {
        val entity = DocumentEntity(
            id = "invoice.pdf",
            fileName = "invoice.pdf",
            filePath = "/storage/documents/invoice.pdf",
            fileSizeBytes = 2048L,
            modifiedAtMillis = 123456789L,
            lastOpenedAtMillis = 999L
        )

        val domain = entity.toDomainDocument(tags = listOf("finance", "tax"))

        assertEquals("invoice.pdf", domain.id)
        assertEquals("invoice.pdf", domain.fileName)
        assertEquals("/storage/documents/invoice.pdf", domain.filePath)
        assertEquals(2048L, domain.fileSizeBytes)
        assertEquals(123456789L, domain.modifiedAtMillis)
        assertEquals(listOf("finance", "tax"), domain.tags)
    }

    @Test
    fun `DocumentWithTags maps tag names to domain Document`() {
        val relation = DocumentWithTags(
            document = DocumentEntity(
                id = "scan.pdf",
                fileName = "scan.pdf",
                filePath = "/tmp/scan.pdf",
                fileSizeBytes = 100L,
                modifiedAtMillis = 500L,
                lastOpenedAtMillis = null
            ),
            tags = listOf(TagEntity(id = 1, name = "work"), TagEntity(id = 2, name = "receipt"))
        )

        val domain = relation.toDomainDocument()

        assertEquals("scan.pdf", domain.id)
        assertEquals(listOf("work", "receipt"), domain.tags)
    }

    @Test
    fun `File maps to DocumentEntity with file metadata`() {
        val file = tempFolder.newFile("sample.pdf")
        file.writeBytes(byteArrayOf(1, 2, 3, 4))

        val entity = file.toDocumentEntity(lastOpenedAtMillis = null)

        assertEquals("sample.pdf", entity.id)
        assertEquals("sample.pdf", entity.fileName)
        assertEquals(file.absolutePath, entity.filePath)
        assertEquals(4L, entity.fileSizeBytes)
        assertNull(entity.lastOpenedAtMillis)
    }
}
