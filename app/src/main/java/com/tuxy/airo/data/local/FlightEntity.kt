package com.tuxy.airo.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.tuxy.airo.core.model.Aircraft
import com.tuxy.airo.core.model.Airline
import com.tuxy.airo.core.model.Airport
import com.tuxy.airo.core.model.BarcodeFormat
import com.tuxy.airo.core.model.BoardingPassParser
import com.tuxy.airo.core.model.Flight
import com.tuxy.airo.core.model.FlightStatus
import com.tuxy.airo.core.model.LivePosition
import java.time.Instant

/**
 * Room row. Every time is an epoch millisecond so the database is timezone
 * independent; the airport zone ids reconstruct local wall-clock times.
 */
@Entity(
    tableName = "flights",
    indices = [
        Index(value = ["callSign", "scheduledDepartureUtc"], unique = true),
        Index(value = ["scheduledDepartureUtc"]),
    ],
)
data class FlightEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val callSign: String = "",
    val airlineName: String = "",
    val airlineIata: String = "",
    val airlineIcao: String = "",

    val originIata: String = "",
    val originIcao: String = "",
    val originName: String = "",
    val originCity: String = "",
    val originCountry: String = "",
    val originLat: Double? = null,
    val originLon: Double? = null,
    val originTimezone: String = "UTC",

    val destinationIata: String = "",
    val destinationIcao: String = "",
    val destinationName: String = "",
    val destinationCity: String = "",
    val destinationCountry: String = "",
    val destinationLat: Double? = null,
    val destinationLon: Double? = null,
    val destinationTimezone: String = "UTC",

    val scheduledDepartureUtc: Long,
    val scheduledArrivalUtc: Long,
    val revisedDepartureUtc: Long? = null,
    val revisedArrivalUtc: Long? = null,
    val predictedDepartureUtc: Long? = null,
    val predictedArrivalUtc: Long? = null,
    val runwayDepartureUtc: Long? = null,
    val runwayArrivalUtc: Long? = null,

    val status: String = FlightStatus.Unknown.name,
    val statusUpdatedUtc: Long? = null,

    val departureTerminal: String = "",
    val departureGate: String = "",
    val checkInDesk: String = "",
    val departureRunway: String = "",
    val arrivalTerminal: String = "",
    val arrivalGate: String = "",
    val baggageBelt: String = "",
    val arrivalRunway: String = "",

    val aircraftModel: String = "",
    val aircraftRegistration: String = "",
    val aircraftPhotoUrl: String = "",
    val aircraftPhotoAuthor: String = "",
    val aircraftPhotoAuthorUrl: String = "",
    val aircraftPhotoLicense: String = "",

    val liveLat: Double? = null,
    val liveLon: Double? = null,
    val liveAltitudeM: Double? = null,
    val liveGroundSpeedKmh: Double? = null,
    val liveTrackDeg: Double? = null,
    val liveReportedAtUtc: Long? = null,

    val distanceKm: Double? = null,
    val ticketRaw: String = "",
    val ticketFormat: String = BarcodeFormat.Unknown.name,

    val createdAtUtc: Long = System.currentTimeMillis(),
    val lastRefreshedUtc: Long? = null,
    val isFriendOrFamily: Boolean = false,
) {
    fun toDomain(): Flight {
        val boardingPass = ticketRaw
            .takeIf { it.isNotBlank() }
            ?.let { raw ->
                BoardingPassParser.parse(
                    rawInput = raw,
                    format = BarcodeFormat.valueOf(
                        runCatching { ticketFormat }.getOrDefault(BarcodeFormat.Unknown.name),
                    ),
                )
            }

        val origin = Airport(
            iata = originIata,
            icao = originIcao,
            name = originName,
            city = originCity,
            countryCode = originCountry,
            latitude = originLat,
            longitude = originLon,
            timeZoneId = originTimezone,
        )
        val destination = Airport(
            iata = destinationIata,
            icao = destinationIcao,
            name = destinationName,
            city = destinationCity,
            countryCode = destinationCountry,
            latitude = destinationLat,
            longitude = destinationLon,
            timeZoneId = destinationTimezone,
        )

        return Flight(
            id = id,
            callSign = callSign,
            airline = Airline(iata = airlineIata, icao = airlineIcao, name = airlineName),
            origin = origin,
            destination = destination,
            scheduledDeparture = Instant.ofEpochMilli(scheduledDepartureUtc),
            scheduledArrival = Instant.ofEpochMilli(scheduledArrivalUtc),
            revisedDeparture = revisedDepartureUtc?.let(Instant::ofEpochMilli),
            revisedArrival = revisedArrivalUtc?.let(Instant::ofEpochMilli),
            predictedDeparture = predictedDepartureUtc?.let(Instant::ofEpochMilli),
            predictedArrival = predictedArrivalUtc?.let(Instant::ofEpochMilli),
            runwayDeparture = runwayDepartureUtc?.let(Instant::ofEpochMilli),
            runwayArrival = runwayArrivalUtc?.let(Instant::ofEpochMilli),
            status = runCatching { FlightStatus.valueOf(status) }.getOrDefault(FlightStatus.Unknown),
            statusUpdatedAt = statusUpdatedUtc?.let(Instant::ofEpochMilli),
            departureTerminal = departureTerminal,
            departureGate = departureGate,
            checkInDesk = checkInDesk,
            departureRunway = departureRunway,
            arrivalTerminal = arrivalTerminal,
            arrivalGate = arrivalGate,
            baggageBelt = baggageBelt,
            arrivalRunway = arrivalRunway,
            aircraft = Aircraft(
                model = aircraftModel,
                registration = aircraftRegistration,
                photoUrl = aircraftPhotoUrl,
                photoAuthor = aircraftPhotoAuthor,
                photoAuthorUrl = aircraftPhotoAuthorUrl,
                photoLicense = aircraftPhotoLicense,
            ).takeIf { it.model.isNotBlank() || it.registration.isNotBlank() || it.hasPhoto },
            live = if (liveLat != null && liveLon != null) {
                LivePosition(
                    latitude = liveLat,
                    longitude = liveLon,
                    altitudeMeters = liveAltitudeM,
                    groundSpeedKmh = liveGroundSpeedKmh,
                    trackDegrees = liveTrackDeg,
                    reportedAt = liveReportedAtUtc?.let(Instant::ofEpochMilli),
                )
            } else {
                null
            },
            distanceKm = distanceKm,
            boardingPass = boardingPass,
            createdAt = Instant.ofEpochMilli(createdAtUtc),
            lastRefreshedAt = lastRefreshedUtc?.let(Instant::ofEpochMilli),
            isFriendOrFamily = isFriendOrFamily,
        )
    }
}

/** Query row used by the legacy importer before a full flight is built. */
data class LegacyFlightRow(
    val entity: FlightEntity,
    val ticket: String,
)
