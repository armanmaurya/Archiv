package com.armanmaurya.archiv.data.repository

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import com.armanmaurya.archiv.core.coroutines.DispatcherProvider
import com.armanmaurya.archiv.data.local.dao.DocumentDao
import com.armanmaurya.archiv.data.local.dao.DocumentTagDao
import com.armanmaurya.archiv.data.local.dao.TagDao
import com.armanmaurya.archiv.data.local.entities.DocumentEntity
import com.armanmaurya.archiv.data.local.relations.DocumentWithTags
import com.armanmaurya.archiv.data.local.entities.TagEntity
import com.armanmaurya.archiv.domain.model.ImportConflictStrategy
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream

class ZipBackupRepositoryTest {

    private val testDispatchers = object : DispatcherProvider {
        override val main: CoroutineDispatcher = Dispatchers.Unconfined
        override val io: CoroutineDispatcher = Dispatchers.Unconfined
        override val default: CoroutineDispatcher = Dispatchers.Unconfined
    }

    @Test
    fun `exportBackup writes metadata-only archive and importBackup honors conflict strategies`() = runTest {
        val docUri = "content://saf/docs/invoice.pdf"
        val existingDoc = DocumentEntity(
            id = docUri,
            fileName = "invoice.pdf",
            filePath = docUri,
            fileSizeBytes = 2048L,
            modifiedAtMillis = 123456L,
            lastOpenedAtMillis = null,
            mimeType = "application/pdf"
        )
        val documentDao = mockk<DocumentDao>(relaxed = true) {
            coEvery { getAll() } returns listOf(
                DocumentWithTags(
                    document = existingDoc,
                    tags = listOf(TagEntity(id = 1, name = "finance"))
                )
            )
            coEvery { getById(docUri) } returns existingDoc
        }
        val tagDao = mockk<TagDao>(relaxed = true) {
            coEvery { getByNames(listOf("finance")) } returns listOf(TagEntity(id = 1, name = "finance"))
        }
        val documentTagDao = mockk<DocumentTagDao>(relaxed = true)

        val zipBuffer = ByteArrayOutputStream()
        val exportUri = mockk<Uri>()
        val resolver = mockk<ContentResolver> {
            every { openOutputStream(exportUri) } returns zipBuffer
        }
        val context = mockk<Context> {
            every { contentResolver } returns resolver
        }
        val repo = ZipBackupRepository(
            appContext = context,
            documentDao = documentDao,
            tagDao = tagDao,
            documentTagDao = documentTagDao,
            dispatchers = testDispatchers
        )

        val exportedCount = repo.exportBackup(exportUri)
        assertEquals(1, exportedCount)
        val zipBytes = zipBuffer.toByteArray()
        assertTrue(zipBytes.isNotEmpty())

        val importUri = mockk<Uri>()
        every { resolver.openInputStream(importUri) } answers { ByteArrayInputStream(zipBytes) }

        val skipResult = repo.importBackup(importUri, ImportConflictStrategy.SKIP)
        assertEquals(0, skipResult.imported)
        assertEquals(1, skipResult.skipped)

        val renameResult = repo.importBackup(importUri, ImportConflictStrategy.RENAME)
        assertEquals(1, renameResult.imported)
        coVerify(atLeast = 1) { documentTagDao.replaceTags(any(), listOf(1L)) }

        val overwriteResult = repo.importBackup(importUri, ImportConflictStrategy.OVERWRITE)
        assertEquals(1, overwriteResult.imported)
        coVerify { documentDao.upsert(match { it.id == docUri && it.filePath == docUri }) }
    }
}
