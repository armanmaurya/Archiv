package com.armanmaurya.archiv.feature.recents

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.armanmaurya.archiv.domain.model.RecentEntry
import com.armanmaurya.archiv.domain.repository.HistoryRepository
import com.armanmaurya.archiv.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class RecentsViewModel(
    private val historyRepository: HistoryRepository,
    private val settingsRepository: SettingsRepository
) : ViewModel() {

    val recentEntries: StateFlow<List<RecentEntry>> = historyRepository
        .observeRecentHistory()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    val isCompactView: StateFlow<Boolean> = settingsRepository.recentsGridView
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = true
        )

    fun toggleViewMode() {
        val next = !isCompactView.value
        viewModelScope.launch {
            settingsRepository.setRecentsGridView(next)
        }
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
