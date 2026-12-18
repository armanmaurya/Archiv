package com.armanmaurya.archiv.core.format

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import io.mockk.every
import io.mockk.mockk
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

class MimeTypeResolverTest {

    @Test
    fun `DocumentFormat resolves from mime type and extension`() {
        assertEquals(DocumentFormat.PDF, DocumentFormat.fromMimeType("application/pdf"))
        assertEquals(DocumentFormat.IMAGE, DocumentFormat.fromMimeType("image/png"))
        assertEquals(DocumentFormat.IMAGE, DocumentFormat.fromMimeType("image/svg+xml"))
        assertEquals(DocumentFormat.AUDIO, DocumentFormat.fromMimeType("audio/mpeg"))
        assertEquals(DocumentFormat.ARCHIVE, DocumentFormat.fromMimeType("application/zip"))
        assertEquals(DocumentFormat.ARCHIVE, DocumentFormat.fromMimeType("application/x-7z-compressed"))
        assertEquals(DocumentFormat.TEXT, DocumentFormat.fromMimeType("text/markdown; charset=utf-8"))
        assertEquals(DocumentFormat.TEXT, DocumentFormat.fromMimeType("application/json"))
        assertEquals(DocumentFormat.OTHER, DocumentFormat.fromMimeType("application/epub+zip"))

        assertEquals(DocumentFormat.PDF, DocumentFormat.fromExtension(".PDF"))
        assertEquals(DocumentFormat.IMAGE, DocumentFormat.fromExtension("webp"))
        assertEquals(DocumentFormat.IMAGE, DocumentFormat.fromExtension("svg"))
        assertEquals(DocumentFormat.AUDIO, DocumentFormat.fromExtension("flac"))
        assertEquals(DocumentFormat.ARCHIVE, DocumentFormat.fromExtension("7z"))
        assertEquals(DocumentFormat.ARCHIVE, DocumentFormat.fromExtension("tgz"))
        assertEquals(DocumentFormat.TEXT, DocumentFormat.fromExtension("md"))
        assertEquals(DocumentFormat.TEXT, DocumentFormat.fromExtension("tsv"))
        assertEquals(DocumentFormat.OTHER, DocumentFormat.fromExtension("docx"))
        assertEquals(DocumentFormat.ARCHIVE, DocumentFormat.fromExtension("zip"))
    }

    @Test
    fun `MimeTypeResolver resolves mime types and extensions cleanly`() {
        val resolver = mockk<ContentResolver>()
        val context = mockk<Context> {
            every { contentResolver } returns resolver
        }
        val mimeResolver = MimeTypeResolver(context)

        assertEquals("application/pdf", mimeResolver.resolveMimeType(File("report.pdf")))
        assertEquals("image/svg+xml", mimeResolver.resolveMimeTypeFromFileName("logo.svg"))
        assertEquals("audio/mpeg", mimeResolver.resolveMimeTypeFromFileName("song.mp3"))
        assertEquals("text/markdown", mimeResolver.resolveMimeTypeFromFileName("notes.md"))
        assertEquals("image/jpeg", mimeResolver.resolveMimeTypeFromFileName("scan.jpeg"))
        assertEquals(
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
            mimeResolver.resolveMimeTypeFromFileName("letter.docx")
        )
        assertEquals("application/octet-stream", mimeResolver.resolveMimeTypeFromFileName("noextension"))

        val uri = mockk<Uri> {
            every { lastPathSegment } returns "fallback.txt"
        }
        every { resolver.getType(uri) } returns "application/octet-stream"
        assertEquals("text/plain", mimeResolver.resolveMimeType(uri))
        assertEquals(DocumentFormat.TEXT, mimeResolver.resolveFormat(uri))
        assertEquals("md", mimeResolver.extensionForMimeType("text/markdown"))
    }
}
