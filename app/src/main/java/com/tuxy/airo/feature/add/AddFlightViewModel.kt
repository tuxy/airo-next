package com.tuxy.airo.feature.add

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.tuxy.airo.core.model.Airline
import com.tuxy.airo.core.model.BoardingPass
import com.tuxy.airo.core.model.Flight
import com.tuxy.airo.data.airport.AirlineCatalog
import com.tuxy.airo.data.prefs.Settings
import com.tuxy.airo.data.prefs.SettingsRepository
import com.tuxy.airo.data.remote.FailureKind
import com.tuxy.airo.data.remote.normalizeFlightNumber
import com.tuxy.airo.domain.AddFlightResult
import com.tuxy.airo.domain.FlightRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

sealed interface AddFlightState {
    data object Idle : AddFlightState
    data object Loading : AddFlightState
    data class Success(val flight: Flight) : AddFlightState
    data object Duplicate : AddFlightState
    data object NoFlight : AddFlightState
    data class Error(val kind: FailureKind, val detail: String?) : AddFlightState
}

class AddFlightViewModel(
    private val repository: FlightRepository,
    settingsRepository: SettingsRepository,
) : ViewModel() {

    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()

    private val _state = MutableStateFlow<AddFlightState>(AddFlightState.Idle)
    val state: StateFlow<AddFlightState> = _state.asStateFlow()

    /** Boarding pass scanned on this add flow, attached once the flight is added. */
    private val _boardingPass = MutableStateFlow<BoardingPass?>(null)
    val boardingPass: StateFlow<BoardingPass?> = _boardingPass.asStateFlow()

    val settings: StateFlow<Settings> = settingsRepository.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), Settings())

    val history: StateFlow<List<Flight>> = repository.observeFlights()
        .map { flights ->
            flights
                .filter { it.isFlown() }
                .sortedByDescending { it.effectiveArrival }
                .take(8)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val recent: StateFlow<List<String>> = settingsRepository.settings
        .combine(_query) { settings, _ -> settings.recentFlights }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val suggestions: StateFlow<List<Airline>> = _query
        .combine(settingsRepository.settings) { query, _ -> AirlineCatalog.search(query, 6) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun setQuery(value: String) {
        _query.value = value
        // Editing the flight number after a scan invalidates that boarding pass.
        val pass = _boardingPass.value
        if (pass != null && normalizeFlightNumber(value) != pass.carrier + pass.flightNumber) {
            _boardingPass.value = null
        }
        if (_state.value !is AddFlightState.Loading) _state.value = AddFlightState.Idle
    }

    fun setBoardingPass(pass: BoardingPass?) {
        _boardingPass.value = pass
    }

    fun add(
        flightNumber: String,
        date: LocalDate,
        isFriendOrFamily: Boolean = false,
    ) {
        val number = flightNumber.trim()
        if (number.length < 3) {
            _state.value = AddFlightState.Error(FailureKind.InvalidUrl, "Enter a flight number.")
            return
        }
        if (_state.value is AddFlightState.Loading) return

        viewModelScope.launch {
            _state.value = AddFlightState.Loading
            val pass = _boardingPass.value
            _state.value = when (
                val result = repository.addFlight(number, date, isFriendOrFamily)
            ) {
                is AddFlightResult.Added -> {
                    // Persist the scanned ticket against the newly added flight.
                    if (pass != null) {
                        runCatching { repository.updateTicket(result.flight.id, pass.raw, pass.format) }
                    }
                    _boardingPass.value = null
                    AddFlightState.Success(result.flight)
                }
                AddFlightResult.Duplicate -> {
                    _boardingPass.value = null
                    AddFlightState.Duplicate
                }
                AddFlightResult.NoFlight -> AddFlightState.NoFlight
                is AddFlightResult.Failure -> AddFlightState.Error(
                    result.failure.kind,
                    result.failure.detail,
                )
            }
        }
    }

    fun reset() {
        _state.value = AddFlightState.Idle
        _boardingPass.value = null
    }

    class Factory(
        private val repository: FlightRepository,
        private val settings: SettingsRepository,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            AddFlightViewModel(repository, settings) as T
    }
}
