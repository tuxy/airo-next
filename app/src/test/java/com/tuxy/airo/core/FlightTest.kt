package com.tuxy.airo.core

import com.tuxy.airo.core.model.FlightPhase
import com.tuxy.airo.core.model.FlightStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class FlightTest {

    private val departure = Instant.parse("2026-12-10T04:45:00Z")
    private val arrival = Instant.parse("2026-12-10T19:10:00Z")

    @Test
    fun `phase follows the effective timeline`() {
        val flight = TestFlights.flight(
            departure = departure,
            arrival = arrival,
        )
        assertEquals(FlightPhase.Planned, flight.phase(departure.minusSeconds(7 * 3600)))
        assertEquals(FlightPhase.CheckIn, flight.phase(departure.minusSeconds(60 * 60)))
        assertEquals(FlightPhase.EnRoute, flight.phase(departure.plusSeconds(2 * 3600)))
        assertEquals(FlightPhase.Landing, flight.phase(arrival.minusSeconds(10 * 60)))
        assertEquals(FlightPhase.Landed, flight.phase(arrival.plusSeconds(60)))
    }

    @Test
    fun `cancelled overrides the timeline`() {
        val flight = TestFlights.flight(status = FlightStatus.Cancelled)
        assertEquals(FlightPhase.Cancelled, flight.phase(departure.plusSeconds(3600)))
    }

    @Test
    fun `progress is bounded and linear`() {
        val flight = TestFlights.flight(departure = departure, arrival = arrival)
        assertEquals(0f, flight.progress(departure.minusSeconds(3600)), 0.0001f)
        val halfway = departure.plusMillis(
            (arrival.toEpochMilli() - departure.toEpochMilli()) / 2,
        )
        assertEquals(0.5f, flight.progress(halfway), 0.01f)
        assertEquals(1f, flight.progress(arrival.plusSeconds(1)), 0.0001f)
    }

    @Test
    fun `revised and runway times win over scheduled`() {
        val revised = departure.plusSeconds(30 * 60)
        val runway = departure.plusSeconds(45 * 60)
        val flight = TestFlights.flight(departure = departure, arrival = arrival).copy(
            revisedDeparture = revised,
            runwayDeparture = runway,
        )
        assertEquals(runway, flight.effectiveDeparture)
        assertEquals(runway, flight.estimatedDeparture)
        assertEquals(2700L, java.time.Duration.between(departure, flight.estimatedDeparture).seconds)
    }

    @Test
    fun `local times use each airport zone`() {
        val flight = TestFlights.flight(departure = departure, arrival = arrival)
        assertEquals("Asia/Singapore", flight.localDeparture.zone.id)
        assertEquals(12, flight.localDeparture.hour)
        assertEquals("Europe/London", flight.localArrival.zone.id)
        assertEquals(19, flight.localArrival.hour)
        assertEquals(0, flight.arrivalDayOffset)
    }

    @Test
    fun `upcoming and flown are mutually exclusive around arrival`() {
        val flight = TestFlights.flight(departure = departure, arrival = arrival)
        assertTrue(flight.isUpcoming(departure))
        assertTrue(!flight.isFlown(departure))
        assertTrue(flight.isFlown(arrival))
        assertTrue(!flight.isUpcoming(arrival))
    }
}
