package com.tuxy.airo.background

import com.tuxy.airo.core.TestFlights
import com.tuxy.airo.data.prefs.RefreshMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant

class RefreshPolicyTest {
    private val now = Instant.parse("2026-12-09T09:00:00Z")

    @Test
    fun `no upcoming flights pauses the chain`() {
        val past = TestFlights.flight(
            departure = now.minusSeconds(48 * 3600),
            arrival = now.minusSeconds(36 * 3600),
        )
        assertNull(RefreshPolicy.plan(listOf(past), RefreshMode.Adaptive, 12, now).delay)
    }

    @Test
    fun `cadence tightens as departure approaches`() {
        fun delayHours(hours: Long): Long {
            val flight = TestFlights.flight(
                departure = now.plusSeconds(hours * 3600 + 60),
                arrival = now.plusSeconds((hours + 8) * 3600),
            )
            return RefreshPolicy.plan(listOf(flight), RefreshMode.Adaptive, 12, now)
                .delay!!.toMinutes()
        }
        assertEquals(15L, delayHours(0))
        assertEquals(30L, delayHours(4))
        assertEquals(120L, delayHours(20))
        assertEquals(480L, delayHours(100))
        assertEquals(1440L, delayHours(200))
    }

    @Test
    fun `active flights use a relaxed cadence`() {
        val active = TestFlights.flight(
            departure = now.minusSeconds(2 * 3600),
            arrival = now.plusSeconds(4 * 3600),
        )
        assertEquals(
            30L,
            RefreshPolicy.plan(listOf(active), RefreshMode.Adaptive, 12, now).delay!!.toMinutes(),
        )
    }

    @Test
    fun `fixed mode honours the user interval`() {
        val flight = TestFlights.flight(
            departure = now.plusSeconds(3600),
            arrival = now.plusSeconds(9 * 3600),
        )
        assertEquals(
            720L,
            RefreshPolicy.plan(listOf(flight), RefreshMode.Fixed, 12, now).delay!!.toMinutes(),
        )
    }
}
