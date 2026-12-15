package com.tuxy.airo.domain

import androidx.room.withTransaction
import com.tuxy.airo.background.ReminderScheduler
import com.tuxy.airo.core.model.BarcodeFormat
import com.tuxy.airo.core.model.Flight
import com.tuxy.airo.core.model.FlightStatus
import com.tuxy.airo.core.model.Geo
import com.tuxy.airo.data.airport.AirportDirectory
import com.tuxy.airo.data.local.AiroDatabase
import com.tuxy.airo.data.local.FlightDao
import com.tuxy.airo.data.local.FlightEntity
import com.tuxy.airo.data.prefs.SettingsRepository
import com.tuxy.airo.data.remote.ApiResult
import com.tuxy.airo.data.remote.FlightApi
import com.tuxy.airo.data.remote.FlightMapper
import com.tuxy.airo.data.remote.bestFlight
import com.tuxy.airo.data.remote.normalizeFlightNumber
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.time.Duration
import java.time.Instant
import java.time.LocalDate

sealed interface AddFlightResult {
    data class Added(val flight: Flight) : AddFlightResult
    data object Duplicate : AddFlightResult
    data object NoFlight : AddFlightResult
    data class Failure(val failure: ApiResult.Failure) : AddFlightResult
}

sealed interface RefreshResult {
    data class Updated(val flight: Flight, val change: FlightChange?) : RefreshResult
    data object NoData : RefreshResult
    data class Failure(val failure: ApiResult.Failure) : RefreshResult
}

data class RefreshSummary(
    val total: Int = 0,
    val updated: Int = 0,
    val failed: Int = 0,
    val skipped: Int = 0,
    val changes: List<FlightChange> = emptyList(),
)

/**
 * The single write path for flight data. UI, background refresh and import all
 * go through here so duplicate keys, ticket preservation and change detection
 * cannot diverge.
 */
