package com.ramazanflow.feature.terminal

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.ramazanflow.core.model.TerminalUiState
import com.ramazanflow.data.market.MarketRepository
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

class TerminalViewModel(private val repository: MarketRepository) : ViewModel() {
    val uiState: StateFlow<TerminalUiState> = repository.uiState

    fun start() { viewModelScope.launch { repository.start() } }
    fun stop() { viewModelScope.launch { repository.stop() } }
    fun toggle() { if (uiState.value.running) stop() else start() }
    fun setTimeframe(seconds: Int) { viewModelScope.launch { repository.setTimeframe(seconds) } }

    class Factory(private val repository: MarketRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = TerminalViewModel(repository) as T
    }
}
