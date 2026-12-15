package com.tuxy.airo.core

import com.tuxy.airo.core.model.TravelStatsCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration
import java.time.Instant

class TravelStatsMetricsTest {

    private val now = Instant.parse("2026-12-09T09:00:00Z")
    private val lax = TestFlights.sfo.copy(
        iata = "LAX",
        icao = "KLAX",
        name = "Los Angeles International",
        city = "Los Angeles",
        latitude = 33.9425,
        longitude = -118.408,
    )

    private val flights = listOf(
        TestFlights.flight(
            id = 1,
            callSign = "SQ 1",
            origin = TestFlights.sfo,
            destination = TestFlights.sin,
            departure = Instant.parse("2025-03-10T12:00:00Z"),
            arrival = Instant.parse("2025-03-11T05:00:00Z"),
            distanceKm = 13_600.0,
        ),
        TestFlights.flight(
            id = 2,
            callSign = "SQ 2",
            origin = TestFlights.sfo,
            destination = TestFlights.sin,
            departure = Instant.parse("2025-07-15T12:00:00Z"),
            arrival = Instant.parse("2025-07-16T05:00:00Z"),
            distanceKm = 13_600.0,
        ),
        TestFlights.flight(
            id = 3,
            callSign = "AA 3",
            origin = TestFlights.sfo,
            destination = lax,
            departure = Instant.parse("2025-07-20T18:00:00Z"),
            arrival = Instant.parse("2025-07-20T19:30:00Z"),
            distanceKm = 559.0,
        ),
        TestFlights.flight(
            id = 4,
            callSign = "SQ 4",
            origin = TestFlights.sin,
            destination = TestFlights.lhr,
            departure = Instant.parse("2026-02-01T12:00:00Z"),
            arrival = Instant.parse("2026-02-02T02:00:00Z"),
            distanceKm = 10_887.0,
        ),
    )

    @Test
    fun `all time metrics summarise averages longest and busiest periods`() {
        val stats = TravelStatsCalculator.calculate(flights, now = now)

        assertEquals(4, stats.flights)
        assertEquals(38_646.0, stats.distanceKm, 0.1)
        assertEquals(9_661.5, stats.averageDistanceKm, 0.1)
        assertEquals(stats.co2Kg / 4, stats.co2PerFlightKg, 0.0001)
        assertEquals(
            Duration.ofMillis(stats.duration.toMillis() / 4),
            stats.averageFlightDuration,
        )

        val longest = requireNotNull(stats.longestFlight)
        assertEquals("SFO", longest.origin)
        assertEquals("SIN", longest.destination)
        assertEquals(13_600.0, longest.distanceKm, 0.1)
        assertEquals(Duration.ofHours(17), longest.duration)

        assertEquals("SFO → SIN", stats.mostFlownRoute?.label)
        assertEquals(2, stats.mostFlownRoute?.count)
        assertEquals(1, stats.domesticFlights)
        assertEquals(3, stats.internationalFlights)
        assertEquals(2025, stats.busiestYear)
        assertEquals(2025, stats.busiestMonth?.year)
        assertEquals(7, stats.busiestMonth?.month)
        assertEquals(2, stats.busiestMonth?.flights)
        assertTrue(stats.byMonth.isEmpty())
        assertEquals(listOf(2026, 2025), stats.byYear.map { it.year })
        assertEquals(3, stats.byYear.first { it.year == 2025 }.flights)
    }

    @Test
    fun `selecting a year yields a complete month series for that year`() {
        val stats = TravelStatsCalculator.calculate(flights, now = now, year = 2025)

        assertEquals(3, stats.flights)
        assertEquals(27_759.0, stats.distanceKm, 0.1)
        assertEquals(12, stats.byMonth.size)
        assertEquals((1..12).toList(), stats.byMonth.map { it.month })
        assertEquals(1, stats.byMonth.first { it.month == 3 }.flights)
        assertEquals(2, stats.byMonth.first { it.month == 7 }.flights)
        assertEquals(0, stats.byMonth.first { it.month == 1 }.flights)
        assertEquals(2025, stats.busiestYear)
        assertEquals(7, stats.busiestMonth?.month)
        assertEquals(1, stats.domesticFlights)
        assertEquals(2, stats.internationalFlights)
        assertEquals("SFO → SIN", stats.mostFlownRoute?.label)
    }

    @Test
    fun `friend or family flights are excluded from the journey stats`() {
        val friendFlight = TestFlights.flight(
            id = 5,
            callSign = "SQ 5",
            origin = TestFlights.sin,
            destination = TestFlights.lhr,
            departure = Instant.parse("2025-08-01T12:00:00Z"),
            arrival = Instant.parse("2025-08-02T02:00:00Z"),
            distanceKm = 10_887.0,
        ).copy(isFriendOrFamily = true)

        val stats = TravelStatsCalculator.calculate(flights + friendFlight, now = now)

        assertEquals(4, stats.flights)
        assertEquals(38_646.0, stats.distanceKm, 0.1)
        assertEquals(3, stats.internationalFlights)
        assertEquals(1, stats.domesticFlights)
        assertEquals(listOf(2026, 2025), stats.byYear.map { it.year })
        assertEquals(3, stats.byYear.first { it.year == 2025 }.flights)
        assertEquals(2, stats.busiestMonth?.flights)
        assertEquals(7, stats.busiestMonth?.month)
    }

    @Test
    fun `selected year without flown flights still returns its month series`() {
        val stats = TravelStatsCalculator.calculate(flights, now = now, year = 2020)

        assertTrue(stats.isEmpty)
        assertEquals(12, stats.byMonth.size)
        assertTrue(stats.byMonth.all { it.flights == 0 })
        assertNull(stats.busiestMonth)
        assertNull(stats.busiestYear)
    }
}
