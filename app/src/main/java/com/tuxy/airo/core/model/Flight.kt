package com.tuxy.airo.core.model

import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit

/**
 * The domain flight. Times are stored as absolute instants; airport time zones
 * turn them into the local wall-clock times a traveller actually sees.
 */
data class Flight(
    val id: Long = 0,
    val callSign: String = "",
    val airline: Airline = Airline(),
    val origin: Airport = Airport(),
    val destination: Airport = Airport(),
    val scheduledDeparture: Instant = Instant.EPOCH,
    val scheduledArrival: Instant = Instant.EPOCH,
    val revisedDeparture: Instant? = null,
    val revisedArrival: Instant? = null,
    val predictedDeparture: Instant? = null,
    val predictedArrival: Instant? = null,
    val runwayDeparture: Instant? = null,
    val runwayArrival: Instant? = null,
    val status: FlightStatus = FlightStatus.Unknown,
    val statusUpdatedAt: Instant? = null,
    val departureTerminal: String = "",
    val departureGate: String = "",
    val checkInDesk: String = "",
    val departureRunway: String = "",
    val arrivalTerminal: String = "",
    val arrivalGate: String = "",
    val baggageBelt: String = "",
    val arrivalRunway: String = "",
    val aircraft: Aircraft? = null,
    val live: LivePosition? = null,
    val distanceKm: Double? = null,
    val boardingPass: BoardingPass? = null,
    val createdAt: Instant = Instant.EPOCH,
    val lastRefreshedAt: Instant? = null,
    val isFriendOrFamily: Boolean = false,
) {
    /** Estimated or actual departure. Runway movement wins once it happens. */
    val effectiveDeparture: Instant
        get() = runwayDeparture ?: revisedDeparture ?: predictedDeparture ?: scheduledDeparture

    val effectiveArrival: Instant
        get() = runwayArrival ?: revisedArrival ?: predictedArrival ?: scheduledArrival

    val estimatedDeparture: Instant
        get() = runwayDeparture ?: revisedDeparture ?: predictedDeparture ?: scheduledDeparture

    val estimatedArrival: Instant
        get() = runwayArrival ?: revisedArrival ?: predictedArrival ?: scheduledArrival

    val effectiveDuration: Duration
        get() = Duration.between(effectiveDeparture, effectiveArrival).let {
            if (it.isNegative || it.isZero) {
                Duration.between(scheduledDeparture, scheduledArrival).coerceAtLeast(Duration.ofMinutes(1))
            } else {
                it
            }
        }

    val localDeparture: ZonedDateTime
        get() = origin.localTime(effectiveDeparture)

    val localArrival: ZonedDateTime
        get() = destination.localTime(effectiveArrival)

    val scheduledLocalDeparture: ZonedDateTime
        get() = origin.localTime(scheduledDeparture)

    val scheduledLocalArrival: ZonedDateTime
        get() = destination.localTime(scheduledArrival)

    /** Calendar date at the origin, used for grouping. */
    val departureDate: LocalDate
        get() = scheduledLocalDeparture.toLocalDate()

    val routeLabel: String
        get() = "${origin.iata.ifBlank { "???" }} → ${destination.iata.ifBlank { "???" }}"

    val hasCoordinates: Boolean
        get() = origin.hasCoordinates && destination.hasCoordinates

    val hasLivePosition: Boolean
        get() = live?.hasFix == true

    val hasKnownStatus: Boolean
        get() = status != FlightStatus.Unknown

    val departureDelay: Duration?
        get() = if (runwayDeparture != null || revisedDeparture != null || predictedDeparture != null) {
            Duration.between(scheduledDeparture, estimatedDeparture)
        } else {
            null
        }

    val arrivalDelay: Duration?
        get() = if (runwayArrival != null || revisedArrival != null || predictedArrival != null) {
            Duration.between(scheduledArrival, estimatedArrival)
        } else {
            null
        }

    val hasScheduleChange: Boolean
        get() = (departureDelay?.abs()?.toMinutes() ?: 0) >= 5 ||
            (arrivalDelay?.abs()?.toMinutes() ?: 0) >= 5

    val isDisrupted: Boolean
        get() = status.isDisrupted || hasScheduleChange

    /** Whole-day difference between the local departure and arrival dates. */
    val arrivalDayOffset: Int
        get() = ChronoUnit.DAYS.between(
            localDeparture.toLocalDate(),
            localArrival.toLocalDate(),
        ).toInt()

    fun hasDeparted(now: Instant = Instant.now()): Boolean = !now.isBefore(effectiveDeparture)

    fun hasArrived(now: Instant = Instant.now()): Boolean = !now.isBefore(effectiveArrival)

    fun isUpcoming(now: Instant = Instant.now()): Boolean =
        effectiveArrival.isAfter(now) && status != FlightStatus.Cancelled &&
            status != FlightStatus.Diverted

    fun isFlown(now: Instant = Instant.now()): Boolean =
        !effectiveArrival.isAfter(now) && status != FlightStatus.Cancelled

    fun progress(now: Instant = Instant.now()): Float {
        if (status == FlightStatus.Cancelled) return 0f
        if (!now.isAfter(effectiveDeparture)) return 0f
        if (!now.isBefore(effectiveArrival)) return 1f
        val total = Duration.between(effectiveDeparture, effectiveArrival).toMillis()
        if (total <= 0L) return 0f
        val elapsed = Duration.between(effectiveDeparture, now).toMillis()
        return (elapsed.toDouble() / total.toDouble()).toFloat().coerceIn(0f, 1f)
    }

    fun phase(now: Instant = Instant.now()): FlightPhase {
        if (status == FlightStatus.Cancelled) return FlightPhase.Cancelled
        if (status == FlightStatus.Diverted) return FlightPhase.Diverted

        val departure = effectiveDeparture
        val arrival = effectiveArrival
        return when {
            status == FlightStatus.Arrived -> FlightPhase.Landed
            status == FlightStatus.Approaching -> FlightPhase.Landing
            status == FlightStatus.Boarding && now.isBefore(departure) -> FlightPhase.Boarding
            status == FlightStatus.GateClosed && now.isBefore(departure) -> FlightPhase.GateClosed
            status == FlightStatus.Departed || status == FlightStatus.EnRoute ->
                if (!now.isBefore(arrival.minus(Duration.ofMinutes(25)))) {
                    FlightPhase.Landing
                } else {
                    FlightPhase.EnRoute
                }
            now.isBefore(departure.minus(Duration.ofHours(2))) -> FlightPhase.Planned
            now.isBefore(departure) -> FlightPhase.CheckIn
            now.isBefore(departure.plus(Duration.ofMinutes(10))) -> FlightPhase.Departed
            now.isBefore(arrival.minus(Duration.ofMinutes(25))) -> FlightPhase.EnRoute
            now.isBefore(arrival) -> FlightPhase.Landing
            else -> FlightPhase.Landed
        }
    }

    /** A short local-time string for either end, independent of the other. */
    fun airportLocal(originEnd: Boolean): ZonedDateTime =
        if (originEnd) localDeparture else localArrival
}

private fun Duration.coerceAtLeast(minimum: Duration): Duration =
    if (this < minimum) minimum else this
