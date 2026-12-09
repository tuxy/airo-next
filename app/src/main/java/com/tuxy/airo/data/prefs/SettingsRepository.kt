package com.tuxy.airo.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.tuxy.airo.BuildConfig
import com.tuxy.airo.data.remote.ApiConfig
import com.tuxy.airo.data.remote.ApiProvider
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.time.Instant

enum class ThemeMode { System, Light, Dark }
enum class TemperatureUnit { Celsius, Fahrenheit }
enum class DateOrder { System, DayMonthYear, MonthDayYear }
enum class RefreshMode { Adaptive, Fixed }

/** Temporary experiment switch: where horizontal paging is enabled. */
enum class NavigationMode { Sections, Flights, Tabs }

data class Settings(
    val provider: ApiProvider = ApiProvider.Public,
    val selfHostedUrl: String = BuildConfig.DEFAULT_API_BASE_URL,
    val directUrl: String = "https://aerodatabox.p.rapidapi.com/",
    val directKey: String = "",
    val refreshMode: RefreshMode = RefreshMode.Adaptive,
    val fixedIntervalHours: Int = 12,
    val alertsEnabled: Boolean = true,
    val leadHours: Int = 6,
    val changeAlerts: Boolean = true,
    val quietHoursEnabled: Boolean = false,
    val quietStartHour: Int = 22,
    val quietEndHour: Int = 7,
    val themeMode: ThemeMode = ThemeMode.System,
    val dynamicColor: Boolean = false,
    val pureBlack: Boolean = false,
    val use24Hour: Boolean = false,
    val temperatureUnit: TemperatureUnit = TemperatureUnit.Celsius,
    val dateOrder: DateOrder = DateOrder.System,
    val navigationMode: NavigationMode = NavigationMode.Sections,
    val includeTicketsInBackup: Boolean = false,
    val legacyImportHandled: Boolean = false,
    val recentFlights: List<String> = emptyList(),
) {
    val apiConfig: ApiConfig
        get() {
            val (base, key) = when (provider) {
                ApiProvider.Public -> BuildConfig.DEFAULT_API_BASE_URL to null
                ApiProvider.SelfHosted -> selfHostedUrl.trim() to null
                ApiProvider.Direct -> directUrl.trim() to directKey.trim().takeIf { it.isNotEmpty() }
            }
            return ApiConfig(provider, base, key).withTrailingSlash()
        }
}

private val Context.airoDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "airo_settings",
)

/**
 * Typed, process-wide settings. Keys live in one object so a writer and a
 * reader can never disagree about the type (the old app's interval slider did
 * exactly that), and every derived value is computed once.
 */
class SettingsRepository(context: Context) {
    private val dataStore = context.applicationContext.airoDataStore

    private object Keys {
        val provider = stringPreferencesKey("api_provider")
        val selfHostedUrl = stringPreferencesKey("api_self_url")
        val directUrl = stringPreferencesKey("api_direct_url")
        val directKey = stringPreferencesKey("api_direct_key")

        val refreshMode = stringPreferencesKey("refresh_mode")
        val fixedInterval = intPreferencesKey("refresh_fixed_hours")

        val alertsEnabled = booleanPreferencesKey("alerts_enabled")
        val leadHours = intPreferencesKey("alerts_lead_hours")
        val changeAlerts = booleanPreferencesKey("change_alerts")
        val quietHoursEnabled = booleanPreferencesKey("quiet_hours_enabled")
        val quietStart = intPreferencesKey("quiet_start")
        val quietEnd = intPreferencesKey("quiet_end")

        val themeMode = stringPreferencesKey("theme_mode")
        val dynamicColor = booleanPreferencesKey("dynamic_color")
        val pureBlack = booleanPreferencesKey("pure_black")
        val use24Hour = booleanPreferencesKey("use_24h")
        val temperatureUnit = stringPreferencesKey("temperature_unit")
        val dateOrder = stringPreferencesKey("date_order")
        val navigationMode = stringPreferencesKey("navigation_mode")

