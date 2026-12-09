package com.tuxy.airo.core

import com.tuxy.airo.core.model.Airport
import com.tuxy.airo.core.model.Flight
import com.tuxy.airo.core.model.FlightStatus
import java.time.Instant
import java.time.ZoneId

object TestFlights {
    val sin = Airport(
        iata = "SIN",
        icao = "WSSS",
        name = "Changi",
        city = "Singapore",
        countryCode = "SG",
        latitude = 1.35019,
        longitude = 103.994,
        timeZoneId = "Asia/Singapore",
    )
    val lhr = Airport(
        iata = "LHR",
        icao = "EGLL",
        name = "Heathrow",
        city = "London",
        countryCode = "GB",
        latitude = 51.4706,
        longitude = -0.461941,
        timeZoneId = "Europe/London",
    )
    val sfo = Airport(
        iata = "SFO",
        icao = "KSFO",
        name = "San Francisco International",
        city = "San Francisco",
        countryCode = "US",
        latitude = 37.619,
        longitude = -122.375,
        timeZoneId = "America/Los_Angeles",
    )

    fun flight(
        id: Long = 1,
        callSign: String = "SQ 318",
        origin: Airport = sin,
        destination: Airport = lhr,
        departure: Instant = Instant.parse("2026-12-10T04:45:00Z"),
        arrival: Instant = Instant.parse("2026-12-10T19:10:00Z"),
        status: FlightStatus = FlightStatus.Expected,
        distanceKm: Double? = 10887.92,
    ): Flight = Flight(
        id = id,
        callSign = callSign,
        origin = origin,
        destination = destination,
        scheduledDeparture = departure,
        scheduledArrival = arrival,
        status = status,
        distanceKm = distanceKm,
        lastRefreshedAt = Instant.parse("2026-12-09T09:00:00Z"),
    )

    fun at(hoursFromNow: Long, now: Instant = Instant.parse("2026-12-09T09:00:00Z")): Instant =
        now.plusSeconds(hoursFromNow * 3600)

    fun zone(id: String): ZoneId = ZoneId.of(id)
}
