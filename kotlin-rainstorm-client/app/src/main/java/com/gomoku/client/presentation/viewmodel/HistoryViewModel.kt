package com.gomoku.client.presentation.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gomoku.client.data.repository.GameHistoryRepository
import com.gomoku.client.domain.model.GameHistoryItem
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class HistoryViewModel @Inject constructor(
    val gameHistoryRepository: GameHistoryRepository
) : ViewModel() {

    val gameHistory = gameHistoryRepository.gameHistory

    private val _selectedHistoryItem = MutableStateFlow<GameHistoryItem?>(null)
    val selectedHistoryItem: StateFlow<GameHistoryItem?> = _selectedHistoryItem.asStateFlow()

    fun loadHistoryItem(historyId: String) {
        viewModelScope.launch {
            // Find the history item from the current flow value
            gameHistory.collect { items ->
                _selectedHistoryItem.value = items.find { it.id == historyId }
            }
        }
    }

    fun deleteHistoryItem(historyId: String) {
        viewModelScope.launch {
            gameHistoryRepository.deleteItem(historyId)
        }
    }

    fun clearHistory() {
        viewModelScope.launch {
            gameHistoryRepository.clearHistory()
        }
    }
}