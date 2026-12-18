package com.armanmaurya.archiv.feature.scanner

import android.graphics.PointF
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.armanmaurya.archiv.bitmap.FilterMode
import com.armanmaurya.archiv.bitmap.fullImageBounds
import com.armanmaurya.archiv.domain.repository.DocumentLibraryRepository
import com.armanmaurya.archiv.feature.scanner.pdf.ScannedPdfGenerator
import kotlinx.coroutines.launch
import java.io.IOException

data class PageState(
    val uri: Uri,
    val cropBounds: List<PointF>,
    val rotation: Int,
    val filter: Int
)

enum class Mode {
    DEFAULT,
    CROP,
    FILTER
}

class ScannerViewModel(
    private val pdfGenerator: ScannedPdfGenerator,
    private val documentRepository: DocumentLibraryRepository
) : ViewModel() {

    var pages by mutableStateOf<List<PageState>>(emptyList())
        private set
    var isSavingPdf by mutableStateOf(false)
        private set
    var saveErrorMessage by mutableStateOf<String?>(null)
        private set
    var pendingSavedDocumentId by mutableStateOf<String?>(null)
        private set

    fun addPage(
        uri: Uri,
        detectedBounds: List<PointF>? = null
    ) {
        val bounds = if (detectedBounds != null && detectedBounds.size == 4) {
            detectedBounds
        } else {
            fullImageBounds()
        }

        pages = pages + PageState(
            uri = uri,
            cropBounds = bounds,
            rotation = 0,
            filter = FilterMode.NONE
        )
    }

    fun removePage(index: Int) {
        if (index !in pages.indices) return
        pages = pages.toMutableList().also { it.removeAt(index) }
    }

    fun reorderPages(fromIndex: Int, toIndex: Int) {
        if (fromIndex !in pages.indices || toIndex !in pages.indices) return

        val list = pages.toMutableList()
        val item = list.removeAt(fromIndex)
        list.add(toIndex, item)
        pages = list
    }

    fun updateCrop(uri: Uri, cropBounds: List<PointF>) {
        pages = pages.map {
            if (it.uri == uri) it.copy(cropBounds = cropBounds)
            else it
        }
    }

    fun updateRotation(uri: Uri, rotation: Int) {
        pages = pages.map {
            if (it.uri == uri) it.copy(rotation = rotation)
            else it
        }
    }

    fun updateFilter(uri: Uri, filter: Int) {
        pages = pages.map {
            if (it.uri == uri) it.copy(filter = filter)
            else it
        }
    }

    fun clearPages() {
        pages = emptyList()
    }

    fun dismissSaveError() {
        saveErrorMessage = null
    }

    fun consumeSavedDocumentEvent() {
        pendingSavedDocumentId = null
    }

    fun savePagesAsPdf() {
        val pagesToSave = pages
        if (pagesToSave.isEmpty()) {
            saveErrorMessage = "Capture at least one page before saving."
            return
        }
        if (isSavingPdf) return

        isSavingPdf = true
        saveErrorMessage = null
        viewModelScope.launch {
            try {
                val pdfBytes = pdfGenerator.generatePdf(pagesToSave)
                val savedUri = documentRepository.savePdf(pdfBytes)
                pendingSavedDocumentId = savedUri.toString()
                clearPages()
            } catch (error: IOException) {
                saveErrorMessage = error.message ?: "Failed to save PDF."
            } catch (error: SecurityException) {
                saveErrorMessage = error.message ?: "Permission denied while saving PDF."
            } finally {
                isSavingPdf = false
            }
        }
    }
}
