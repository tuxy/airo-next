package com.tuxy.airo.core.model

import java.time.Duration
import java.time.Instant
import java.time.LocalDate

data class CountedLabel(
    val label: String,
    val code: String,
    val count: Int,
)

data class RouteCount(
    val origin: String,
    val destination: String,
    val count: Int,
    val averageDistanceKm: Double,
) {
    val label: String get() = "$origin → $destination"
}

data class YearSummary(
    val year: Int,
    val flights: Int,
    val distanceKm: Double,
    val duration: Duration,
)

data class TravelStats(
    val flights: Int = 0,
    val distanceKm: Double = 0.0,
    val duration: Duration = Duration.ZERO,
    val co2Kg: Double = 0.0,
    val airports: Int = 0,
    val countries: Int = 0,
    val airlines: Int = 0,
    val topAirlines: List<CountedLabel> = emptyList(),
    val topAirports: List<CountedLabel> = emptyList(),
    val topRoutes: List<RouteCount> = emptyList(),
    val byYear: List<YearSummary> = emptyList(),
    val selectedYear: Int? = null,
) {
    val isEmpty: Boolean get() = flights == 0
}

object TravelStatsCalculator {

    fun calculate(
        allFlights: List<Flight>,
        now: Instant = Instant.now(),
        year: Int? = null,
    ): TravelStats {
        val flown = allFlights
            .filter { it.isFlown(now) && it.status != FlightStatus.Cancelled }
            .filter { year == null || it.departureDate.year == year }

        if (flown.isEmpty()) {
            return TravelStats(
                selectedYear = year,
                byYear = yearly(allFlights, now),
            )
        }

        val distances = flown.associateWith { flight ->
            flight.distanceKm?.takeIf { it > 0 }
                ?: Geo.distanceKm(
                    flight.origin.latitude,
                    flight.origin.longitude,
                    flight.destination.latitude,
                    flight.destination.longitude,
                )
                ?: 0.0
        }

        val airlineCounts = flown
            .filter { it.airline.displayName.isNotBlank() }
            .groupingBy { it.airline }
            .eachCount()
            .map { (airline, count) ->
                CountedLabel(airline.displayName, airline.iata, count)
            }
            .sortedByDescending { it.count }
            .take(5)

        val airportCounts = buildMap<String, Pair<Airport, Int>> {
            flown.forEach { flight ->
                listOf(flight.origin, flight.destination)
                    .filter { it.iata.isNotBlank() }
                    .forEach { airport ->
                        val existing = get(airport.iata)
                        put(airport.iata, airport to ((existing?.second ?: 0) + 1))
                    }
            }
        }.values
            .map { (airport, count) ->
                CountedLabel(airport.shortPlace, airport.iata, count)
            }
            .sortedByDescending { it.count }
            .take(5)

        val routes = flown
            .filter { it.origin.iata.isNotBlank() && it.destination.iata.isNotBlank() }
            .groupBy { it.origin.iata to it.destination.iata }
            .map { (route, flightsOnRoute) ->
                RouteCount(
                    origin = route.first,
                    destination = route.second,
                    count = flightsOnRoute.size,
                    averageDistanceKm = flightsOnRoute.map { distances[it] ?: 0.0 }.average(),
                )
            }
            .sortedByDescending { it.count }
            .take(5)

        val countries = flown.flatMap { listOf(it.origin.countryCode, it.destination.countryCode) }
            .filter { it.isNotBlank() }
            .toSet()
            .size

        val uniqueAirports = flown.flatMap { listOf(it.origin.iata, it.destination.iata) }
            .filter { it.isNotBlank() }
            .toSet()
            .size

        return TravelStats(
            flights = flown.size,
            distanceKm = distances.values.sum(),
            duration = flown.fold(Duration.ZERO) { acc, flight ->
                acc.plus(flight.effectiveDuration)
            },
            co2Kg = flown.sumOf { flight ->
                CarbonEstimator.estimateKg(
                    distanceKm = distances[flight] ?: 0.0,
                    cabin = flight.boardingPass?.cabin ?: CabinClass.Economy,
                )
            },
            airports = uniqueAirports,
            countries = countries,
            airlines = flown.map { it.airline.iata.ifBlank { it.airline.name } }
                .filter { it.isNotBlank() }
                .toSet()
                .size,
            topAirlines = airlineCounts,
            topAirports = airportCounts,
            topRoutes = routes,
            byYear = yearly(allFlights, now),
            selectedYear = year,
        )
    }

    private fun yearly(allFlights: List<Flight>, now: Instant): List<YearSummary> =
        allFlights
            .filter { it.isFlown(now) && it.status != FlightStatus.Cancelled }
            .groupBy { it.departureDate.year }
            .map { (year, flights) ->
                YearSummary(
                    year = year,
                    flights = flights.size,
                    distanceKm = flights.sumOf { flight ->
                        flight.distanceKm ?: Geo.distanceKm(
                            flight.origin.latitude,
                            flight.origin.longitude,
                            flight.destination.latitude,
                            flight.destination.longitude,
                        ) ?: 0.0
                    },
                    duration = flights.fold(Duration.ZERO) { acc, f -> acc.plus(f.effectiveDuration) },
                )
            }
            .sortedByDescending { it.year }

    fun currentYear(): Int = LocalDate.now().year
}
