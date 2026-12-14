package com.tuxy.airo.feature.board

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.tuxy.airo.core.model.Airport
import com.tuxy.airo.core.model.AirportBoard
import com.tuxy.airo.core.model.BoardDirection
import com.tuxy.airo.data.airport.AirportDirectory
import com.tuxy.airo.data.prefs.SettingsRepository
import com.tuxy.airo.data.remote.ApiResult
import com.tuxy.airo.data.remote.FailureKind
import com.tuxy.airo.data.remote.FlightApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

data class BoardUiState(
    val code: String,
    val direction: BoardDirection = BoardDirection.Departures,
    val windowHours: Int = 6,
    val airport: Airport? = null,
    val board: AirportBoard? = null,
    val loading: Boolean = false,
    val error: String? = null,
) {
    val zoneId: ZoneId
        get() = runCatching { ZoneId.of(airport?.timeZoneId ?: "UTC") }
            .getOrDefault(ZoneId.of("UTC"))
}

class FlightBoardViewModel(
    private val api: FlightApi,
    private val settings: SettingsRepository,
    private val directory: AirportDirectory,
    initialCode: String,
    initialDirection: BoardDirection = BoardDirection.Departures,
) : ViewModel() {
    private val _state = MutableStateFlow(
        BoardUiState(
            code = initialCode.trim().uppercase().take(3),
            direction = initialDirection,
        ),
    )
    val state: StateFlow<BoardUiState> = _state.asStateFlow()
    private var loadJob: Job? = null

    init {
        load()
    }

    fun setCode(code: String) {
        _state.value = _state.value.copy(code = code.uppercase().filter { it.isLetter() }.take(3))
    }

    fun search() = load()

    fun setDirection(direction: BoardDirection) {
        if (_state.value.direction == direction) return
        _state.value = _state.value.copy(direction = direction)
        load()
    }

    fun setWindow(hours: Int) {
        if (_state.value.windowHours == hours) return
        _state.value = _state.value.copy(windowHours = hours)
        load()
    }

    fun load() {
        loadJob?.cancel()
        val current = _state.value
        loadJob = viewModelScope.launch {
            _state.value = current.copy(loading = true, error = null)
            directory.ensureLoaded()
            val code = current.code.trim().uppercase()
            val airport = directory.find(code)
            if (code.length != 3 || airport == null) {
                _state.value = _state.value.copy(
                    airport = airport,
                    board = null,
                    loading = false,
                    error = "Enter a valid 3-letter airport code.",
                )
                return@launch
            }
            _state.value = _state.value.copy(airport = airport)
            val zone = runCatching { ZoneId.of(airport.timeZoneId) }.getOrDefault(ZoneId.of("UTC"))
            val start = ZonedDateTime.now(zone).withSecond(0).withNano(0)
            val end = start.plusHours(current.windowHours.toLong())
            val formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm")
            val config = settings.settings.first().apiConfig
            when (
                val result = api.getBoard(
                    airportIata = code,
                    airportName = airport.name,
                    fromLocal = start.toLocalDateTime().format(formatter),
                    toLocal = end.toLocalDateTime().format(formatter),
                    direction = current.direction,
                    from = start.toInstant(),
                    to = end.toInstant(),
                    config = config,
                )
            ) {
                is ApiResult.Success -> {
                    _state.value = _state.value.copy(
                        board = result.data,
                        loading = false,
                        error = null,
                    )
                }
                is ApiResult.Failure -> {
                    _state.value = _state.value.copy(
                        loading = false,
                        board = null,
                        error = result.kind.userMessage(),
                    )
                }
            }
        }
    }

    private fun FailureKind.userMessage(): String = when (this) {
        FailureKind.NotConfigured -> "Configure a flight data provider in Settings first."
        FailureKind.Unauthorized -> "The flight data provider rejected the API key."
        FailureKind.Forbidden -> "The provider does not allow airport boards for this plan."
        FailureKind.RateLimited -> "The provider is rate-limiting requests. Try again shortly."
        FailureKind.Network, FailureKind.Timeout -> "No connection to the flight data provider."
        FailureKind.NotFound -> "This airport or time window has no board data."
        else -> "The airport board could not be loaded."
    }

    class Factory(
        private val api: FlightApi,
        private val settings: SettingsRepository,
        private val directory: AirportDirectory,
        private val initialCode: String,
        private val initialDirection: BoardDirection,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            FlightBoardViewModel(api, settings, directory, initialCode, initialDirection) as T
    }
}
