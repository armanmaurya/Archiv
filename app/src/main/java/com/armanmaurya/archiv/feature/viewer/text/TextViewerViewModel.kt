package com.armanmaurya.archiv.feature.viewer.text

import android.content.Context
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import java.io.IOException

class TextViewerViewModel(
    private val appContext: Context,
    private val documentRepository: DocumentLibraryRepository,
    private val historyRepository: HistoryRepository,
    private val storageManager: AppStorageManager,
    private val dispatchers: DispatcherProvider
) : ViewModel() {

    var content by mutableStateOf("")
        private set
    var isLoading by mutableStateOf(true)
        private set
    var isError by mutableStateOf(false)
        private set
    var isTruncated by mutableStateOf(false)
        private set
    var isMonospace by mutableStateOf(false)
        private set

    var isExternalDocument by mutableStateOf(false)
        private set
    var isAlreadySaved by mutableStateOf(false)
        private set
    var isSaving by mutableStateOf(false)
        private set

    var isSearchActive by mutableStateOf(false)
        private set
    var searchQuery by mutableStateOf("")
        private set
    var matches by mutableStateOf<List<IntRange>>(emptyList())
        private set
    var currentMatchIndex by mutableIntStateOf(-1)
        private set

    private var loadedUri: Uri? = null

    fun load(uri: Uri, title: String, isExternal: Boolean) {
        if (loadedUri == uri) return
        loadedUri = uri
        isExternalDocument = isExternal
        isMonospace = title.substringAfterLast('.', "").lowercase() in MONOSPACE_EXTENSIONS

        viewModelScope.launch {
            isLoading = true
            isError = false
            try {
                val (text, truncated, sizeBytes) = withContext(dispatchers.io) {
                    readTextSafely(uri)
                }
                content = text
                isTruncated = truncated

                if (isExternal) {
                    val displayName = storageManager.getUriDisplayName(uri) ?: title
                    isAlreadySaved = documentRepository.isDocumentSaved(displayName, sizeBytes)
                    val finalUri = documentRepository.saveExternalToDownloadsIfNeeded(uri)
                    runCatching {
                        historyRepository.logExternalAccess(
                            externalUri = finalUri.toString(),
                            displayName = displayName,
                            fileSizeBytes = sizeBytes
                        )
                    }
                }
            } catch (_: Exception) {
                isError = true
            } finally {
                isLoading = false
            }
        }
    }

    fun toggleMonospace() {
        isMonospace = !isMonospace
    }

    fun openSearch() {
        isSearchActive = true
    }

    fun closeSearch() {
        isSearchActive = false
        searchQuery = ""
        matches = emptyList()
        currentMatchIndex = -1
    }

    fun onSearchQueryChanged(query: String) {
        searchQuery = query
        if (query.isBlank()) {
            matches = emptyList()
            currentMatchIndex = -1
            return
        }
        val found = buildList {
            var idx = content.indexOf(query, ignoreCase = true)
            while (idx != -1) {
                add(idx until (idx + query.length))
                idx = content.indexOf(query, startIndex = idx + 1, ignoreCase = true)
            }
        }
        matches = found
        currentMatchIndex = if (found.isNotEmpty()) 0 else -1
    }

    fun nextMatch() {
        if (matches.isNotEmpty()) {
            currentMatchIndex = (currentMatchIndex + 1) % matches.size
        }
    }

    fun previousMatch() {
        if (matches.isNotEmpty()) {
            currentMatchIndex = if (currentMatchIndex <= 0) matches.lastIndex else currentMatchIndex - 1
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

    private fun readTextSafely(uri: Uri): Triple<String, Boolean, Long> {
        val stream = appContext.contentResolver.openInputStream(uri)
            ?: throw IOException("Unable to read text document.")
        val buffer = ByteArray(MAX_PREVIEW_BYTES + 1)
        var totalRead = 0
        stream.use { input ->
            while (totalRead < buffer.size) {
                val read = input.read(buffer, totalRead, buffer.size - totalRead)
                if (read == -1) break
                totalRead += read
            }
        }
        val truncated = totalRead > MAX_PREVIEW_BYTES
        val actualLength = if (truncated) MAX_PREVIEW_BYTES else totalRead
        val text = String(buffer, 0, actualLength, Charsets.UTF_8)
        val sizeBytes = storageManager.getUriFileSize(uri).takeIf { it > 0L } ?: actualLength.toLong()
        return Triple(text, truncated, sizeBytes)
    }

    companion object {
        private const val MAX_PREVIEW_BYTES = 1_500_000
        private val MONOSPACE_EXTENSIONS = setOf("json", "xml", "csv", "log")
    }
}
