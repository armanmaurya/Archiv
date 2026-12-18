package com.armanmaurya.archiv.feature.scanner

import android.graphics.PointF
import android.net.Uri
import com.armanmaurya.archiv.MainDispatcherRule
import com.armanmaurya.archiv.bitmap.FilterMode
import com.armanmaurya.archiv.domain.repository.DocumentLibraryRepository
import com.armanmaurya.archiv.feature.scanner.pdf.ScannedPdfGenerator
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import java.io.File

class ScannerViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private fun createViewModel(
        pdfGenerator: ScannedPdfGenerator = mockk(relaxed = true),
        documentRepository: DocumentLibraryRepository = mockk(relaxed = true)
    ) = ScannerViewModel(pdfGenerator, documentRepository)

    @Test
    fun `page list mutations add reorder update and remove pages`() {
        val uri1 = mockk<Uri>()
        val uri2 = mockk<Uri>()
        val bounds = List(4) { mockk<PointF>() }
        val viewModel = createViewModel()

        viewModel.addPage(uri1, bounds)
        viewModel.addPage(uri2, null)
        assertEquals(2, viewModel.pages.size)
        assertEquals(bounds, viewModel.pages[0].cropBounds)
        assertEquals(4, viewModel.pages[1].cropBounds.size)

        viewModel.updateRotation(uri1, 2)
        viewModel.updateFilter(uri2, FilterMode.BW)
        assertEquals(2, viewModel.pages[0].rotation)
        assertEquals(FilterMode.BW, viewModel.pages[1].filter)

        viewModel.reorderPages(0, 1)
        assertEquals(uri2, viewModel.pages[0].uri)
        assertEquals(uri1, viewModel.pages[1].uri)

        viewModel.removePage(0)
        assertEquals(1, viewModel.pages.size)
        assertEquals(uri1, viewModel.pages[0].uri)

        viewModel.clearPages()
        assertEquals(0, viewModel.pages.size)
    }

    @Test
    fun `savePagesAsPdf sets error when no pages exist`() {
        val viewModel = createViewModel()

        viewModel.savePagesAsPdf()

        assertEquals("Capture at least one page before saving.", viewModel.saveErrorMessage)
        viewModel.dismissSaveError()
        assertNull(viewModel.saveErrorMessage)
    }

    @Test
    fun `savePagesAsPdf generates pdf, saves to repository, and clears pages`() = runTest {
        val uri = mockk<Uri>()
        val generator = mockk<ScannedPdfGenerator> {
            coEvery { generatePdf(any()) } returns byteArrayOf(1, 2, 3)
        }
        val savedUri = mockk<Uri>(relaxed = true)
        every { savedUri.toString() } returns "content://saf/docs/scan_1.pdf"
        val repo = mockk<DocumentLibraryRepository> {
            coEvery { savePdf(byteArrayOf(1, 2, 3)) } returns savedUri
        }
        val viewModel = createViewModel(generator, repo)
        viewModel.addPage(uri)

        viewModel.savePagesAsPdf()

        coVerify { generator.generatePdf(any()) }
        coVerify { repo.savePdf(byteArrayOf(1, 2, 3)) }
        assertEquals("content://saf/docs/scan_1.pdf", viewModel.pendingSavedDocumentId)
        assertEquals(0, viewModel.pages.size)
    }
}
