package com.armanmaurya.archiv.core.storage

import android.content.Context
import androidx.documentfile.provider.DocumentFile
import io.mockk.every
import io.mockk.mockk
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class AppStorageManagerTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private fun createStorage(): AppStorageManager {
        val context = mockk<Context>(relaxed = true)
        return AppStorageManager(context)
    }

    @Test
    fun `buildUniqueSafName avoids collisions case-insensitively`() {
        val storage = createStorage()
        val existing1 = mockk<DocumentFile> { every { name } returns "Invoice.pdf" }
        val existing2 = mockk<DocumentFile> { every { name } returns "invoice_1.pdf" }
        val folder = mockk<DocumentFile> {
            every { listFiles() } returns arrayOf(existing1, existing2)
        }

        assertEquals("invoice_2.pdf", storage.buildUniqueSafName(folder, "invoice.pdf"))
        assertEquals("notes.md", storage.buildUniqueSafName(folder, "notes.md"))
    }

    @Test(expected = StorageFolderNotSetException::class)
    fun `writeBytesToSafFolder throws when no folder is selected`() {
        val storage = createStorage()
        storage.writeBytesToSafFolder(
            treeUriString = null,
            bytes = byteArrayOf(1, 2, 3),
            desiredName = "scan.pdf",
            mimeType = "application/pdf"
        )
    }

    @Test
    fun `resolveLegacyFile returns existing files and ignores non-file URIs`() {
        val storage = createStorage()
        val file = File(tempFolder.root, "legacy.pdf").apply { writeBytes(byteArrayOf(1)) }

        assertNotNull(storage.resolveLegacyFile(file.absolutePath))
        assertNotNull(storage.resolveLegacyFile("file://${file.absolutePath}"))
        assertNull(storage.resolveLegacyFile("content://com.example.provider/doc/1"))
        assertNull(storage.resolveLegacyFile("/does/not/exist.pdf"))
    }

    @Test
    fun `deleteSafDocument deletes legacy file paths cleanly`() {
        val storage = createStorage()
        val file = File(tempFolder.root, "remove_me.pdf").apply { writeBytes(byteArrayOf(1, 2)) }
        val uri = mockk<android.net.Uri> {
            every { scheme } returns "file"
            every { this@mockk.toString() } returns file.absolutePath
        }

        assertTrue(storage.deleteSafDocument(uri))
        assertFalse(file.exists())
    }

    @Test
    fun `ensureExtension preserves matching case-insensitive suffix`() {
        val storage = createStorage()

        assertEquals("Report.PDF", storage.ensureExtension("Report.PDF", "pdf"))
        assertEquals("Report.pdf", storage.ensureExtension("Report", "pdf"))
    }
}
