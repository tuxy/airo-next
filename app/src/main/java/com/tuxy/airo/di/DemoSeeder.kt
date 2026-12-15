package com.tuxy.airo.di

import com.tuxy.airo.core.model.BarcodeFormat
import com.tuxy.airo.core.model.FlightStatus
import com.tuxy.airo.data.local.FlightDao
import com.tuxy.airo.data.local.FlightEntity
import com.tuxy.airo.data.local.WalletDao
import com.tuxy.airo.data.local.WalletEntity
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/**
 * Debug-only fixture used by `adb shell am start ... --ez demo true` for visual
 * checks on real window sizes. It is never invoked in a normal launch and does
 * nothing in release builds.
 */
class DemoSeeder(
    private val dao: FlightDao,
    private val walletDao: WalletDao,
) {

    suspend fun seed() {
        val now = Instant.now()
        val sin = ZoneId.of("Asia/Singapore")
        val lhr = ZoneId.of("Europe/London")
        val departure = LocalDate.now().plusDays(1).atTime(LocalTime.of(12, 45)).atZone(sin)
        val arrival = LocalDate.now().plusDays(1).atTime(LocalTime.of(19, 10)).atZone(lhr)

        val ticket = ("M1" + "DOE/JOHN".padEnd(20) + "E" + "ABC123 ".padEnd(7) +
            "SIN" + "LHR" + "SQ" + "00318" + "344" + "Y" + "012A" + "00001" + "1" + "000")

        val existing = dao.findByKey("SQ 318", departure.toInstant().toEpochMilli())
        if (existing != null) {
            dao.updateTicket(existing.id, ticket, BarcodeFormat.Aztec.name)
        } else {
            dao.insert(
                FlightEntity(
                    callSign = "SQ 318",
                    airlineName = "Singapore Airlines",
                    airlineIata = "SQ",
                    airlineIcao = "SIA",
                    originIata = "SIN",
                    originIcao = "WSSS",
                    originName = "Changi",
                    originCity = "Singapore",
                    originCountry = "SG",
                    originLat = 1.35019,
                    originLon = 103.994,
                    originTimezone = "Asia/Singapore",
                    destinationIata = "LHR",
                    destinationIcao = "EGLL",
                    destinationName = "Heathrow",
                    destinationCity = "London",
                    destinationCountry = "GB",
                    destinationLat = 51.4706,
                    destinationLon = -0.461941,
                    destinationTimezone = "Europe/London",
                    scheduledDepartureUtc = departure.toInstant().toEpochMilli(),
                    scheduledArrivalUtc = arrival.toInstant().toEpochMilli(),
                    status = FlightStatus.Expected.name,
                    statusUpdatedUtc = now.toEpochMilli(),
                    departureTerminal = "3",
                    departureGate = "A12",
                    checkInDesk = "3",
                    aircraftModel = "Boeing 777-300ER",
                    aircraftRegistration = "9V-SWQ",
                    distanceKm = 10887.92,
                    ticketRaw = ticket,
                    ticketFormat = BarcodeFormat.Aztec.name,
                    createdAtUtc = now.toEpochMilli(),
                    lastRefreshedUtc = now.toEpochMilli(),
                ),
            )
        }

        if (walletDao.count() == 0) {
            walletDao.insert(
                WalletEntity(
                    type = "Loyalty",
                    title = "KrisFlyer",
                    subtitle = "Singapore Airlines · 8881 234 567",
                    code = "KRISFLYER:8881234567",
                    format = "QrCode",
                    createdAtUtc = now.toEpochMilli(),
                    sortOrder = 0,
                ),
            )
            walletDao.insert(
                WalletEntity(
                    type = "Membership",
                    title = "Priority Pass",
                    subtitle = "Lounge access · 1234 5678",
                    code = "PP-12345678",
                    format = "Code128",
                    createdAtUtc = now.toEpochMilli() - 1,
                    sortOrder = 1,
                ),
            )
        }

        // Second leg for a visible LHR connection in Journey/Flights.
        val jfk = ZoneId.of("America/New_York")
        val connectionDeparture = LocalDate.now().plusDays(1)
            .atTime(LocalTime.of(21, 30)).atZone(lhr)
        val connectionArrival = connectionDeparture.plusHours(8)
            .withZoneSameInstant(jfk)
        if (dao.findByKey("BA 117", connectionDeparture.toInstant().toEpochMilli()) == null) {
            dao.insert(
                FlightEntity(
                    callSign = "BA 117",
                    airlineName = "British Airways",
                    airlineIata = "BA",
                    airlineIcao = "BAW",
                    originIata = "LHR",
                    originIcao = "EGLL",
                    originName = "Heathrow",
                    originCity = "London",
                    originCountry = "GB",
                    originLat = 51.4706,
                    originLon = -0.461941,
                    originTimezone = "Europe/London",
                    destinationIata = "JFK",
                    destinationIcao = "KJFK",
                    destinationName = "John F. Kennedy",
                    destinationCity = "New York",
                    destinationCountry = "US",
                    destinationLat = 40.6413,
                    destinationLon = -73.7781,
                    destinationTimezone = "America/New_York",
                    scheduledDepartureUtc = connectionDeparture.toInstant().toEpochMilli(),
                    scheduledArrivalUtc = connectionArrival.toInstant().toEpochMilli(),
                    status = FlightStatus.Expected.name,
                    statusUpdatedUtc = now.toEpochMilli(),
                    departureTerminal = "5",
                    departureGate = "B42",
                    aircraftModel = "Boeing 777-300ER",
                    distanceKm = 5539.0,
                    createdAtUtc = now.toEpochMilli(),
                    lastRefreshedUtc = now.toEpochMilli(),
                ),
            )
        }

        seedPast(
            callSign = "QF 1",
            airline = "Qantas",
            airlineIata = "QF",
            airlineIcao = "QFA",
            from = "SYD",
            to = "SIN",
            fromName = "Kingsford Smith",
            fromCity = "Sydney",
            fromCountry = "AU",
            fromLat = -33.9461,
            fromLon = 151.177,
            fromTz = "Australia/Sydney",
            toName = "Changi",
            toCity = "Singapore",
            toCountry = "SG",
            toLat = 1.35019,
            toLon = 103.994,
            toTz = "Asia/Singapore",
            daysAgo = 70,
            durationHours = 8,
            distance = 6300.0,
        )
        seedPast(
            callSign = "VN 780",
            airline = "Vietnam Airlines",
            airlineIata = "VN",
            airlineIcao = "HVN",
            from = "SGN",
            to = "SIN",
            fromName = "Tan Son Nhat",
            fromCity = "Ho Chi Minh City",
            fromCountry = "VN",
            fromLat = 10.8188,
            fromLon = 106.652,
            fromTz = "Asia/Ho_Chi_Minh",
            toName = "Changi",
            toCity = "Singapore",
            toCountry = "SG",
            toLat = 1.35019,
            toLon = 103.994,
            toTz = "Asia/Singapore",
            daysAgo = 130,
            durationHours = 2,
            distance = 1090.0,
        )
    }

    private suspend fun seedPast(
        callSign: String,
        airline: String,
        airlineIata: String,
        airlineIcao: String,
        from: String,
        to: String,
        fromName: String,
        fromCity: String,
        fromCountry: String,
        fromLat: Double,
        fromLon: Double,
        fromTz: String,
        toName: String,
        toCity: String,
        toCountry: String,
        toLat: Double,
        toLon: Double,
        toTz: String,
        daysAgo: Long,
        durationHours: Long,
        distance: Double,
    ) {
        val fromZone = ZoneId.of(fromTz)
        val toZone = ZoneId.of(toTz)
        val departure = LocalDate.now().minusDays(daysAgo)
            .atTime(LocalTime.of(9, 30))
            .atZone(fromZone)
        val arrival = departure.plusHours(durationHours).withZoneSameInstant(toZone)
        if (dao.findByKey(callSign, departure.toInstant().toEpochMilli()) != null) return
        dao.insert(
            FlightEntity(
                callSign = callSign,
                airlineName = airline,
                airlineIata = airlineIata,
                airlineIcao = airlineIcao,
                originIata = from,
                originName = fromName,
                originCity = fromCity,
                originCountry = fromCountry,
                originLat = fromLat,
                originLon = fromLon,
                originTimezone = fromTz,
                destinationIata = to,
                destinationName = toName,
                destinationCity = toCity,
                destinationCountry = toCountry,
                destinationLat = toLat,
                destinationLon = toLon,
                destinationTimezone = toTz,
                scheduledDepartureUtc = departure.toInstant().toEpochMilli(),
                scheduledArrivalUtc = arrival.toInstant().toEpochMilli(),
                runwayDepartureUtc = departure.plusMinutes(12).toInstant().toEpochMilli(),
                runwayArrivalUtc = arrival.minusMinutes(8).toInstant().toEpochMilli(),
                status = FlightStatus.Arrived.name,
                statusUpdatedUtc = Instant.now().toEpochMilli(),
                arrivalTerminal = "1",
                baggageBelt = "12",
                aircraftModel = "Airbus A350-900",
                distanceKm = distance,
                createdAtUtc = departure.toInstant().toEpochMilli(),
                lastRefreshedUtc = Instant.now().toEpochMilli(),
            ),
        )
    }
}
