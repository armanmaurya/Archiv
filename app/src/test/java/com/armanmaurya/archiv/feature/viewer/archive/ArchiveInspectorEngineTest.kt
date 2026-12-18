package com.armanmaurya.archiv.feature.viewer.archive

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import com.armanmaurya.archiv.core.coroutines.DispatcherProvider
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import net.lingala.zip4j.ZipFile
import net.lingala.zip4j.model.ZipParameters
import net.lingala.zip4j.model.enums.EncryptionMethod
import org.apache.commons.compress.archivers.sevenz.SevenZArchiveEntry
import org.apache.commons.compress.archivers.sevenz.SevenZOutputFile
import org.apache.commons.compress.archivers.tar.TarArchiveEntry
import org.apache.commons.compress.archivers.tar.TarArchiveOutputStream
import org.apache.commons.compress.compressors.gzip.GzipCompressorOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

class ArchiveInspectorEngineTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private val testDispatchers = object : DispatcherProvider {
        override val main: CoroutineDispatcher = Dispatchers.Unconfined
        override val io: CoroutineDispatcher = Dispatchers.Unconfined
        override val default: CoroutineDispatcher = Dispatchers.Unconfined
    }

    private fun createEngineWithFile(sourceFile: File): Pair<ArchiveInspectorEngine, Uri> {
        val cacheDir = tempFolder.newFolder()
        val uri = mockk<Uri>()
        val resolver = mockk<ContentResolver> {
            every { openInputStream(uri) } answers { FileInputStream(sourceFile) }
        }
        val context = mockk<Context> {
            every { this@mockk.cacheDir } returns cacheDir
            every { contentResolver } returns resolver
        }
        return ArchiveInspectorEngine(context, testDispatchers) to uri
    }

    @Test
    fun `inspects encrypted zip with password prompt and extracts entry`() = runTest {
        val srcTxt = tempFolder.newFile("secret.txt").apply { writeText("Hidden Archiv note") }
        val zipFile = File(tempFolder.root, "locked.zip")
        ZipFile(zipFile, "pass123".toCharArray()).use { zf ->
            val params = ZipParameters().apply {
                isEncryptFiles = true
                encryptionMethod = EncryptionMethod.AES
            }
            zf.addFile(srcTxt, params)
        }

        val (engine, uri) = createEngineWithFile(zipFile)

        val needPass = engine.openAndInspect(uri, "locked.zip", password = null)
        assertTrue(needPass is ArchiveInspectionResult.PasswordRequired)
        assertFalse((needPass as ArchiveInspectionResult.PasswordRequired).wrongPassword)

        val wrongPass = engine.openAndInspect(uri, "locked.zip", password = "wrong")
        assertTrue(wrongPass is ArchiveInspectionResult.PasswordRequired)
        assertTrue((wrongPass as ArchiveInspectionResult.PasswordRequired).wrongPassword)

        val unlocked = engine.openAndInspect(uri, "locked.zip", password = "pass123")
        assertTrue(unlocked is ArchiveInspectionResult.Success)
        val entries = (unlocked as ArchiveInspectionResult.Success).entries
        assertEquals(1, entries.size)
        assertEquals("secret.txt", entries[0].path)

        val extracted = engine.extractEntry("secret.txt", "locked.zip", password = "pass123")
        assertEquals("Hidden Archiv note", extracted.readText())
        engine.close()
    }

    @Test
    fun `inspects and extracts entries from tar gz and 7z archives`() = runTest {
        // 1. TAR.GZ
        val tarGzFile = File(tempFolder.root, "bundle.tar.gz")
        val payload = "Hello tar.gz".toByteArray()
        TarArchiveOutputStream(GzipCompressorOutputStream(FileOutputStream(tarGzFile))).use { tar ->
            val entry = TarArchiveEntry("docs/hello.txt").apply { size = payload.size.toLong() }
            tar.putArchiveEntry(entry)
            tar.write(payload)
            tar.closeArchiveEntry()
        }
        val (tarEngine, tarUri) = createEngineWithFile(tarGzFile)
        val tarResult = tarEngine.openAndInspect(tarUri, "bundle.tar.gz") as ArchiveInspectionResult.Success
        assertEquals(ArchiveContainerKind.TAR_GZ, tarResult.kind)
        assertEquals("docs/hello.txt", tarResult.entries.single().path)
        assertEquals("Hello tar.gz", tarEngine.extractEntry("docs/hello.txt", "bundle.tar.gz").readText())
        tarEngine.close()

        // 2. 7Z
        val sevenZFile = File(tempFolder.root, "pack.7z")
        val sevenZData = "Hello 7z".toByteArray()
        SevenZOutputFile(sevenZFile).use { out ->
            val entry = SevenZArchiveEntry().apply {
                name = "inner/note.txt"
                size = sevenZData.size.toLong()
            }
            out.putArchiveEntry(entry)
            out.write(sevenZData)
            out.closeArchiveEntry()
        }
        val (sevenEngine, sevenUri) = createEngineWithFile(sevenZFile)
        val sevenResult = sevenEngine.openAndInspect(sevenUri, "pack.7z") as ArchiveInspectionResult.Success
        assertEquals(ArchiveContainerKind.SEVEN_Z, sevenResult.kind)
        assertEquals("inner/note.txt", sevenResult.entries.single().path)
        assertEquals("Hello 7z", sevenEngine.extractEntry("inner/note.txt", "pack.7z").readText())
        sevenEngine.close()
    }
}
