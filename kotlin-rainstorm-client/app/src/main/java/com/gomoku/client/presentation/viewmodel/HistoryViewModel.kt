package com.gomoku.client.presentation.viewmodel

import androidx.lifecycle.ViewModel
import com.gomoku.client.data.repository.GameHistoryRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.StateFlow
import javax.inject.Inject

@HiltViewModel
class HistoryViewModel @Inject constructor(
    val gameHistoryRepository: GameHistoryRepository
) : ViewModel()
