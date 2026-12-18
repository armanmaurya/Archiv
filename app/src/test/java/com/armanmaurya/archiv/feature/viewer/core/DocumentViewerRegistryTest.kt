package com.armanmaurya.archiv.feature.viewer.core

import android.net.Uri
import com.armanmaurya.archiv.core.format.DocumentFormat
import com.armanmaurya.archiv.feature.viewer.archive.ArchiveViewerPlugin
import com.armanmaurya.archiv.feature.viewer.audio.AudioViewerPlugin
import com.armanmaurya.archiv.feature.viewer.csv.CsvTableViewerPlugin
import com.armanmaurya.archiv.feature.viewer.image.ImageViewerPlugin
import com.armanmaurya.archiv.feature.viewer.markdown.MarkdownViewerPlugin
import com.armanmaurya.archiv.feature.viewer.pdf.PdfViewerPlugin
import com.armanmaurya.archiv.feature.viewer.text.TextViewerPlugin
import io.mockk.mockk
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DocumentViewerRegistryTest {

    @Test
    fun `registry resolves specific plugins for PDF, Image, SVG, Markdown, CSV, Text, Audio and null for OTHER`() {
        val registry = DocumentViewerRegistry(
            listOf(
                PdfViewerPlugin(),
                ImageViewerPlugin(),
                MarkdownViewerPlugin(),
                CsvTableViewerPlugin(),
                TextViewerPlugin(),
                AudioViewerPlugin(),
                ArchiveViewerPlugin()
            )
        )
        val uri = mockk<Uri>()

        assertTrue(registry.resolve(ViewerRequest(uri, "doc.pdf", "application/pdf", DocumentFormat.PDF, false)) is PdfViewerPlugin)
        assertTrue(registry.resolve(ViewerRequest(uri, "photo.jpg", "image/jpeg", DocumentFormat.IMAGE, false)) is ImageViewerPlugin)
        assertTrue(registry.resolve(ViewerRequest(uri, "icon.svg", "image/svg+xml", DocumentFormat.IMAGE, false)) is ImageViewerPlugin)
        assertTrue(registry.resolve(ViewerRequest(uri, "notes.md", "text/markdown", DocumentFormat.TEXT, false)) is MarkdownViewerPlugin)
        assertTrue(registry.resolve(ViewerRequest(uri, "data.csv", "text/csv", DocumentFormat.TEXT, false)) is CsvTableViewerPlugin)
        assertTrue(registry.resolve(ViewerRequest(uri, "log.txt", "text/plain", DocumentFormat.TEXT, false)) is TextViewerPlugin)
        assertTrue(registry.resolve(ViewerRequest(uri, "track.mp3", "audio/mpeg", DocumentFormat.AUDIO, false)) is AudioViewerPlugin)
        assertTrue(registry.resolve(ViewerRequest(uri, "pack.7z", "application/x-7z-compressed", DocumentFormat.ARCHIVE, false)) is ArchiveViewerPlugin)
        assertNull(
            registry.resolve(
                ViewerRequest(uri, "report.docx", "application/vnd.openxmlformats-officedocument.wordprocessingml.document", DocumentFormat.OTHER, false)
            )
        )
    }
}
