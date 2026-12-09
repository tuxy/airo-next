package com.tuxy.airo.core

import com.tuxy.airo.core.model.JourneyGrouper
import com.tuxy.airo.core.model.TravelStatsCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class JourneyStatsTest {

    private val now = Instant.parse("2026-12-09T09:00:00Z")

    @Test
    fun `connecting flights form one journey`() {
        val first = TestFlights.flight(
            id = 1,
            callSign = "QF 1",
            origin = TestFlights.sfo,
            destination = TestFlights.sin,
            departure = now.minusSeconds(12 * 3600),
            arrival = now.minusSeconds(2 * 3600),
            distanceKm = 13_600.0,
        )
        val second = TestFlights.flight(
            id = 2,
            callSign = "SQ 318",
            origin = TestFlights.sin,
            destination = TestFlights.lhr,
            departure = now.plusSeconds(3600),
            arrival = now.plusSeconds(14 * 3600),
            distanceKm = 10_887.0,
        )
        val journeys = JourneyGrouper.group(listOf(first, second))
        assertEquals(1, journeys.size)
        assertEquals(2, journeys.first().flights.size)
        assertEquals(3 * 3600L, journeys.first().layovers.first().duration.seconds)
    }

    @Test
    fun `unrelated flights stay separate`() {
        val first = TestFlights.flight(id = 1, origin = TestFlights.sin, destination = TestFlights.lhr)
        val second = TestFlights.flight(
            id = 2,
            origin = TestFlights.sfo,
            destination = TestFlights.sin,
            departure = first.effectiveArrival.plusSeconds(3600),
            arrival = first.effectiveArrival.plusSeconds(8 * 3600),
        )
        assertEquals(2, JourneyGrouper.group(listOf(first, second)).size)
    }

    @Test
    fun `stats count flown legs and aggregate distance`() {
        val pastOne = TestFlights.flight(
            id = 1,
            callSign = "QF 1",
            origin = TestFlights.sfo,
            destination = TestFlights.sin,
            departure = now.minusSeconds(72 * 3600),
            arrival = now.minusSeconds(60 * 3600),
            distanceKm = 13_600.0,
        )
        val pastTwo = TestFlights.flight(
            id = 2,
            callSign = "SQ 318",
            origin = TestFlights.sin,
            destination = TestFlights.lhr,
            departure = now.minusSeconds(48 * 3600),
            arrival = now.minusSeconds(34 * 3600),
            distanceKm = 10_887.0,
        )
        val future = TestFlights.flight(
            id = 3,
            origin = TestFlights.lhr,
            destination = TestFlights.sin,
            departure = now.plusSeconds(48 * 3600),
            arrival = now.plusSeconds(62 * 3600),
        )

        val stats = TravelStatsCalculator.calculate(
            allFlights = listOf(pastOne, pastTwo, future),
            now = now,
        )
        assertEquals(2, stats.flights)
        assertEquals(24_487.0, stats.distanceKm, 0.1)
        assertEquals(3, stats.countries)
        assertEquals(3, stats.airports)
        assertTrue(stats.co2Kg > 0)
        assertTrue(stats.topRoutes.isNotEmpty())
        assertEquals(2026, stats.byYear.first().year)
    }
}
