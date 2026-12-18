package com.armanmaurya.archiv.data.repository

import android.content.Context
import android.net.Uri
import com.armanmaurya.archiv.core.coroutines.DispatcherProvider
import com.armanmaurya.archiv.core.format.MimeTypeResolver
import com.armanmaurya.archiv.core.storage.AppStorageManager
import com.armanmaurya.archiv.core.storage.DownloadsExporter
import com.armanmaurya.archiv.core.storage.SafSavedFile
import com.armanmaurya.archiv.data.local.dao.DocumentDao
import com.armanmaurya.archiv.data.local.dao.DocumentTagDao
import com.armanmaurya.archiv.data.local.dao.TagDao
import com.armanmaurya.archiv.data.local.entities.DocumentEntity
import com.armanmaurya.archiv.domain.repository.SettingsRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class RoomDocumentLibraryRepositoryTest {

    private val testDispatchers = object : DispatcherProvider {
        override val main: CoroutineDispatcher = Dispatchers.Unconfined
        override val io: CoroutineDispatcher = Dispatchers.Unconfined
        override val default: CoroutineDispatcher = Dispatchers.Unconfined
    }

    @Test
    fun `savePdf writes to SAF folder and indexes URI in Room`() = runTest {
        val savedUri = mockk<Uri> {
            every { this@mockk.toString() } returns "content://saf/tree/docs/contract.pdf"
            every { scheme } returns "content"
        }
        val storageManager = mockk<AppStorageManager>(relaxed = true) {
            every { ensureExtension("contract", "pdf") } returns "contract.pdf"
            every {
                writeBytesToSafFolder(
                    treeUriString = "content://saf/tree/docs",
                    bytes = byteArrayOf(1, 2, 3),
                    desiredName = "contract.pdf",
                    mimeType = "application/pdf"
                )
            } returns SafSavedFile(
                uri = savedUri,
                displayName = "contract.pdf",
                sizeBytes = 3L,
                lastModifiedMillis = 1234L,
                mimeType = "application/pdf"
            )
        }
        val settingsRepo = mockk<SettingsRepository> {
            every { storageFolderUri } returns flowOf("content://saf/tree/docs")
        }
        val documentDao = mockk<DocumentDao>(relaxed = true)
        val tagDao = mockk<TagDao>(relaxed = true)
        val documentTagDao = mockk<DocumentTagDao>(relaxed = true)

        val repo = RoomDocumentLibraryRepository(
            documentDao = documentDao,
            tagDao = tagDao,
            documentTagDao = documentTagDao,
            storageManager = storageManager,
            downloadsExporter = mockk<DownloadsExporter>(relaxed = true),
            mimeTypeResolver = mockk<MimeTypeResolver>(relaxed = true),
            settingsRepository = settingsRepo,
            dispatchers = testDispatchers
        )

        val result = repo.savePdf(byteArrayOf(1, 2, 3), "contract")
        assertEquals(savedUri, result)
        coVerify {
            documentDao.upsert(
                match {
                    it.id == "content://saf/tree/docs/contract.pdf" &&
                        it.filePath == "content://saf/tree/docs/contract.pdf" &&
                        it.fileName == "contract.pdf" &&
                        it.mimeType == "application/pdf"
                }
            )
        }
    }

    @Test
    fun `importDocument links content URI with persistable permission without copying`() = runTest {
        val uri = mockk<Uri> {
            every { this@mockk.toString() } returns "content://downloads/notes.md"
            every { scheme } returns "content"
        }
        val storageManager = mockk<AppStorageManager>(relaxed = true) {
            every { resolveTreeFolder("content://saf/tree/docs") } returns mockk(relaxed = true)
            every { getUriDisplayName(uri) } returns "notes.md"
            every { resolveImportedFileName("notes.md", any()) } returns "notes.md"
            every { getUriFileSize(uri) } returns 512L
            every { getUriLastModified(uri) } returns 9999L
        }
        val mimeResolver = mockk<MimeTypeResolver>(relaxed = true) {
            every { resolveMimeType(uri, "notes.md") } returns "text/markdown"
            every { extensionForMimeType("text/markdown", "") } returns "md"
        }
        val settingsRepo = mockk<SettingsRepository> {
            every { storageFolderUri } returns flowOf("content://saf/tree/docs")
        }
        val documentDao = mockk<DocumentDao>(relaxed = true)
        val repo = RoomDocumentLibraryRepository(
            documentDao = documentDao,
            tagDao = mockk(relaxed = true),
            documentTagDao = mockk(relaxed = true),
            storageManager = storageManager,
            downloadsExporter = mockk(relaxed = true),
            mimeTypeResolver = mimeResolver,
            settingsRepository = settingsRepo,
            dispatchers = testDispatchers
        )

        repo.importDocument(uri)

        verify { storageManager.takePersistablePermissions(uri, write = true) }
        coVerify {
            documentDao.upsert(
                match {
                    it.id == "content://downloads/notes.md" &&
                        it.filePath == "content://downloads/notes.md" &&
                        it.fileName == "notes.md" &&
                        it.mimeType == "text/markdown" &&
                        it.fileSizeBytes == 512L
                }
            )
        }
    }

    @Test
    fun `renameDocument and deleteDocument operate on SAF URI and update Room`() = runTest {
        val oldId = "content://saf/docs/old.pdf"
        val newId = "content://saf/docs/new.pdf"
        val oldUri = mockk<Uri> {
            every { this@mockk.toString() } returns oldId
            every { scheme } returns "content"
        }
        val newUri = mockk<Uri> {
            every { this@mockk.toString() } returns newId
            every { scheme } returns "content"
        }
        val storageManager = mockk<AppStorageManager>(relaxed = true) {
            every { ensureExtension("new", "pdf") } returns "new.pdf"
            every { renameSafDocument(any(), "new.pdf") } returns newUri
            every { getUriFileSize(newUri) } returns 1024L
            every { getUriLastModified(newUri) } returns 5555L
            every { deleteSafDocument(any()) } returns true
        }
        val documentDao = mockk<DocumentDao>(relaxed = true) {
            coEvery { getById(oldId) } returns DocumentEntity(
                id = oldId,
                fileName = "old.pdf",
                filePath = oldId,
                fileSizeBytes = 1024L,
                modifiedAtMillis = 1000L,
                lastOpenedAtMillis = 2000L,
                mimeType = "application/pdf"
            )
        }
        val tagDao = mockk<TagDao>(relaxed = true)
        val documentTagDao = mockk<DocumentTagDao>(relaxed = true)
        val repo = RoomDocumentLibraryRepository(
            documentDao = documentDao,
            tagDao = tagDao,
            documentTagDao = documentTagDao,
            storageManager = storageManager,
            downloadsExporter = mockk(relaxed = true),
            mimeTypeResolver = mockk(relaxed = true),
            settingsRepository = mockk(relaxed = true),
            dispatchers = testDispatchers
        )

        // Ensure Uri.parse returns our mocks cleanly via repository spy
        val spyRepo = io.mockk.spyk(repo)
        every { spyRepo.resolveDocumentUri(oldId) } returns oldUri
        every { spyRepo.resolveDocumentUri(newId) } returns newUri

        val renamed = spyRepo.renameDocument(oldId, "new")
        assertEquals(newUri, renamed)
        coVerify { documentTagDao.updateDocumentId(oldId, newId) }
        coVerify { documentDao.deleteById(oldId) }

        spyRepo.deleteDocument(newId)
        verify { storageManager.deleteSafDocument(newUri) }
        coVerify { documentDao.deleteById(newId) }
        coVerify { tagDao.deleteOrphanedTags() }
    }

    @Test
    fun `syncStorageFolder adds new files, updates modified metadata, and cleans up deleted entries`() = runTest {
        val addedUri = mockk<Uri>(relaxed = true) { every { this@mockk.toString() } returns "content://saf/docs/added.md" }
        val modUri = mockk<Uri>(relaxed = true) { every { this@mockk.toString() } returns "content://saf/docs/mod.pdf" }
        val deletedUri = mockk<Uri>(relaxed = true) { every { this@mockk.toString() } returns "content://saf/docs/gone.txt" }

        val addedDocFile = mockk<androidx.documentfile.provider.DocumentFile> {
            every { isFile } returns true
            every { uri } returns addedUri
            every { name } returns "added.md"
            every { length() } returns 321L
            every { lastModified() } returns 3000L
            every { type } returns "text/markdown"
        }
        val modifiedDocFile = mockk<androidx.documentfile.provider.DocumentFile> {
            every { isFile } returns true
            every { uri } returns modUri
            every { name } returns "mod.pdf"
            every { length() } returns 2048L
            every { lastModified() } returns 4000L
            every { type } returns "application/pdf"
        }
        val folder = mockk<androidx.documentfile.provider.DocumentFile> {
            every { listFiles() } returns arrayOf(addedDocFile, modifiedDocFile)
        }
        val storageManager = mockk<AppStorageManager>(relaxed = true) {
            every { resolveTreeFolder("content://saf/tree/docs") } returns folder
            every { isUriAccessible(deletedUri) } returns false
        }
        val existingModified = DocumentEntity(
            id = "content://saf/docs/mod.pdf",
            fileName = "mod.pdf",
            filePath = "content://saf/docs/mod.pdf",
            fileSizeBytes = 1024L,
            modifiedAtMillis = 1000L,
            lastOpenedAtMillis = 999L,
            mimeType = "application/pdf"
        )
        val existingDeleted = DocumentEntity(
            id = "content://saf/docs/gone.txt",
            fileName = "gone.txt",
            filePath = "content://saf/docs/gone.txt",
            fileSizeBytes = 64L,
            modifiedAtMillis = 500L,
            lastOpenedAtMillis = null,
            mimeType = "text/plain"
        )
        val existingLegacy = DocumentEntity(
            id = "legacy_scan.pdf",
            fileName = "legacy_scan.pdf",
            filePath = "/data/legacy/legacy_scan.pdf",
            fileSizeBytes = 512L,
            modifiedAtMillis = 400L,
            lastOpenedAtMillis = null,
            mimeType = "application/pdf"
        )
        val documentDao = mockk<DocumentDao>(relaxed = true) {
            coEvery { getAll() } returns listOf(
                com.armanmaurya.archiv.data.local.relations.DocumentWithTags(existingModified, emptyList()),
                com.armanmaurya.archiv.data.local.relations.DocumentWithTags(existingDeleted, emptyList()),
                com.armanmaurya.archiv.data.local.relations.DocumentWithTags(existingLegacy, emptyList())
            )
        }
        val tagDao = mockk<TagDao>(relaxed = true)
        val settingsRepo = mockk<SettingsRepository> {
            every { storageFolderUri } returns flowOf("content://saf/tree/docs")
        }
        val repo = io.mockk.spyk(
            RoomDocumentLibraryRepository(
                documentDao = documentDao,
                tagDao = tagDao,
                documentTagDao = mockk(relaxed = true),
                storageManager = storageManager,
                downloadsExporter = mockk(relaxed = true),
                mimeTypeResolver = mockk(relaxed = true),
                settingsRepository = settingsRepo,
                dispatchers = testDispatchers
            )
        )
        every { repo.resolveDocumentUri("content://saf/docs/gone.txt") } returns deletedUri

        repo.syncStorageFolder()

        coVerify {
            documentDao.upsert(
                match { it.id == "content://saf/docs/added.md" && it.fileSizeBytes == 321L && it.mimeType == "text/markdown" }
            )
        }
        coVerify {
            documentDao.upsert(
                match {
                    it.id == "content://saf/docs/mod.pdf" &&
                        it.fileSizeBytes == 2048L &&
                        it.modifiedAtMillis == 4000L &&
                        it.lastOpenedAtMillis == 999L
                }
            )
        }
        coVerify { documentDao.deleteById("content://saf/docs/gone.txt") }
        coVerify(exactly = 0) { documentDao.deleteById("legacy_scan.pdf") }
        coVerify { tagDao.deleteOrphanedTags() }
    }
}
