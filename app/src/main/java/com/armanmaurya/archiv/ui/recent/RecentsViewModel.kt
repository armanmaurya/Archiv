package com.armanmaurya.archiv.ui.recent

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.armanmaurya.archiv.data.local.entities.DocumentHistoryEntity
import com.armanmaurya.archiv.data.repository.DocumentRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File

data class RecentEntry(
    val uri: String,
    val displayName: String,
    val fileSizeBytes: Long,
    val accessedAtMillis: Long,
    /** true = opened from an external source (file manager, email, etc.) */
    val isExternal: Boolean,
    val filePath: String
)

private fun DocumentHistoryEntity.toRecentEntry(context: Context) = RecentEntry(
    uri = uri,
    displayName = displayName,
    fileSizeBytes = fileSizeBytes,
    accessedAtMillis = accessedAtMillis,
    isExternal = externalUri != null,
    filePath = if (externalUri == null) {
        val docsDir = context.getExternalFilesDir("documents")
        File(docsDir, uri).absolutePath
    } else {
        uri
    }
)

class RecentsViewModel(
    private val repository: DocumentRepository,
    private val appContext: Context
) : ViewModel() {

    val recentEntries: StateFlow<List<RecentEntry>> = repository
        .observeRecentHistory()
        .map { list -> list.map { it.toRecentEntry(appContext) } }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    private val _isCompactView = MutableStateFlow(true)
    val isCompactView: StateFlow<Boolean> = _isCompactView.asStateFlow()

    fun toggleViewMode() {
        _isCompactView.value = !_isCompactView.value
    }

    /**
     * Call when a document can no longer be opened (file deleted, URI revoked).
     * Removes the stale entry from history.
     */
    fun removeFromHistory(uri: String) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.removeFromHistory(uri)
        }
    }

    /** Clears all recent entries. */
    fun clearHistory() {
        viewModelScope.launch(Dispatchers.IO) {
            repository.clearHistory()
        }
    }

    companion object {
        fun factory(context: Context): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                RecentsViewModel(
                    repository = DocumentRepository(context.applicationContext),
                    appContext = context.applicationContext
                )
            }
        }
    }
}
