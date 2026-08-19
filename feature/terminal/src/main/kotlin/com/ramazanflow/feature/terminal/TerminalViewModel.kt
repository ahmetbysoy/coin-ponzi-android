package com.ramazanflow.feature.terminal

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.ramazanflow.core.model.InterfaceDensity
import com.ramazanflow.core.model.MotionPreference
import com.ramazanflow.core.model.TerminalUiState
import com.ramazanflow.core.preferences.UserPreferencesRepository
import com.ramazanflow.data.market.MarketRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class TerminalViewModel(
    private val repository: MarketRepository,
    private val preferencesRepository: UserPreferencesRepository,
) : ViewModel() {
    val uiState: StateFlow<TerminalUiState> = combine(
        repository.uiState,
        preferencesRepository.preferences,
    ) { terminal, preferences ->
        terminal.copy(preferences = preferences)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = repository.uiState.value,
    )

    fun start() { viewModelScope.launch { repository.start() } }
    fun stop() { viewModelScope.launch { repository.stop() } }
    fun toggle() { if (uiState.value.running) stop() else start() }
    fun setTimeframe(seconds: Int) { viewModelScope.launch { repository.setTimeframe(seconds) } }
    fun setHaptics(enabled: Boolean) { viewModelScope.launch { preferencesRepository.setHaptics(enabled) } }
    fun setMotion(value: MotionPreference) { viewModelScope.launch { preferencesRepository.setMotion(value) } }
    fun setDensity(value: InterfaceDensity) { viewModelScope.launch { preferencesRepository.setDensity(value) } }
    fun setSignificantUpdatesOnly(enabled: Boolean) { viewModelScope.launch { preferencesRepository.setSignificantUpdatesOnly(enabled) } }
    fun resetPreferences() { viewModelScope.launch { preferencesRepository.reset() } }

    class Factory(
        private val repository: MarketRepository,
        private val preferencesRepository: UserPreferencesRepository,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            TerminalViewModel(repository, preferencesRepository) as T
    }
}
