package com.tuxy.airo.data

import com.tuxy.airo.core.model.FlightStatus
import com.tuxy.airo.data.remote.FlightMapper
import com.tuxy.airo.data.remote.normalizeFlightNumber
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant
import java.time.ZoneId

class FlightMapperTest {

    @Test
    fun `parses UTC and offset timestamps`() {
        assertEquals(
            Instant.parse("2026-12-10T04:45:00Z"),
            FlightMapper.parseInstant("2026-12-10 04:45Z"),
        )
        assertEquals(
            Instant.parse("2026-12-10T04:45:00Z"),
            FlightMapper.parseLocal("2026-12-10 12:45+08:00", ZoneId.of("Asia/Singapore")),
        )
    }

    @Test
    fun `zone-less local time uses the airport zone`() {
        assertEquals(
            Instant.parse("2026-12-10T04:45:00Z"),
            FlightMapper.parseLocal("2026-12-10T12:45:00", ZoneId.of("Asia/Singapore")),
        )
        assertNull(FlightMapper.parseLocal(null, ZoneId.of("UTC")))
        assertNull(FlightMapper.parseInstant("not a date"))
    }

    @Test
    fun `normalises flight numbers`() {
        assertEquals("SQ318", normalizeFlightNumber("SQ 318"))
        assertEquals("SQ318", normalizeFlightNumber(" sq-318 "))
        assertEquals("BA15", normalizeFlightNumber("BA15"))
    }

    @Test
    fun `status parsing is spelling tolerant`() {
        assertEquals(FlightStatus.Cancelled, FlightStatus.fromApi("Canceled"))
        assertEquals(FlightStatus.Cancelled, FlightStatus.fromApi("cancelled"))
        assertEquals(FlightStatus.EnRoute, FlightStatus.fromApi("EnRoute"))
        assertEquals(FlightStatus.Unknown, FlightStatus.fromApi(null))
    }
}