        val includeTickets = booleanPreferencesKey("backup_tickets")
        val legacyImportHandled = booleanPreferencesKey("legacy_import_handled")
        val recentFlights = stringPreferencesKey("recent_flights")

        val lastRefresh = stringPreferencesKey("last_refresh")
        val nextRefresh = stringPreferencesKey("next_refresh")
        val workerStatus = stringPreferencesKey("worker_status")
    }

    val settings: Flow<Settings> = dataStore.data.map { prefs ->
        Settings(
            provider = ApiProvider.fromRaw(prefs[Keys.provider]),
            selfHostedUrl = prefs[Keys.selfHostedUrl] ?: BuildConfig.DEFAULT_API_BASE_URL,
            directUrl = prefs[Keys.directUrl] ?: "https://aerodatabox.p.rapidapi.com/",
            directKey = prefs[Keys.directKey].orEmpty(),
            refreshMode = if (prefs[Keys.refreshMode] == "fixed") RefreshMode.Fixed else RefreshMode.Adaptive,
            fixedIntervalHours = (prefs[Keys.fixedInterval] ?: 12).coerceIn(1, 168),
            alertsEnabled = prefs[Keys.alertsEnabled] ?: true,
            leadHours = (prefs[Keys.leadHours] ?: 6).coerceIn(1, 72),
            changeAlerts = prefs[Keys.changeAlerts] ?: true,
            quietHoursEnabled = prefs[Keys.quietHoursEnabled] ?: false,
            quietStartHour = (prefs[Keys.quietStart] ?: 22).coerceIn(0, 23),
            quietEndHour = (prefs[Keys.quietEnd] ?: 7).coerceIn(0, 23),
            themeMode = when (prefs[Keys.themeMode]) {
                "light" -> ThemeMode.Light
                "dark" -> ThemeMode.Dark
                else -> ThemeMode.System
            },
            dynamicColor = prefs[Keys.dynamicColor] ?: false,
            pureBlack = prefs[Keys.pureBlack] ?: false,
            use24Hour = prefs[Keys.use24Hour] ?: false,
            temperatureUnit = if (prefs[Keys.temperatureUnit] == "f") {
                TemperatureUnit.Fahrenheit
            } else {
                TemperatureUnit.Celsius
            },
            dateOrder = when (prefs[Keys.dateOrder]) {
                "dmy" -> DateOrder.DayMonthYear
                "mdy" -> DateOrder.MonthDayYear
                else -> DateOrder.System
            },
            navigationMode = when (prefs[Keys.navigationMode]) {
                "flights" -> NavigationMode.Flights
                "tabs" -> NavigationMode.Tabs
                else -> NavigationMode.Sections
            },
            includeTicketsInBackup = prefs[Keys.includeTickets] ?: false,
            legacyImportHandled = prefs[Keys.legacyImportHandled] ?: false,
            recentFlights = prefs[Keys.recentFlights]
                .orEmpty()
                .split("|")
                .map { it.trim() }
                .filter { it.isNotEmpty() },
        )
    }

    val apiConfig: Flow<ApiConfig> = settings.map { it.apiConfig }
    val lastRefresh: Flow<Instant?> = dataStore.data.map {
        it[Keys.lastRefresh]?.let(::parseInstant)
    }
    val nextRefresh: Flow<Instant?> = dataStore.data.map {
        it[Keys.nextRefresh]?.let(::parseInstant)
    }
    val workerStatus: Flow<String> = dataStore.data.map { it[Keys.workerStatus].orEmpty() }

    suspend fun current(): Settings = settings.first()

    suspend fun setProvider(provider: ApiProvider) =
        edit(Keys.provider, ApiProvider.toRaw(provider))

    suspend fun setSelfHostedUrl(url: String) = edit(Keys.selfHostedUrl, url.trim())

    suspend fun setDirectUrl(url: String) = edit(Keys.directUrl, url.trim())

    suspend fun setDirectKey(key: String) = edit(Keys.directKey, key.trim())

