package com.armanmaurya.archiv.feature.documents

import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.net.toUri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.armanmaurya.archiv.core.coroutines.DispatcherProvider
import com.armanmaurya.archiv.domain.model.DocumentSort
import com.armanmaurya.archiv.domain.repository.DocumentLibraryRepository
import com.armanmaurya.archiv.domain.repository.HistoryRepository
import com.armanmaurya.archiv.domain.repository.SettingsRepository
import com.armanmaurya.archiv.domain.repository.TagRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException

class DocumentViewModel(
    private val documentRepository: DocumentLibraryRepository,
    private val tagRepository: TagRepository,
    private val historyRepository: HistoryRepository,
    private val settingsRepository: SettingsRepository,
    private val dispatchers: DispatcherProvider
) : ViewModel() {

    var isLoading by mutableStateOf(false)
        private set
    var errorMessage by mutableStateOf<String?>(null)
        private set
    var infoMessage by mutableStateOf<String?>(null)
        private set

    val isDocumentListGridView = settingsRepository.documentListGridView
        .map<Boolean, Boolean?> { it }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = null
        )

    val storageFolderUri: StateFlow<String?> = settingsRepository.storageFolderUri
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = null
        )

    val hasStorageFolder: StateFlow<Boolean?> = settingsRepository.storageFolderUri
        .map<String?, Boolean?> { !it.isNullOrBlank() }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = null
        )

    fun setStorageFolderUri(uri: String) {
        viewModelScope.launch {
            settingsRepository.setStorageFolderUri(uri)
        }
    }

    fun syncStorageFolder() {
        if (hasStorageFolder.value != true) return
        viewModelScope.launch(dispatchers.io) {
            runCatching { documentRepository.syncStorageFolder() }
        }
    }

    private val searchQuery = MutableStateFlow("")
    val searchQueryState: StateFlow<String> = searchQuery.asStateFlow()

    private val isSearchExpanded = MutableStateFlow(false)
    val isSearchExpandedState: StateFlow<Boolean> = isSearchExpanded.asStateFlow()

    val sortOptionState: StateFlow<DocumentSort> = settingsRepository.documentSort
        .map {
            try {
                DocumentSort.valueOf(it)
            } catch (_: Exception) {
                DocumentSort.RECENT
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = DocumentSort.RECENT
        )

    @OptIn(ExperimentalCoroutinesApi::class)
    val sortAscendingState: StateFlow<Boolean> = combine(
        sortOptionState,
        settingsRepository.documentSortAscending
            .map<Boolean, Boolean?> { it }
            .catch { emit(null) }
    ) { sort, persisted ->
        persisted ?: (sort == DocumentSort.NAME_ASC)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = false
    )

    private val selectedTags = MutableStateFlow<List<String>>(emptyList())
    val selectedTagsState: StateFlow<List<String>> = selectedTags.asStateFlow()

    val availableTags = tagRepository.observeTagNames()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    @OptIn(ExperimentalCoroutinesApi::class)
    val documents = searchQuery
        .combine(sortOptionState) { query, sort -> query to sort }
        .combine(selectedTags) { (query, sort), tags -> Triple(query, sort, tags) }
        .flatMapLatest { (query, sort, tags) ->
            documentRepository.observeDocuments(query, sort, tags)
                .combine(sortAscendingState) { list, ascending ->
                    val shouldReverse = when (sort) {
                        DocumentSort.NAME_ASC -> !ascending
                        DocumentSort.RECENT, DocumentSort.SIZE_DESC -> ascending
                    }
                    if (shouldReverse) list.asReversed() else list
                }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    fun createShareIntent(documentId: String): Intent? {
        return try {
            val shareUri = documentRepository.getShareUri(documentId)
            val mimeType = documentRepository.getMimeType(documentId)
            Intent(Intent.ACTION_SEND).apply {
                type = mimeType
                putExtra(Intent.EXTRA_STREAM, shareUri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        } catch (error: IllegalArgumentException) {
            errorMessage = error.message ?: "Unable to share this document."
            null
        } catch (error: IOException) {
            errorMessage = error.message ?: "Unable to share this document."
            null
        }
    }

    fun createOpenIntent(documentId: String): Intent? {
        return try {
            val shareUri = documentRepository.getShareUri(documentId)
            val mimeType = documentRepository.getMimeType(documentId)
            Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(shareUri, mimeType)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        } catch (error: IllegalArgumentException) {
            errorMessage = error.message ?: "Unable to open this document."
            null
        } catch (error: IOException) {
            errorMessage = error.message ?: "Unable to open this document."
            null
        }
    }

    fun getDocumentFileUri(documentId: String): Uri? {
        return try {
            documentRepository.resolveDocumentUri(documentId)
                ?: throw IOException("Document not found.")
        } catch (error: IllegalArgumentException) {
            errorMessage = error.message ?: "Unable to load this document."
            null
        } catch (error: IOException) {
            errorMessage = error.message ?: "Unable to load this document."
            null
        }
    }

    fun onDocumentOpened(documentId: String) {
        viewModelScope.launch(dispatchers.io) {
            documentRepository.updateLastOpened(documentId)
            val doc = documents.value.find { it.id == documentId }
            if (doc != null) {
                historyRepository.logAccess(documentId, doc.fileName, doc.fileSizeBytes)
            }
        }
    }

    fun exportDocument(documentId: String) {
        viewModelScope.launch {
            isLoading = true
            try {
                withContext(dispatchers.io) {
                    documentRepository.exportDocument(documentId)
                }
                infoMessage = "Exported to Downloads."
            } catch (error: SecurityException) {
                errorMessage = error.message ?: "Storage permission is required to export."
            } catch (error: IOException) {
                errorMessage = error.message ?: "Unable to export document."
            } finally {
                isLoading = false
            }
        }
    }

    fun importDocuments(uris: List<Uri>) {
        if (uris.isEmpty()) return
        if (hasStorageFolder.value != true) {
            errorMessage = "Please choose a storage folder before importing files."
            return
        }

        viewModelScope.launch {
            isLoading = true
            try {
                val result = documentRepository.importDocuments(uris)
                when {
                    result.imported == 0 && result.failed > 0 -> {
                        errorMessage = "Unable to import selected files."
                    }
                    result.failed > 0 -> {
                        infoMessage = "Imported ${result.imported} files, failed ${result.failed}."
                    }
                    else -> {
                        infoMessage = "Imported ${result.imported} files."
                    }
                }
            } catch (error: SecurityException) {
                errorMessage = error.message ?: "Storage permission is required to import."
            } catch (error: IOException) {
                errorMessage = error.message ?: "Unable to import selected files."
            } finally {
                isLoading = false
            }
        }
    }

    fun deleteDocument(documentId: String) {
        viewModelScope.launch {
            isLoading = true
            try {
                documentRepository.deleteDocument(documentId)
                infoMessage = "Document deleted."
            } catch (error: IOException) {
                errorMessage = error.message ?: "Unable to delete document."
            } finally {
                isLoading = false
            }
        }
    }

    fun updateDocumentTags(documentId: String, tags: List<String>) {
        viewModelScope.launch {
            isLoading = true
            try {
                tagRepository.updateDocumentTags(documentId, tags)
                infoMessage = "Tags updated."
            } catch (error: IOException) {
                errorMessage = error.message ?: "Unable to update tags."
            } finally {
                isLoading = false
            }
        }
    }

    fun renameDocument(documentId: String, desiredName: String) {
        viewModelScope.launch {
            isLoading = true
            try {
                documentRepository.renameDocument(documentId, desiredName)
                infoMessage = "Renamed document."
            } catch (error: IOException) {
                errorMessage = error.message ?: "Unable to rename document."
            } finally {
                isLoading = false
            }
        }
    }

    fun onExportPermissionDenied() {
        errorMessage = "Storage permission is required to export on this Android version."
    }

    fun onOpenAppUnavailable() {
        errorMessage = "No app found to open this document."
    }

    fun setSearchExpanded(expanded: Boolean) {
        isSearchExpanded.value = expanded
    }

    fun consumeErrorMessage() {
        errorMessage = null
    }

    fun consumeInfoMessage() {
        infoMessage = null
    }

    fun setDocumentListGridView(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.setDocumentListGridView(enabled)
        }
    }

    fun setSearchQuery(query: String) {
        searchQuery.value = query
    }

    fun setSortOption(sort: DocumentSort) {
        viewModelScope.launch {
            settingsRepository.setDocumentSort(sort.name)
            settingsRepository.setDocumentSortAscending(sort == DocumentSort.NAME_ASC)
        }
    }

    fun toggleSortDirection() {
        viewModelScope.launch {
            settingsRepository.setDocumentSortAscending(!sortAscendingState.value)
        }
    }

    fun toggleTagFilter(tag: String) {
        val current = selectedTags.value.toMutableList()
        if (current.contains(tag)) {
            current.remove(tag)
        } else {
            current.add(tag)
        }
        selectedTags.value = current
    }

    fun clearTagFilters() {
        selectedTags.value = emptyList()
    }
}
