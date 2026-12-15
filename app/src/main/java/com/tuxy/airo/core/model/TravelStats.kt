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

data class MonthSummary(
    val year: Int,
    val month: Int,
    val flights: Int,
    val distanceKm: Double,
    val duration: Duration,
)

data class LongestFlight(
    val origin: String,
    val destination: String,
    val distanceKm: Double,
    val duration: Duration,
    val date: LocalDate,
) {
    val label: String get() = "$origin → $destination"
}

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
    /** All twelve months of [selectedYear], or empty when viewing all time. */
    val byMonth: List<MonthSummary> = emptyList(),
    val longestFlight: LongestFlight? = null,
    val domesticFlights: Int = 0,
    val internationalFlights: Int = 0,
    val busiestYear: Int? = null,
    val busiestMonth: MonthSummary? = null,
) {
    val isEmpty: Boolean get() = flights == 0

    val averageFlightDuration: Duration
        get() = if (flights > 0) {
            Duration.ofMillis(duration.toMillis() / flights)
        } else {
            Duration.ZERO
        }

    val averageDistanceKm: Double
        get() = if (flights > 0) distanceKm / flights else 0.0

    val co2PerFlightKg: Double
        get() = if (flights > 0) co2Kg / flights else 0.0

    val mostFlownRoute: RouteCount? get() = topRoutes.firstOrNull()

    val mostFlownAirline: CountedLabel? get() = topAirlines.firstOrNull()
}

object TravelStatsCalculator {

    fun calculate(
        allFlights: List<Flight>,
        now: Instant = Instant.now(),
        year: Int? = null,
    ): TravelStats {
        val allFlown = eligible(allFlights, now)
        val flown = allFlown.filter { year == null || it.departureDate.year == year }

        val byYear = allFlown
            .groupBy { it.departureDate.year }
            .map { (flightYear, flights) -> yearSummary(flightYear, flights) }
            .sortedByDescending { it.year }

        val monthly = allFlown
            .groupBy { it.departureDate.year to it.departureDate.monthValue }
            .map { (yearMonth, flights) -> monthSummary(yearMonth.first, yearMonth.second, flights) }
            .sortedWith(compareBy<MonthSummary> { it.year }.thenBy { it.month })

        val byMonth = if (year == null) {
            emptyList()
        } else {
            val monthsOfYear = monthly.filter { it.year == year }.associateBy { it.month }
            (1..12).map { month ->
                monthsOfYear[month] ?: MonthSummary(
                    year = year,
                    month = month,
                    flights = 0,
                    distanceKm = 0.0,
                    duration = Duration.ZERO,
                )
            }
        }

        if (flown.isEmpty()) {
            return TravelStats(
                selectedYear = year,
                byYear = byYear,
                byMonth = byMonth,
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

        var domesticFlights = 0
        var internationalFlights = 0
        flown.forEach { flight ->
            val originCountry = flight.origin.countryCode.trim().uppercase()
            val destinationCountry = flight.destination.countryCode.trim().uppercase()
            if (originCountry.isNotBlank() && destinationCountry.isNotBlank()) {
                if (originCountry == destinationCountry) {
                    domesticFlights++
                } else {
                    internationalFlights++
                }
            }
        }

        val longestFlight = flown
            .maxByOrNull { distances[it] ?: 0.0 }
            ?.let { flight ->
                LongestFlight(
                    origin = flight.origin.iata.ifBlank { "???" },
                    destination = flight.destination.iata.ifBlank { "???" },
                    distanceKm = distances[flight] ?: 0.0,
                    duration = flight.effectiveDuration,
                    date = flight.departureDate,
                )
            }

        val monthlyScope = if (year == null) monthly else monthly.filter { it.year == year }
        val busiestMonth = monthlyScope
            .maxWithOrNull(
                compareBy<MonthSummary> { it.flights }
                    .thenBy { it.year }
                    .thenBy { it.month },
            )

        val yearlyScope = if (year == null) byYear else byYear.filter { it.year == year }
        val busiestYear = yearlyScope.maxByOrNull { it.flights }?.year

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
            byYear = byYear,
            selectedYear = year,
            byMonth = byMonth,
            longestFlight = longestFlight,
            domesticFlights = domesticFlights,
            internationalFlights = internationalFlights,
            busiestYear = busiestYear,
            busiestMonth = busiestMonth,
        )
    }

    /** Flights that count towards the traveller's own journey stats. */
    private fun eligible(allFlights: List<Flight>, now: Instant): List<Flight> =
        allFlights.filter {
            it.isFlown(now) &&
                it.status != FlightStatus.Cancelled &&
                !it.isFriendOrFamily
        }

    private fun distanceKm(flight: Flight): Double =
        flight.distanceKm?.takeIf { it > 0 }
            ?: Geo.distanceKm(
                flight.origin.latitude,
                flight.origin.longitude,
                flight.destination.latitude,
                flight.destination.longitude,
            )
            ?: 0.0

    private fun durationOf(flights: List<Flight>): Duration =
        flights.fold(Duration.ZERO) { acc, flight -> acc.plus(flight.effectiveDuration) }

    private fun yearSummary(year: Int, flights: List<Flight>): YearSummary = YearSummary(
        year = year,
        flights = flights.size,
        distanceKm = flights.sumOf(::distanceKm),
        duration = durationOf(flights),
    )

    private fun monthSummary(year: Int, month: Int, flights: List<Flight>): MonthSummary =
        MonthSummary(
            year = year,
            month = month,
            flights = flights.size,
            distanceKm = flights.sumOf(::distanceKm),
            duration = durationOf(flights),
        )

    fun currentYear(): Int = LocalDate.now().year
}