    suspend fun setRefreshMode(mode: RefreshMode) =
        edit(Keys.refreshMode, if (mode == RefreshMode.Fixed) "fixed" else "adaptive")

    suspend fun setFixedIntervalHours(hours: Int) =
        dataStore.edit { it[Keys.fixedInterval] = hours.coerceIn(1, 168) }

    suspend fun setAlertsEnabled(enabled: Boolean) = edit(Keys.alertsEnabled, enabled)

    suspend fun setLeadHours(hours: Int) =
        dataStore.edit { it[Keys.leadHours] = hours.coerceIn(1, 72) }

    suspend fun setChangeAlerts(enabled: Boolean) = edit(Keys.changeAlerts, enabled)

    suspend fun setQuietHours(enabled: Boolean, startHour: Int? = null, endHour: Int? = null) {
        dataStore.edit { prefs ->
            prefs[Keys.quietHoursEnabled] = enabled
            startHour?.let { prefs[Keys.quietStart] = it.coerceIn(0, 23) }
            endHour?.let { prefs[Keys.quietEnd] = it.coerceIn(0, 23) }
        }
    }

    suspend fun setThemeMode(mode: ThemeMode) = edit(
        Keys.themeMode,
        when (mode) {
            ThemeMode.System -> "system"
            ThemeMode.Light -> "light"
            ThemeMode.Dark -> "dark"
        },
    )

    suspend fun setDynamicColor(enabled: Boolean) = edit(Keys.dynamicColor, enabled)

    suspend fun setPureBlack(enabled: Boolean) = edit(Keys.pureBlack, enabled)

    suspend fun setUse24Hour(enabled: Boolean) = edit(Keys.use24Hour, enabled)

    suspend fun setTemperatureUnit(unit: TemperatureUnit) =
        edit(Keys.temperatureUnit, if (unit == TemperatureUnit.Fahrenheit) "f" else "c")

    suspend fun setDateOrder(order: DateOrder) = edit(
        Keys.dateOrder,
        when (order) {
            DateOrder.System -> "system"
            DateOrder.DayMonthYear -> "dmy"
            DateOrder.MonthDayYear -> "mdy"
        },
    )

    suspend fun setNavigationMode(value: NavigationMode) = edit(
        Keys.navigationMode,
        when (value) {
            NavigationMode.Sections -> "sections"
            NavigationMode.Flights -> "flights"
            NavigationMode.Tabs -> "tabs"
        },
    )

    suspend fun setIncludeTicketsInBackup(enabled: Boolean) = edit(Keys.includeTickets, enabled)

    suspend fun markLegacyImportHandled() = edit(Keys.legacyImportHandled, true)

    suspend fun addRecentFlight(number: String) {
        val normalized = number.trim().uppercase().replace(" ", "").replace("-", "")
        if (normalized.isBlank()) return
        dataStore.edit { prefs ->
            val current = prefs[Keys.recentFlights]
                .orEmpty()
                .split("|")
                .map { it.trim() }
                .filter { it.isNotEmpty() }
            val updated = (listOf(normalized) + current)
                .distinct()
                .take(MAX_RECENT_FLIGHTS)
            prefs[Keys.recentFlights] = updated.joinToString("|")
        }
    }

    suspend fun markRefreshed(at: Instant = Instant.now()) =
        edit(Keys.lastRefresh, at.toString())

    suspend fun markScheduled(at: Instant?) {
        dataStore.edit { prefs ->
            if (at == null) prefs.remove(Keys.nextRefresh) else prefs[Keys.nextRefresh] = at.toString()
        }
    }

    suspend fun setWorkerStatus(status: String) = edit(Keys.workerStatus, status)

    private suspend fun <T> edit(key: Preferences.Key<T>, value: T) {
        dataStore.edit { it[key] = value }
    }

    companion object {
        private const val MAX_RECENT_FLIGHTS = 6

        fun parseInstant(value: String?): Instant? {
            if (value.isNullOrBlank()) return null
            return runCatching { Instant.parse(value) }.getOrNull()
        }
    }
}
