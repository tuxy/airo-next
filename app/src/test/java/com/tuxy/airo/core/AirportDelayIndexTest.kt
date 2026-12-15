package com.tuxy.airo.core

import com.tuxy.airo.core.model.AirportDelayIndexCalculator
import com.tuxy.airo.core.model.BoardFlight
import com.tuxy.airo.core.model.DelayIndexLevel
import com.tuxy.airo.core.model.FlightStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant

class AirportDelayIndexTest {

    private val base = Instant.parse("2026-12-10T10:00:00Z")

    private fun flight(
        number: String = "TT 1",
        scheduled: Instant? = base,
        revised: Instant? = null,
        status: FlightStatus = FlightStatus.Expected,
    ): BoardFlight = BoardFlight(
        number = number,
        airlineName = "Test Air",
        airlineIata = "TT",
        counterpartIata = "SIN",
        counterpartName = "Singapore",
        counterpartCity = "Singapore",
        scheduledAt = scheduled,
        revisedAt = revised,
        status = status,
    )

    private fun minutesLate(minutes: Long, scheduled: Instant = base): Instant =
        scheduled.plusSeconds(minutes * 60)

    @Test
    fun `an empty board has no delay index`() {
        assertNull(AirportDelayIndexCalculator.calculate(emptyList()))
    }

    @Test
    fun `flights without scheduled times are ignored`() {
        val flights = listOf(
            flight(number = "TT 1", scheduled = null, revised = base),
            flight(number = "TT 2", scheduled = null),
        )
        assertNull(AirportDelayIndexCalculator.calculate(flights))
    }

    @Test
    fun `an on time board scores zero and is low`() {
        val flights = listOf(
            flight(number = "TT 1", scheduled = base),
            flight(number = "TT 2", scheduled = base.plusSeconds(3600), revised = base.plusSeconds(3600)),
        )

        val index = AirportDelayIndexCalculator.calculate(flights)!!

        assertEquals(0, index.score)
        assertEquals(DelayIndexLevel.Low, index.level)
        assertEquals(2, index.assessedFlights)
        assertEquals(0, index.delayedFlights)
        assertEquals(0, index.averageDelayMinutes)
    }

    @Test
    fun `positive delays are averaged over every assessed flight`() {
        val flights = listOf(
            flight(number = "TT 1", revised = minutesLate(40)),
            flight(number = "TT 2"),
        )

        val index = AirportDelayIndexCalculator.calculate(flights)!!

        // (40 + 0) / 2 = 20 minutes on average; 20 / 3 rounds to 7.
        assertEquals(20, index.averageDelayMinutes)
        assertEquals(7, index.score)
        assertEquals(DelayIndexLevel.High, index.level)
        assertEquals(1, index.delayedFlights)
        assertEquals(2, index.assessedFlights)
    }

    @Test
    fun `early revisions count as on time and do not lower the average`() {
        val flights = listOf(
            flight(number = "TT 1", revised = minutesLate(-20)),
            flight(number = "TT 2", revised = base),
        )

        val index = AirportDelayIndexCalculator.calculate(flights)!!

        assertEquals(0, index.score)
        assertEquals(0, index.averageDelayMinutes)
        assertEquals(0, index.delayedFlights)
        assertEquals(DelayIndexLevel.Low, index.level)
    }

    @Test
    fun `five minutes late is the delayed threshold`() {
        val fourMinutes = AirportDelayIndexCalculator.calculate(
            listOf(flight(revised = minutesLate(4))),
        )!!
        val fiveMinutes = AirportDelayIndexCalculator.calculate(
            listOf(flight(revised = minutesLate(5))),
        )!!

        assertEquals(0, fourMinutes.delayedFlights)
        assertEquals(1, fiveMinutes.delayedFlights)
        assertEquals(1, fourMinutes.score)
        assertEquals(2, fiveMinutes.score)
    }

    @Test
    fun `score maps average delay onto the zero to ten scale`() {
        val tenMinutes = AirportDelayIndexCalculator.calculate(
            listOf(flight(revised = minutesLate(10))),
        )!!
        val twelveMinutes = AirportDelayIndexCalculator.calculate(
            listOf(flight(revised = minutesLate(12))),
        )!!
        val twentyMinutes = AirportDelayIndexCalculator.calculate(
            listOf(flight(revised = minutesLate(20))),
        )!!
        val thirtyMinutes = AirportDelayIndexCalculator.calculate(
            listOf(flight(revised = minutesLate(30))),
        )!!
        val extreme = AirportDelayIndexCalculator.calculate(
            listOf(flight(revised = minutesLate(400))),
        )!!

        assertEquals(3, tenMinutes.score)
        assertEquals(DelayIndexLevel.Low, tenMinutes.level)
        assertEquals(4, twelveMinutes.score)
        assertEquals(DelayIndexLevel.Moderate, twelveMinutes.level)
        assertEquals(7, twentyMinutes.score)
        assertEquals(DelayIndexLevel.High, twentyMinutes.level)
        assertEquals(10, thirtyMinutes.score)
        assertEquals(10, extreme.score)
        assertEquals(DelayIndexLevel.High, extreme.level)
    }

    @Test
    fun `ignored revisions do not affect the index`() {
        val flights = listOf(
            BoardFlight(
                number = "TT 1",
                airlineName = "Test Air",
                airlineIata = "TT",
                counterpartIata = "SIN",
                counterpartName = "Singapore",
                counterpartCity = "Singapore",
                scheduledAt = base,
                revisedAt = null,
                ignoredRevisedAt = minutesLate(300),
                status = FlightStatus.Expected,
            ),
        )

        val index = AirportDelayIndexCalculator.calculate(flights)!!

        assertEquals(0, index.score)
        assertEquals(0, index.averageDelayMinutes)
    }

    @Test
    fun `score is clamped to the scale maximum`() {
        val index = AirportDelayIndexCalculator.calculate(
            listOf(flight(revised = minutesLate(24 * 60))),
        )!!

        assertEquals(10, index.score)
        assertEquals(DelayIndexLevel.High, index.level)
    }
}
