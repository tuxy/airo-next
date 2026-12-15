package com.tuxy.airo.feature.settings

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.tuxy.airo.background.RefreshScheduler
import com.tuxy.airo.background.ReminderScheduler
import com.tuxy.airo.data.backup.BackupManager
import com.tuxy.airo.data.ics.IcsExporter
import com.tuxy.airo.data.local.LegacyImporter
import com.tuxy.airo.data.remote.ApiProvider
import com.tuxy.airo.data.prefs.DateOrder
import com.tuxy.airo.data.prefs.RefreshMode
import com.tuxy.airo.data.prefs.Settings
import com.tuxy.airo.data.prefs.SettingsRepository
import com.tuxy.airo.data.prefs.TemperatureUnit
import com.tuxy.airo.data.prefs.ThemeMode
import com.tuxy.airo.data.weather.WeatherRepository
import com.tuxy.airo.domain.FlightRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Instant

sealed interface SettingsEvent {
    data class BackupExported(val count: Int) : SettingsEvent
    data class BackupImported(val count: Int) : SettingsEvent
    data object BackupEmpty : SettingsEvent
    data object BackupFailed : SettingsEvent
    data class LegacyImported(val count: Int) : SettingsEvent
    data object LegacyEmpty : SettingsEvent
    data object DataCleared : SettingsEvent
    data object CacheCleared : SettingsEvent
    data class ConnectionTested(val ok: Boolean) : SettingsEvent
}

