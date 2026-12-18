package com.armanmaurya.archiv.feature.viewer.pdf

import android.graphics.Bitmap
import android.graphics.RectF
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.IntSize
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.armanmaurya.archiv.core.coroutines.DispatcherProvider
import com.armanmaurya.archiv.core.storage.AppStorageManager
import com.armanmaurya.archiv.domain.repository.DocumentLibraryRepository
import com.armanmaurya.archiv.domain.repository.HistoryRepository
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Collections
import java.util.concurrent.ConcurrentHashMap

class PdfViewerViewModel(
    private val engine: PdfDocumentEngine,
    private val documentRepository: DocumentLibraryRepository,
    private val historyRepository: HistoryRepository,
    private val storageManager: AppStorageManager,
    private val dispatchers: DispatcherProvider
) : ViewModel() {

    var isTopBarVisible by mutableStateOf(false)
        private set
    var manualBrightness by mutableFloatStateOf(0.5f)
        private set
    var isAutoBrightness by mutableStateOf(true)
        private set
    var isInteractingWithSlider by mutableStateOf(false)
        private set
    var activeSelection by mutableStateOf<TextSelection?>(null)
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
    var searchResults by mutableStateOf<List<SearchResult>>(emptyList())
        private set
    var currentSearchIndex by mutableIntStateOf(-1)
        private set
    var isSearching by mutableStateOf(false)
        private set

    var pageCount by mutableIntStateOf(0)
        private set
    var isError by mutableStateOf(false)
        private set
    var isLoaded by mutableStateOf(false)
        private set

    private val _pageSizes = ConcurrentHashMap<Int, IntSize>()
    val pageSizes: Map<Int, IntSize> get() = _pageSizes

    private val _pageTextCache = ConcurrentHashMap<Int, PageText>()
    val pageTextCache: Map<Int, PageText> get() = _pageTextCache

    private val _pageLinksCache = ConcurrentHashMap<Int, PageLinks>()
    val pageLinksCache: Map<Int, PageLinks> get() = _pageLinksCache

    private val inFlightExtractions = Collections.synchronizedSet(mutableSetOf<Int>())

    fun toggleTopBar() {
        isTopBarVisible = !isTopBarVisible
    }

    fun updateTopBarVisibility(visible: Boolean) {
        isTopBarVisible = visible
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

    fun updateSelection(selection: TextSelection?) {
        activeSelection = selection
    }

    fun clearSelection() {
        activeSelection = null
    }

    fun openSearch() {
        isSearchActive = true
        isTopBarVisible = false
    }

    fun closeSearch() {
        isSearchActive = false
        searchQuery = ""
        searchResults = emptyList()
        currentSearchIndex = -1
        isSearching = false
    }

    fun onSearchQueryChanged(query: String) {
        searchQuery = query
        performSearch(query)
    }

    fun nextSearchResult() {
        if (searchResults.isNotEmpty()) {
            currentSearchIndex = (currentSearchIndex + 1) % searchResults.size
        }
    }

    fun previousSearchResult() {
        if (searchResults.isNotEmpty()) {
            currentSearchIndex = if (currentSearchIndex <= 0) searchResults.size - 1 else currentSearchIndex - 1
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
                // Keep UI responsive on save failure
            } finally {
                isSaving = false
            }
        }
    }

    private fun performSearch(query: String) {
        if (query.isBlank()) {
            searchResults = emptyList()
            currentSearchIndex = -1
            return
        }

        viewModelScope.launch(dispatchers.default) {
            isSearching = true
            val extractionJobs = (0 until pageCount).map { i ->
                launch { requestTextExtraction(i) }
            }
            extractionJobs.forEach { it.join() }

            val results = mutableListOf<SearchResult>()
            val lowerQuery = query.lowercase()

            for (pageIndex in 0 until pageCount) {
                val pageText = _pageTextCache[pageIndex] ?: continue
                val fullText = pageText.characters.joinToString("") { it.text }.lowercase()

                var index = fullText.indexOf(lowerQuery)
                while (index != -1) {
                    results.add(
                        SearchResult(
                            pageIndex = pageIndex,
                            startIndex = index,
                            endIndex = index + lowerQuery.length - 1
                        )
                    )
                    index = fullText.indexOf(lowerQuery, index + 1)
                }
            }

            withContext(dispatchers.main) {
                searchResults = results
                currentSearchIndex = if (results.isNotEmpty()) 0 else -1
                isSearching = false
            }
        }
    }

    fun selectAll() {
        if (pageCount > 0) {
            for (i in 0 until pageCount) {
                requestTextExtraction(i)
            }
            activeSelection = TextSelection(
                basePageIndex = 0,
                baseIndex = 0,
                extentPageIndex = pageCount - 1,
                extentIndex = Int.MAX_VALUE
            )
        }
    }

    fun loadDocument(uri: Uri?, isExternal: Boolean = false) {
        if (isLoaded || isError || uri == null) return
        isExternalDocument = isExternal

        viewModelScope.launch(dispatchers.io) {
            try {
                val fileName = storageManager.getUriDisplayName(uri)
                val opened = engine.open(uri)
                pageCount = opened.pageCount

                if (isExternal && fileName != null) {
                    isAlreadySaved = documentRepository.isDocumentSaved(fileName, opened.fileSizeBytes)
                }

                isLoaded = true

                if (isExternal && fileName != null) {
                    val finalUri = documentRepository.saveExternalToDownloadsIfNeeded(uri)
                    runCatching {
                        historyRepository.logExternalAccess(
                            externalUri = finalUri.toString(),
                            displayName = fileName,
                            fileSizeBytes = opened.fileSizeBytes
                        )
                    }
                }

                viewModelScope.launch(dispatchers.io) {
                    for (i in 0 until pageCount) {
                        engine.readPageSize(i)?.let { _pageSizes[i] = it }
                    }
                }

                viewModelScope.launch(dispatchers.io) {
                    engine.loadTextDocument()
                }
            } catch (_: Exception) {
                isError = true
            }
        }
    }

    suspend fun renderPage(index: Int, targetWidth: Int = 0): Bitmap? {
        return engine.renderPage(index = index, pageCount = pageCount, targetWidth = targetWidth)
    }

    suspend fun renderTile(
        index: Int,
        tileWidth: Int,
        tileHeight: Int,
        normalizedRect: RectF
    ): Bitmap? {
        return engine.renderTile(
            index = index,
            pageCount = pageCount,
            tileWidth = tileWidth,
            tileHeight = tileHeight,
            normalizedRect = normalizedRect
        )
    }

    fun requestTextExtraction(index: Int) {
        if ((_pageTextCache.containsKey(index) && _pageLinksCache.containsKey(index)) ||
            !inFlightExtractions.add(index)
        ) {
            return
        }

        viewModelScope.launch(dispatchers.default) {
            try {
                val (pageText, pageLinks) = engine.extractPageTextAndLinks(index)
                if (pageText != null && !_pageTextCache.containsKey(index)) {
                    _pageTextCache[index] = pageText
                }
                if (pageLinks != null && !_pageLinksCache.containsKey(index)) {
                    _pageLinksCache[index] = pageLinks
                }
            } finally {
                inFlightExtractions.remove(index)
            }
        }
    }

    fun getWordRange(pageIndex: Int, charIndex: Int): Pair<Int, Int> {
        val pageText = _pageTextCache[pageIndex] ?: return charIndex to charIndex
        val chars = pageText.characters
        if (charIndex < 0 || charIndex >= chars.size) return charIndex to charIndex

        var start = charIndex
        while (start > 0 && chars[start - 1].text.any { it.isLetterOrDigit() }) {
            start--
        }

        var end = charIndex
        while (end < chars.size - 1 && chars[end + 1].text.any { it.isLetterOrDigit() }) {
            end++
        }

        return start to end
    }

    fun extractSelectedText(): String {
        val sel = activeSelection ?: return ""
        val fullText = StringBuilder()
        for (pIdx in sel.startPageIndex..sel.endPageIndex) {
            val textChars = _pageTextCache[pIdx]?.characters
            if (!textChars.isNullOrEmpty()) {
                val start = (if (pIdx == sel.startPageIndex) sel.startIndex else 0).coerceIn(textChars.indices)
                val end = (if (pIdx == sel.endPageIndex) sel.endIndex else textChars.lastIndex).coerceIn(textChars.indices)
                if (start <= end) {
                    fullText.append(textChars.subList(start, end + 1).joinToString("") { it.text })
                }
                if (pIdx < sel.endPageIndex) fullText.append("\n")
            }
        }
        return fullText.toString()
    }

    override fun onCleared() {
        super.onCleared()
        engine.close()
        _pageTextCache.clear()
        _pageLinksCache.clear()
        _pageSizes.clear()
        inFlightExtractions.clear()
    }
}
