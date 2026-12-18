package com.armanmaurya.archiv.feature.viewer.archive

import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.net.toUri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.armanmaurya.archiv.core.coroutines.DispatcherProvider
import com.armanmaurya.archiv.core.format.MimeTypeResolver
import com.armanmaurya.archiv.core.storage.AppStorageManager
import com.armanmaurya.archiv.domain.repository.DocumentLibraryRepository
import com.armanmaurya.archiv.domain.repository.HistoryRepository
import kotlinx.coroutines.launch
import java.io.File

data class ArchivePreviewTarget(
    val uri: Uri,
    val title: String
)

class ArchiveViewerViewModel(
    private val engine: ArchiveInspectorEngine,
    private val documentRepository: DocumentLibraryRepository,
    private val historyRepository: HistoryRepository,
    private val storageManager: AppStorageManager,
    private val mimeTypeResolver: MimeTypeResolver,
    private val dispatchers: DispatcherProvider
) : ViewModel() {

    var isLoading by mutableStateOf(true)
        private set
    var isError by mutableStateOf(false)
        private set
    var errorMessage by mutableStateOf<String?>(null)
        private set
    var infoMessage by mutableStateOf<String?>(null)
        private set

    var containerKind by mutableStateOf<ArchiveContainerKind?>(null)
        private set
    var totalFilesCount by mutableIntStateOf(0)
        private set
    var totalUncompressedBytes by mutableLongStateOf(0L)
        private set

    var currentPath by mutableStateOf("")
        private set
    var visibleNodes by mutableStateOf<List<ArchiveBrowserNode>>(emptyList())
        private set

    var isSearchActive by mutableStateOf(false)
        private set
    var searchQuery by mutableStateOf("")
        private set

    var isPasswordPromptVisible by mutableStateOf(false)
        private set
    var wrongPasswordError by mutableStateOf(false)
        private set

    var isExtracting by mutableStateOf(false)
        private set
    var previewTarget by mutableStateOf<ArchivePreviewTarget?>(null)
        private set

    var isExternalDocument by mutableStateOf(false)
        private set
    var isAlreadySaved by mutableStateOf(false)
        private set
    var isSaving by mutableStateOf(false)
        private set

    private var loadedUri: Uri? = null
    private var archiveFileName: String = ""
    private var activePassword: String? = null
    private var allEntries: List<ArchiveEntryInfo> = emptyList()

    fun load(uri: Uri, title: String, isExternal: Boolean) {
        if (loadedUri == uri) return
        loadedUri = uri
        archiveFileName = title
        isExternalDocument = isExternal
        inspectArchive(password = null)

        if (isExternal) {
            viewModelScope.launch(dispatchers.io) {
                val displayName = storageManager.getUriDisplayName(uri) ?: title
                val fileSize = storageManager.getUriFileSize(uri)
                isAlreadySaved = documentRepository.isDocumentSaved(displayName, fileSize)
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
    }

    fun submitPassword(password: String) {
        activePassword = password
        inspectArchive(password)
    }

    fun dismissPasswordPrompt() {
        isPasswordPromptVisible = false
        if (allEntries.isEmpty()) {
            isError = true
            errorMessage = "Password required to inspect this archive."
        }
    }

    private fun inspectArchive(password: String?) {
        val uri = loadedUri ?: return
        viewModelScope.launch {
            isLoading = true
            isError = false
            errorMessage = null
            try {
                when (val result = engine.openAndInspect(uri, archiveFileName, password)) {
                    is ArchiveInspectionResult.Success -> {
                        isPasswordPromptVisible = false
                        wrongPasswordError = false
                        containerKind = result.kind
                        allEntries = result.entries
                        val fileEntries = result.entries.filter { !it.isDirectory }
                        totalFilesCount = fileEntries.size
                        totalUncompressedBytes = fileEntries.sumOf { it.sizeBytes }
                        refreshVisibleNodes()
                    }
                    is ArchiveInspectionResult.PasswordRequired -> {
                        containerKind = result.kind
                        isPasswordPromptVisible = true
                        wrongPasswordError = result.wrongPassword
                    }
                }
            } catch (e: Exception) {
                isError = true
                errorMessage = e.message ?: "Unable to read archive."
            } finally {
                isLoading = false
            }
        }
    }

    fun navigateInto(path: String) {
        currentPath = path
        refreshVisibleNodes()
    }

    fun navigateToBreadcrumb(path: String) {
        currentPath = path
        refreshVisibleNodes()
    }

    fun navigateUp(): Boolean {
        if (previewTarget != null) {
            previewTarget = null
            return true
        }
        if (currentPath.isEmpty()) return false
        currentPath = currentPath.substringBeforeLast('/', "")
        refreshVisibleNodes()
        return true
    }

    fun openSearch() {
        isSearchActive = true
    }

    fun closeSearch() {
        isSearchActive = false
        searchQuery = ""
        refreshVisibleNodes()
    }

    fun onSearchQueryChanged(query: String) {
        searchQuery = query
        refreshVisibleNodes()
    }

    fun previewEntry(node: ArchiveBrowserNode) {
        if (node.isDirectory || isExtracting) return
        viewModelScope.launch {
            isExtracting = true
            try {
                val extracted: File = engine.extractEntry(
                    entryPath = node.fullPath,
                    fileName = archiveFileName,
                    password = activePassword
                )
                previewTarget = ArchivePreviewTarget(
                    uri = extracted.toUri(),
                    title = node.name
                )
            } catch (e: Exception) {
                infoMessage = e.message ?: "Unable to open ${node.name}."
            } finally {
                isExtracting = false
            }
        }
    }

    fun closePreview() {
        previewTarget = null
    }

    fun importEntryToArchiv(node: ArchiveBrowserNode) {
        if (node.isDirectory || isExtracting) return
        viewModelScope.launch {
            isExtracting = true
            try {
                val extracted = engine.extractEntry(
                    entryPath = node.fullPath,
                    fileName = archiveFileName,
                    password = activePassword
                )
                documentRepository.importDocument(extracted.toUri())
                infoMessage = "Imported ${node.name} to Archiv."
            } catch (e: Exception) {
                infoMessage = e.message ?: "Unable to import ${node.name}."
            } finally {
                isExtracting = false
            }
        }
    }

    fun extractForShare(node: ArchiveBrowserNode, onReady: (Uri, String) -> Unit) {
        if (node.isDirectory || isExtracting) return
        viewModelScope.launch {
            isExtracting = true
            try {
                val extracted = engine.extractEntry(
                    entryPath = node.fullPath,
                    fileName = archiveFileName,
                    password = activePassword
                )
                val mime = mimeTypeResolver.resolveMimeType(extracted)
                onReady(extracted.toUri(), mime)
            } catch (e: Exception) {
                infoMessage = e.message ?: "Unable to extract ${node.name}."
            } finally {
                isExtracting = false
            }
        }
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

    fun consumeInfoMessage() {
        infoMessage = null
    }

    private fun refreshVisibleNodes() {
        visibleNodes = ArchiveTreeHelper.listChildren(
            entries = allEntries,
            currentPath = currentPath,
            query = searchQuery
        )
    }

    override fun onCleared() {
        super.onCleared()
        engine.close()
    }
}
