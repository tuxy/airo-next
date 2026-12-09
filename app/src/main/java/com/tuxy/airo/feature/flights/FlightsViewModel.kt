package com.tuxy.airo.feature.flights

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.tuxy.airo.background.RefreshScheduler
import com.tuxy.airo.core.model.Flight
import com.tuxy.airo.data.prefs.Settings
import com.tuxy.airo.data.prefs.SettingsRepository
import com.tuxy.airo.domain.FlightRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class FlightsNotice { Refreshed, PartialFailure, Failed }

class FlightsViewModel(
    private val repository: FlightRepository,
    settingsRepository: SettingsRepository,
    private val scheduler: RefreshScheduler,
) : ViewModel() {

    val flights: StateFlow<List<Flight>> = repository.observeFlights()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val settings: StateFlow<Settings> = settingsRepository.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), Settings())

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    private val _notice = MutableStateFlow<FlightsNotice?>(null)
    val notice: StateFlow<FlightsNotice?> = _notice.asStateFlow()

    fun refreshAll() {
        if (_isRefreshing.value) return
        viewModelScope.launch {
            _isRefreshing.value = true
            runCatching { repository.refreshAll() }
                .onSuccess { summary ->
                    scheduler.reschedule()
                    _notice.value = when {
                        summary.total == 0 -> FlightsNotice.Refreshed
                        summary.failed == 0 -> FlightsNotice.Refreshed
                        summary.updated > 0 -> FlightsNotice.PartialFailure
                        else -> FlightsNotice.Failed
                    }
                }
                .onFailure { _notice.value = FlightsNotice.Failed }
            _isRefreshing.value = false
        }
    }

    fun delete(flight: Flight, onDeleted: () -> Unit = {}) {
        viewModelScope.launch {
            repository.deleteFlight(flight)
            scheduler.reschedule()
            onDeleted()
        }
    }

    fun clearNotice() {
        _notice.value = null
    }

    class Factory(
        private val repository: FlightRepository,
        private val settings: SettingsRepository,
        private val scheduler: RefreshScheduler,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            FlightsViewModel(repository, settings, scheduler) as T
    }
}