class SettingsViewModel(
    private val settingsRepository: SettingsRepository,
    private val repository: FlightRepository,
    private val backup: BackupManager,
    private val ics: IcsExporter,
    private val weather: WeatherRepository,
    private val legacyImporter: LegacyImporter,
    private val scheduler: RefreshScheduler,
    private val reminders: ReminderScheduler,
) : ViewModel() {

    val settings: StateFlow<Settings> = settingsRepository.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), Settings())

    val lastRefresh: StateFlow<Instant?> = settingsRepository.lastRefresh
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val nextRefresh: StateFlow<Instant?> = settingsRepository.nextRefresh
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val workerStatus: StateFlow<String> = settingsRepository.workerStatus
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), "")

    private val _cacheCount = MutableStateFlow(0)
    val cacheCount: StateFlow<Int> = _cacheCount.asStateFlow()

    private val _isTesting = MutableStateFlow(false)
    val isTesting: StateFlow<Boolean> = _isTesting.asStateFlow()

    private val _event = MutableStateFlow<SettingsEvent?>(null)
    val event: StateFlow<SettingsEvent?> = _event.asStateFlow()

    private val _hasLegacyDatabase = MutableStateFlow(false)
    val hasLegacyDatabase: StateFlow<Boolean> = _hasLegacyDatabase.asStateFlow()

    init {
        viewModelScope.launch(Dispatchers.IO) {
            _cacheCount.value = weather.cacheCount()
            _hasLegacyDatabase.value = legacyImporter.hasLegacyDatabase()
        }
    }

    fun dismissEvent() {
        _event.value = null
    }

    fun setProvider(provider: ApiProvider) = edit { it.setProvider(provider) }

    fun setSelfHostedUrl(url: String) = edit { it.setSelfHostedUrl(url) }

    fun setDirectUrl(url: String) = edit { it.setDirectUrl(url) }

    fun setDirectKey(key: String) = edit { it.setDirectKey(key) }

    fun setRefreshMode(mode: RefreshMode) = edit(reschedule = true) { it.setRefreshMode(mode) }

    fun setFixedIntervalHours(hours: Int) =
        edit(reschedule = true) { it.setFixedIntervalHours(hours) }

    fun setAlertsEnabled(enabled: Boolean) = editAndThen(
        block = { it.setAlertsEnabled(enabled) },
        after = { rescheduleReminders() },
    )

    fun setLeadHours(hours: Int) = editAndThen(
        block = { it.setLeadHours(hours) },
        after = { rescheduleReminders() },
    )

    fun setChangeAlerts(enabled: Boolean) = edit { it.setChangeAlerts(enabled) }

    fun setQuietHours(enabled: Boolean, start: Int? = null, end: Int? = null) =
        edit { it.setQuietHours(enabled, start, end) }

    fun setThemeMode(mode: ThemeMode) = edit { it.setThemeMode(mode) }

    fun setDynamicColor(enabled: Boolean) = edit { it.setDynamicColor(enabled) }

    fun setPureBlack(enabled: Boolean) = edit { it.setPureBlack(enabled) }

    fun setUse24Hour(enabled: Boolean) = edit { it.setUse24Hour(enabled) }

    fun setTemperatureUnit(unit: TemperatureUnit) = edit { it.setTemperatureUnit(unit) }

    fun setDateOrder(order: DateOrder) = edit { it.setDateOrder(order) }

    fun setIncludeTickets(enabled: Boolean) = edit { it.setIncludeTicketsInBackup(enabled) }

    fun setWalletBiometricLock(enabled: Boolean) = edit { it.setWalletBiometricLock(enabled) }

    fun testConnection() {
        if (_isTesting.value) return
        viewModelScope.launch {
            _isTesting.value = true
            val result = repository.testConnection()
            _isTesting.value = false
            _event.value = SettingsEvent.ConnectionTested(result is com.tuxy.airo.data.remote.ApiResult.Success)
        }
    }

    fun refreshNow() {
        scheduler.refreshNow(delaySeconds = 0)
    }

    fun exportBackup(uri: Uri, includeTickets: Boolean) {
        viewModelScope.launch {
            val result = backup.export(uri, includeTickets)
            _event.value = result.fold(
                onSuccess = { count ->
                    if (count == 0) SettingsEvent.BackupEmpty else SettingsEvent.BackupExported(count)
                },
                onFailure = { SettingsEvent.BackupFailed },
            )
        }
    }

    fun importBackup(uri: Uri, replace: Boolean) {
        viewModelScope.launch {
            val result = backup.import(uri, replace)
            _event.value = result.fold(
                onSuccess = { SettingsEvent.BackupImported(it) },
                onFailure = { SettingsEvent.BackupFailed },
            )
            if (result.isSuccess) {
                rescheduleReminders()
                scheduler.reschedule()
                _cacheCount.value = weather.cacheCount()
            }
        }
    }

    fun exportCalendar(uri: Uri) {
        viewModelScope.launch {
            val flights = repository.getAllFlights()
            val result = ics.export(uri, flights)
            _event.value = result.fold(
                onSuccess = { count ->
                    if (count == 0) SettingsEvent.BackupEmpty else SettingsEvent.BackupExported(count)
                },
                onFailure = { SettingsEvent.BackupFailed },
            )
        }
    }

    fun clearAllData() {
        viewModelScope.launch {
            repository.clearAll()
            _event.value = SettingsEvent.DataCleared
        }
    }

    fun clearWeatherCache() {
        viewModelScope.launch {
            weather.clearCache()
            _cacheCount.value = 0
            _event.value = SettingsEvent.CacheCleared
        }
    }

    fun importLegacyDatabase() {
        viewModelScope.launch {
            val count = legacyImporter.importFromAppDatabase()
            legacyImporterMarkHandled()
            _hasLegacyDatabase.value = false
            rescheduleReminders()
            scheduler.reschedule()
            _event.value = if (count > 0) {
                SettingsEvent.LegacyImported(count)
            } else {
                SettingsEvent.LegacyEmpty
            }
        }
    }

    fun dismissLegacyPrompt() {
        viewModelScope.launch {
            legacyImporterMarkHandled()
            _hasLegacyDatabase.value = false
        }
    }

    private fun legacyImporterMarkHandled() {
        viewModelScope.launch(Dispatchers.IO) { settingsRepository.markLegacyImportHandled() }
    }

    private fun edit(
        reschedule: Boolean = false,
        block: suspend (SettingsRepository) -> Unit,
    ) {
        viewModelScope.launch {
            block(settingsRepository)
            if (reschedule) scheduler.reschedule()
        }
    }

    private fun editAndThen(
        block: suspend (SettingsRepository) -> Unit,
        after: suspend () -> Unit,
    ) {
        viewModelScope.launch {
            block(settingsRepository)
            after()
            scheduler.reschedule()
        }
    }

    private suspend fun rescheduleReminders() {
        val current = settingsRepository.current()
        val now = Instant.now()
        repository.getAllFlights()
            .filter { it.isUpcoming(now) || it.isFriendOrFamily }
            .forEach { flight ->
                when {
                    flight.isFriendOrFamily -> reminders.schedule(flight)
                    current.alertsEnabled -> reminders.schedule(flight)
                    else -> reminders.cancelReminder(flight)
                }
            }
    }

    class Factory(
        private val settings: SettingsRepository,
        private val repository: FlightRepository,
        private val backup: BackupManager,
        private val ics: IcsExporter,
        private val weather: WeatherRepository,
        private val legacyImporter: LegacyImporter,
        private val scheduler: RefreshScheduler,
        private val reminders: ReminderScheduler,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            SettingsViewModel(
                settings,
                repository,
                backup,
                ics,
                weather,
                legacyImporter,
                scheduler,
                reminders,
            ) as T
    }
}
