package com.tuxy.airo.core.model

import java.time.Duration
import java.time.Instant

data class Layover(
    val airport: Airport,
    val duration: Duration,
) {
    val isNegative: Boolean get() = duration.isNegative
    val isShort: Boolean get() = !isNegative && duration < Duration.ofMinutes(60)
    val isTight: Boolean get() = !isNegative && duration < Duration.ofMinutes(45)
    val isLong: Boolean get() = duration > Duration.ofHours(8)
}

/** Consecutive flights that form a self-transfer or a booked connection. */
data class Journey(
    val flights: List<Flight>,
) {
    val first: Flight get() = flights.first()
    val last: Flight get() = flights.last()
    val departure: Instant get() = first.effectiveDeparture
    val arrival: Instant get() = last.effectiveArrival
    val totalDuration: Duration get() = Duration.between(departure, arrival)
    val distanceKm: Double get() = flights.sumOf { it.distanceKm ?: 0.0 }

    val layovers: List<Layover>
        get() = flights.zipWithNext().map { (current, next) ->
            Layover(
                airport = current.destination,
                duration = Duration.between(current.effectiveArrival, next.effectiveDeparture),
            )
        }
}

/**
 * Groups flights into journeys when the next leg departs from the airport the
 * previous leg arrived at, with a plausible connection window. Independent
 * same-day flights are deliberately not grouped.
 */
object JourneyGrouper {
    private val MIN_CONNECTION: Duration = Duration.ofMinutes(20)
    private val MAX_CONNECTION: Duration = Duration.ofHours(36)

    fun group(flights: List<Flight>): List<Journey> {
        if (flights.isEmpty()) return emptyList()
        val sorted = flights.sortedBy { it.effectiveDeparture }
        val journeys = mutableListOf<MutableList<Flight>>()

        for (flight in sorted) {
            val current = journeys.lastOrNull()
            val previous = current?.lastOrNull()
            val connects = previous != null &&
                previous.destination.iata.isNotBlank() &&
                previous.destination.iata.equals(flight.origin.iata, ignoreCase = true) &&
                Duration.between(previous.effectiveArrival, flight.effectiveDeparture)
                    .let { it >= MIN_CONNECTION && it <= MAX_CONNECTION }

            if (connects) current!!.add(flight) else journeys.add(mutableListOf(flight))
        }
        return journeys.map { Journey(it.toList()) }
    }
}

data class FlightDateGroup(
    val date: java.time.LocalDate,
    val flights: List<Flight>,
)
