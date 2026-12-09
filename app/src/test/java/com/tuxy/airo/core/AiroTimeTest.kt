package com.tuxy.airo.core

import com.tuxy.airo.core.time.AiroTime
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.util.Locale

class AiroTimeTest {
    private val locale = Locale.US
    private val sin = ZoneId.of("Asia/Singapore")

    @Test
    fun `formats 12 and 24 hour clocks`() {
        val instant = Instant.parse("2026-12-10T04:45:00Z")
        assertEquals("12:45 PM", AiroTime.formatTime(instant, sin, false, locale))
        assertEquals("12:45", AiroTime.formatTime(instant, sin, true, locale))
    }

    @Test
    fun `formats durations`() {
        assertEquals("7h 35m", AiroTime.formatDuration(Duration.ofMinutes(7 * 60 + 35)))
        assertEquals("3d 4h", AiroTime.formatDuration(Duration.ofHours(76)))
        assertEquals("45m", AiroTime.formatDuration(Duration.ofMinutes(45)))
    }

    @Test
    fun `formats time-zone offsets`() {
        assertEquals("−8:00", AiroTime.formatOffsetDifference(8 * 3600, 0))
        assertEquals("+5:30", AiroTime.formatOffsetDifference(0, 5 * 3600 + 1800))
        assertEquals("", AiroTime.formatOffsetDifference(0, 0))
    }

    @Test
    fun `countdown crosses days and hours`() {
        val now = Instant.parse("2026-12-09T09:00:00Z")
        assertEquals("1d 2h", AiroTime.formatCountdown(now.plusSeconds(26 * 3600), now))
        assertEquals("2h 30m", AiroTime.formatCountdown(now.plusSeconds(2 * 3600 + 1800), now))
        assertEquals("5m ago", AiroTime.formatAgo(Duration.ofMinutes(5)))
    }
}
