package com.armanmaurya.archiv.feature.viewer.image

import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.armanmaurya.archiv.core.coroutines.DispatcherProvider
import com.armanmaurya.archiv.core.storage.AppStorageManager
import com.armanmaurya.archiv.domain.repository.DocumentLibraryRepository
import com.armanmaurya.archiv.domain.repository.HistoryRepository
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class ImageViewerViewModel(
    private val documentRepository: DocumentLibraryRepository,
    private val historyRepository: HistoryRepository,
    private val storageManager: AppStorageManager,
    private val dispatchers: DispatcherProvider
) : ViewModel() {

    var isTopBarVisible by mutableStateOf(true)
        private set
    var manualBrightness by mutableFloatStateOf(0.5f)
        private set
    var isAutoBrightness by mutableStateOf(true)
        private set
    var isInteractingWithSlider by mutableStateOf(false)
        private set

    var isExternalDocument by mutableStateOf(false)
        private set
    var isAlreadySaved by mutableStateOf(false)
        private set
    var isSaving by mutableStateOf(false)
        private set

    private var initializedUri: Uri? = null

    fun initialize(uri: Uri, isExternal: Boolean) {
        if (initializedUri == uri) return
        initializedUri = uri
        isExternalDocument = isExternal
        if (!isExternal) return

        viewModelScope.launch(dispatchers.io) {
            val displayName = storageManager.getUriDisplayName(uri) ?: return@launch
            val fileSize = storageManager.getUriFileSize(uri)
            val saved = documentRepository.isDocumentSaved(displayName, fileSize)
            withContext(dispatchers.main) {
                isAlreadySaved = saved
            }

            val finalUri = documentRepository.saveExternalToDownloadsIfNeeded(uri)
            runCatching {
                historyRepository.logExternalAccess(
                    externalUri = finalUri.toString(),
                    displayName = displayName,
                    fileSizeBytes = fileSize
                )
            }
        }
    }

    fun toggleTopBar() {
        isTopBarVisible = !isTopBarVisible
    }

    fun updateBrightness(brightness: Float) {
        manualBrightness = brightness
        isAutoBrightness = false
        isInteractingWithSlider = true
    }

    fun toggleAutoBrightness(auto: Boolean) {
        isAutoBrightness = auto
    }

    fun updateSliderInteraction(interacting: Boolean) {
        isInteractingWithSlider = interacting
    }

    fun saveExternalDocument(uri: Uri, onComplete: () -> Unit) {
        if (isSaving || isAlreadySaved) return
        viewModelScope.launch {
            isSaving = true
            try {
                documentRepository.importDocument(uri)
                isAlreadySaved = true
                onComplete()
            } catch (_: Exception) {
                // Keep UI responsive
            } finally {
                isSaving = false
            }
        }
    }
}
