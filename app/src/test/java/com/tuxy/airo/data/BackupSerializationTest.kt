package com.tuxy.airo.data

import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import com.tuxy.airo.core.model.BarcodeFormat
import com.tuxy.airo.core.model.FlightStatus
import com.tuxy.airo.data.backup.BackupFile
import com.tuxy.airo.data.local.FlightEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupSerializationTest {

    @Test
    fun `backup round-trips through plain json`() {
        val moshi = Moshi.Builder().add(KotlinJsonAdapterFactory()).build()
        val adapter = moshi.adapter(BackupFile::class.java)

        val entity = FlightEntity(
            callSign = "SQ 318",
            airlineName = "Singapore Airlines",
            originIata = "SIN",
            destinationIata = "LHR",
            scheduledDepartureUtc = 1_797_000_000_000,
            scheduledArrivalUtc = 1_797_050_000_000,
            status = FlightStatus.Expected.name,
            ticketRaw = "M1EXAMPLE",
            ticketFormat = BarcodeFormat.Aztec.name,
        )
        val json = adapter.toJson(
            BackupFile(exportedAt = "2026-12-09T09:00:00Z", flights = listOf(entity)),
        )
        assertTrue(json.contains("\"schema\":2"))
        assertTrue(json.contains("SQ 318"))

        val parsed = adapter.fromJson(json)!!
        assertEquals(2, parsed.schema)
        assertEquals(1, parsed.flights.size)
        assertEquals("LHR", parsed.flights.first().destinationIata)
        assertEquals(BarcodeFormat.Aztec.name, parsed.flights.first().ticketFormat)
    }
}
