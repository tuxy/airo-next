package com.tuxy.airo.feature.details

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.tuxy.airo.core.model.CabinClass
import com.tuxy.airo.core.model.CarbonEstimator
import com.tuxy.airo.core.model.Flight
import com.tuxy.airo.core.model.Geo
import com.tuxy.airo.core.model.JetLagPlan
import com.tuxy.airo.core.model.JetLagPlanner
import com.tuxy.airo.data.local.WeatherSnapshot
import com.tuxy.airo.data.prefs.Settings
import com.tuxy.airo.data.prefs.SettingsRepository
import com.tuxy.airo.data.remote.FailureKind
import com.tuxy.airo.data.weather.WeatherRepository
import com.tuxy.airo.domain.FlightRepository
import com.tuxy.airo.domain.RefreshResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Duration
import java.time.Instant

data class WeatherUiState(
    val origin: WeatherSnapshot? = null,
    val destination: WeatherSnapshot? = null,
    val loading: Boolean = false,
)

sealed interface DetailsNotice {
    data object Refreshed : DetailsNotice
    data object NoData : DetailsNotice
    data class Failed(val kind: FailureKind) : DetailsNotice
}

class DetailsViewModel(
    private val flightId: Long,
    private val repository: FlightRepository,
    private val weather: WeatherRepository,
    settingsRepository: SettingsRepository,
) : ViewModel() {

    val flight: StateFlow<Flight?> = repository.observeFlight(flightId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val settings: StateFlow<Settings> = settingsRepository.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), Settings())

    private val _weather = MutableStateFlow(WeatherUiState())
    val weatherState: StateFlow<WeatherUiState> = _weather.asStateFlow()

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    private val _notice = MutableStateFlow<DetailsNotice?>(null)
    val notice: StateFlow<DetailsNotice?> = _notice.asStateFlow()

    init {
        viewModelScope.launch {
            flight.collectLatest { current ->
                if (current != null && shouldFetchWeather(current)) {
                    loadWeather(current)
                } else {
                    _weather.value = WeatherUiState()
                }
            }
        }
    }

    fun refresh() {
        if (_isRefreshing.value) return
        viewModelScope.launch {
            _isRefreshing.value = true
            _notice.value = when (val result = repository.refreshFlight(flightId)) {
                is RefreshResult.Updated -> DetailsNotice.Refreshed
                RefreshResult.NoData -> DetailsNotice.NoData
                is RefreshResult.Failure -> DetailsNotice.Failed(result.failure.kind)
            }
            _isRefreshing.value = false
        }
    }

    fun delete(onDeleted: () -> Unit) {
        val current = flight.value ?: return
        viewModelScope.launch {
            repository.deleteFlight(current)
            onDeleted()
        }
    }

    fun saveTicket(raw: String, format: com.tuxy.airo.core.model.BarcodeFormat) {
        viewModelScope.launch { repository.updateTicket(flightId, raw, format) }
    }

    fun removeTicket() {
        viewModelScope.launch {
            repository.updateTicket(
                flightId,
                "",
                com.tuxy.airo.core.model.BarcodeFormat.Unknown,
            )
        }
    }

    fun clearNotice() {
        _notice.value = null
    }

    fun carbonKg(current: Flight): Double {
        val distance = current.distanceKm ?: Geo.distanceKm(
            current.origin.latitude,
            current.origin.longitude,
            current.destination.latitude,
            current.destination.longitude,
        ) ?: 0.0
        return CarbonEstimator.estimateKg(
            distance,
            current.boardingPass?.cabin ?: CabinClass.Economy,
        )
    }

    fun jetLag(current: Flight): JetLagPlan = JetLagPlanner.plan(
        originOffsetSeconds = current.origin.offsetAt(current.effectiveDeparture),
        destinationOffsetSeconds = current.destination.offsetAt(current.effectiveArrival),
    )

    private suspend fun loadWeather(current: Flight) {
        _weather.value = WeatherUiState(loading = true)
        val originCode = current.origin.icao.takeIf { it.length >= 3 }
            ?: current.origin.iata
        val destinationCode = current.destination.icao.takeIf { it.length >= 3 }
            ?: current.destination.iata
        val origin = if (originCode.length >= 3) {
            runCatching { weather.get(originCode) }.getOrNull()
        } else {
            null
        }
        val destination = if (destinationCode.length >= 3) {
            runCatching { weather.get(destinationCode) }.getOrNull()
        } else {
            null
        }
        _weather.value = WeatherUiState(
            origin = origin,
            destination = destination,
            loading = false,
        )
    }

    private fun shouldFetchWeather(flight: Flight): Boolean {
        val now = Instant.now()
        val nearDeparture = Duration.between(now, flight.effectiveDeparture).abs() <= Duration.ofHours(30)
        val nearArrival = Duration.between(now, flight.effectiveArrival).abs() <= Duration.ofHours(12)
        return nearDeparture || nearArrival ||
            (flight.hasDeparted(now) && !flight.hasArrived(now))
    }

    class Factory(
        private val flightId: Long,
        private val repository: FlightRepository,
        private val weather: WeatherRepository,
        private val settings: SettingsRepository,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            DetailsViewModel(flightId, repository, weather, settings) as T
    }
}
