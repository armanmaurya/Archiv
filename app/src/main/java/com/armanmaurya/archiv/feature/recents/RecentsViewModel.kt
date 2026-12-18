package com.armanmaurya.archiv.feature.recents

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.armanmaurya.archiv.domain.model.RecentEntry
import com.armanmaurya.archiv.domain.repository.HistoryRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class RecentsViewModel(
    private val historyRepository: HistoryRepository
) : ViewModel() {

    val recentEntries: StateFlow<List<RecentEntry>> = historyRepository
        .observeRecentHistory()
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

    fun removeFromHistory(uri: String) {
        viewModelScope.launch {
            historyRepository.removeFromHistory(uri)
        }
    }

    fun clearHistory() {
        viewModelScope.launch {
            historyRepository.clearHistory()
        }
    }
}