class FlightRepository(
    private val database: AiroDatabase,
    private val dao: FlightDao,
    private val api: FlightApi,
    private val settings: SettingsRepository,
    private val directory: AirportDirectory,
    private val reminders: ReminderScheduler,
) {
    /** Set by the container after the refresh scheduler exists. */
    var onFlightsChanged: (suspend () -> Unit)? = null

    fun observeFlights(): Flow<List<Flight>> = dao.observeAll().map { rows ->
        rows.map(FlightEntity::toDomain)
    }

    fun observeFlight(id: Long): Flow<Flight?> = dao.observeById(id).map { it?.toDomain() }

    suspend fun getFlight(id: Long): Flight? = dao.getById(id)?.toDomain()

    suspend fun getAllFlights(): List<Flight> = dao.getAll().map(FlightEntity::toDomain)

    suspend fun addFlight(rawNumber: String, date: LocalDate, isFriendOrFamily: Boolean = false): AddFlightResult =
        withContext(Dispatchers.IO) {
            val number = normalizeFlightNumber(rawNumber)
            if (number.length < 3) {
                return@withContext AddFlightResult.Failure(
                    ApiResult.Failure(
                        com.tuxy.airo.data.remote.FailureKind.InvalidUrl,
                        detail = "Enter a valid flight number.",
                    ),
                )
            }

            directory.ensureLoaded()
            val config = settings.current().apiConfig
            val result = api.getFlight(number, date, config)
            if (result is ApiResult.Failure) return@withContext AddFlightResult.Failure(result)

            val dto = (result as ApiResult.Success).data.bestFlight()
                ?: return@withContext AddFlightResult.NoFlight
            val mapped = FlightMapper.toEntity(dto, directory) ?: return@withContext AddFlightResult.NoFlight

            val existing = dao.findByKey(mapped.callSign, mapped.scheduledDepartureUtc)
            if (existing != null) return@withContext AddFlightResult.Duplicate

            val id = dao.insert(mapped.copy(isFriendOrFamily = isFriendOrFamily))
            if (id == -1L) return@withContext AddFlightResult.Duplicate

            val flight = dao.getById(id)?.toDomain() ?: return@withContext AddFlightResult.NoFlight
            settings.addRecentFlight(flight.callSign)
            reminders.schedule(flight)
            onFlightsChanged?.invoke()
            AddFlightResult.Added(flight)
        }

    /**
     * Refreshes upcoming flights within the API's useful horizon. Requests are
     * sequential with a small delay: entry-level AeroDataBox plans are limited
     * to roughly one call per second, and WorkManager absorbs the duration.
     */
    suspend fun refreshAll(): RefreshSummary = withContext(Dispatchers.IO) {
        val config = settings.current().apiConfig
        val all = dao.getAll()
        val now = Instant.now()
        val horizon = now.plus(Duration.ofDays(REFRESH_HORIZON_DAYS))

        val candidates = all
            .map(FlightEntity::toDomain)
            .filter { flight ->
                val recentlyStale = flight.status in setOf(
                    FlightStatus.Departed,
                    FlightStatus.EnRoute,
                    FlightStatus.Approaching,
                ) && flight.effectiveArrival.isAfter(now.minus(Duration.ofDays(2)))
                flight.status != FlightStatus.Cancelled &&
                    (flight.effectiveArrival.isAfter(now) || recentlyStale) &&
                    flight.effectiveDeparture.isBefore(horizon)
            }

        if (candidates.isEmpty()) {
            settings.markRefreshed(now)
            return@withContext RefreshSummary(total = all.size, skipped = all.size)
        }

        var updated = 0
        var failed = 0
        val changes = mutableListOf<FlightChange>()
        val toSchedule = mutableListOf<Flight>()

        for ((index, flight) in candidates.withIndex()) {
            if (index > 0) delay(REQUEST_SPACING_MS)
            val entity = dao.getById(flight.id) ?: continue
            val result = api.getFlight(
                flightNumber = flight.callSign,
                date = flight.departureDate,
                config = config,
            )
            when (result) {
                is ApiResult.Success -> {
                    val dto = result.data.bestFlight()
                    if (dto == null) {
                        failed++
                        continue
                    }
                    val mapped = FlightMapper.toEntity(
                        dto = dto,
                        directory = directory,
                        now = Instant.now(),
                        existing = entity,
                    )
                    if (mapped == null) {
                        failed++
                        continue
                    }
                    val merged = mapsInto(mapped, entity)
                    database.withTransaction { dao.update(merged) }
                    val newDomain = merged.toDomain()
                    detectChange(entity.toDomain(), newDomain)?.let(changes::add)
                    toSchedule += newDomain
                    updated++
                }

                is ApiResult.Failure -> failed++
            }
        }

        toSchedule.forEach { reminders.schedule(it) }
        settings.markRefreshed(Instant.now())

        RefreshSummary(
            total = all.size,
            updated = updated,
            failed = failed,
            skipped = all.size - candidates.size,
            changes = changes,
        )
    }

    suspend fun refreshFlight(id: Long): RefreshResult = withContext(Dispatchers.IO) {
        val entity = dao.getById(id) ?: return@withContext RefreshResult.NoData
        val old = entity.toDomain()
        val config = settings.current().apiConfig
        when (val result = api.getFlight(old.callSign, old.departureDate, config)) {
            is ApiResult.Success -> {
                val dto = result.data.bestFlight() ?: return@withContext RefreshResult.NoData
                val mapped = FlightMapper.toEntity(
                    dto = dto,
                    directory = directory,
                    now = Instant.now(),
                    existing = entity,
                ) ?: return@withContext RefreshResult.NoData
                val merged = mapsInto(mapped, entity)
                database.withTransaction { dao.update(merged) }
                val updated = merged.toDomain()
                reminders.schedule(updated)
                RefreshResult.Updated(updated, detectChange(old, updated))
            }

            is ApiResult.Failure -> RefreshResult.Failure(result)
        }
    }

    suspend fun cleanupExpiredFriendFlights(now: Instant = Instant.now()) =
        withContext(Dispatchers.IO) {
            val expired = dao.getAll()
                .map(FlightEntity::toDomain)
                .filter {
                    it.isFriendOrFamily &&
                        !it.effectiveArrival.plus(Duration.ofHours(2)).isAfter(now)
                }
            if (expired.isNotEmpty()) {
                expired.forEach { flight ->
                    reminders.cancelFlightFromCleanup(flight)
                    dao.getById(flight.id)?.let { dao.delete(it) }
                }
                onFlightsChanged?.invoke()
            }
            // Re-arm cleanup for remaining friend flights whose arrival moved.
            dao.getAll()
                .map(FlightEntity::toDomain)
                .filter {
                    it.isFriendOrFamily &&
                        it.effectiveArrival.plus(Duration.ofHours(2)).isAfter(now)
                }
                .forEach { reminders.schedule(it) }
        }

    suspend fun deleteFlight(flight: Flight) = withContext(Dispatchers.IO) {
        val entity = dao.getById(flight.id) ?: return@withContext
        reminders.cancel(flight)
        dao.delete(entity)
        onFlightsChanged?.invoke()
    }

    suspend fun updateTicket(flightId: Long, raw: String, format: BarcodeFormat) =
        withContext(Dispatchers.IO) {
            dao.updateTicket(flightId, raw, format.name)
        }

    suspend fun clearAll() = withContext(Dispatchers.IO) {
        val flights = dao.getAll().map(FlightEntity::toDomain)
        reminders.cancelAll(flights)
        dao.deleteAll()
        onFlightsChanged?.invoke()
    }

    suspend fun testConnection(): ApiResult<Unit> =
        api.testConnection(settings.current().apiConfig)

    private fun mapsInto(mapped: FlightEntity, existing: FlightEntity): FlightEntity =
        mapped.copy(
            id = existing.id,
            ticketRaw = existing.ticketRaw,
            ticketFormat = existing.ticketFormat,
            createdAtUtc = existing.createdAtUtc,
            distanceKm = mapped.distanceKm ?: Geo.distanceKm(
                mapped.originLat,
                mapped.originLon,
                mapped.destinationLat,
                mapped.destinationLon,
            ),
        )

    internal fun detectChange(old: Flight, new: Flight): FlightChange? {
        if (old.statusUpdatedAt != null && old.statusUpdatedAt == new.statusUpdatedAt) {
            return null
        }

        val items = mutableListOf<ChangeItem>()

        if (new.hasKnownStatus && old.status != new.status) {
            items += ChangeItem.Status(old.status, new.status)
        }
        valueChange(ChangeField.Gate, old.departureGate, new.departureGate)?.let(items::add)
        valueChange(ChangeField.Terminal, old.departureTerminal, new.departureTerminal)?.let(items::add)
        valueChange(ChangeField.Baggage, old.baggageBelt, new.baggageBelt)?.let(items::add)
        valueChange(ChangeField.CheckInDesk, old.checkInDesk, new.checkInDesk)?.let(items::add)

        timeChange(
            departure = true,
            old = old.effectiveDeparture,
            new = new.effectiveDeparture,
            threshold = Duration.ofMinutes(5),
        )?.let(items::add)
        timeChange(
            departure = false,
            old = old.effectiveArrival,
            new = new.effectiveArrival,
            threshold = Duration.ofMinutes(10),
        )?.let(items::add)

        return items.takeIf { it.isNotEmpty() }?.let {
            FlightChange(
                flightId = new.id,
                callSign = new.callSign,
                originIata = new.origin.iata,
                destinationIata = new.destination.iata,
                originZone = new.origin.timeZone.id,
                destinationZone = new.destination.timeZone.id,
                items = it,
            )
        }
    }

    private fun valueChange(field: ChangeField, from: String, to: String): ChangeItem? {
        if (to.isBlank() || to == "—" || to == "---" || from == to) return null
        return ChangeItem.Value(field, from, to)
    }

    private fun timeChange(
        departure: Boolean,
        old: Instant,
        new: Instant,
        threshold: Duration,
    ): ChangeItem? {
        if (Duration.between(old, new).abs() < threshold) return null
        return ChangeItem.Time(departure, old, new)
    }

    private companion object {
        const val REFRESH_HORIZON_DAYS = 8L
        const val REQUEST_SPACING_MS = 450L
    }
}
