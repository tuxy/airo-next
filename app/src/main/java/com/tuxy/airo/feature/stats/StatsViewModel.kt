package com.tuxy.airo.feature.stats

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.tuxy.airo.core.model.Flight
import com.tuxy.airo.core.model.TravelStats
import com.tuxy.airo.core.model.TravelStatsCalculator
import com.tuxy.airo.data.prefs.Settings
import com.tuxy.airo.data.prefs.SettingsRepository
import com.tuxy.airo.domain.FlightRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

class StatsViewModel(
    repository: FlightRepository,
    settingsRepository: SettingsRepository,
) : ViewModel() {

    val flights: StateFlow<List<Flight>> = repository.observeFlights()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val settings: StateFlow<Settings> = settingsRepository.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), Settings())

    private val selectedYear = MutableStateFlow<Int?>(null)
    val selectedYearState: StateFlow<Int?> = selectedYear.asStateFlow()

    val stats: StateFlow<TravelStats> = combine(flights, selectedYear) { flights, year ->
        TravelStatsCalculator.calculate(flights, year = year)
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        TravelStats(),
    )

    fun selectYear(year: Int?) {
        selectedYear.value = year
    }

    class Factory(
        private val repository: FlightRepository,
        private val settings: SettingsRepository,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            StatsViewModel(repository, settings) as T
    }
}
