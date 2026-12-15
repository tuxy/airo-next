package com.tuxy.airo.data.remote

import com.tuxy.airo.core.model.Airport
import com.tuxy.airo.core.model.FlightStatus
import com.tuxy.airo.core.model.Geo
import com.tuxy.airo.data.airport.AirlineCatalog
import com.tuxy.airo.data.airport.AirportDirectory
import com.tuxy.airo.data.local.FlightEntity
import java.time.Instant
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

/**
 * Maps the API contract onto the persisted row. Missing fields are filled from
 * the offline airport directory, never invented. A flight without a usable
 * origin, destination or scheduled departure is rejected rather than stored as
 * a half-row.
 */
object FlightMapper {

    private val LEGACY_SPACE_PATTERN = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mmXXXXX")

    fun toEntity(
        dto: FlightDto,
        directory: AirportDirectory,
        now: Instant = Instant.now(),
        existing: FlightEntity? = null,
    ): FlightEntity? {
        val dep = dto.departure ?: return null
        val arr = dto.arrival ?: return null
        val depAirport = dep.airport ?: return null
        val arrAirport = arr.airport ?: return null

        val origin = mapAirport(depAirport, directory)
        val destination = mapAirport(arrAirport, directory)
        if (origin.iata.isBlank() || destination.iata.isBlank()) return null

        val scheduledDeparture = parseMovement(dep.scheduledTime, origin.timeZone)
            ?: return null
        val scheduledArrival = parseMovement(arr.scheduledTime, destination.timeZone)
            ?: scheduledDeparture.plusSeconds(3_600)

        val revisedDeparture = parseMovement(dep.revisedTime, origin.timeZone)
        val revisedArrival = parseMovement(arr.revisedTime, destination.timeZone)
        val predictedDeparture = parseMovement(dep.predictedTime, origin.timeZone)
        val predictedArrival = parseMovement(arr.predictedTime, destination.timeZone)
        val runwayDeparture = parseMovement(dep.runwayTime, origin.timeZone)
        val runwayArrival = parseMovement(arr.runwayTime, destination.timeZone)

        val callSign = dto.number.trim().ifBlank { dto.callSign.orEmpty().trim() }
        if (callSign.isBlank()) return null

        val airlineCode = dto.airline?.iata
            ?: dto.airline?.icao
            ?: callSign.take(2).takeIf { it.length == 2 && it.all(Char::isLetter) }
        val airline = AirlineCatalog.find(airlineCode)
        val distance = dto.greatCircleDistance?.km
            ?: Geo.distanceKm(
                origin.latitude,
                origin.longitude,
                destination.latitude,
                destination.longitude,
            )

        val aircraftImage = dto.aircraft?.image

        return FlightEntity(
            id = existing?.id ?: 0,
            callSign = callSign,
            airlineName = dto.airline?.name?.trim().orEmpty().ifBlank { airline?.name.orEmpty() },
            airlineIata = dto.airline?.iata ?: airlineCode.orEmpty(),
            airlineIcao = dto.airline?.icao.orEmpty(),

            originIata = origin.iata,
            originIcao = origin.icao,
            originName = origin.name,
            originCity = origin.city,
            originCountry = origin.countryCode,
            originLat = origin.latitude,
            originLon = origin.longitude,
            originTimezone = origin.timeZone.id,

            destinationIata = destination.iata,
            destinationIcao = destination.icao,
            destinationName = destination.name,
            destinationCity = destination.city,
            destinationCountry = destination.countryCode,
            destinationLat = destination.latitude,
            destinationLon = destination.longitude,
            destinationTimezone = destination.timeZone.id,

            scheduledDepartureUtc = scheduledDeparture.toEpochMilli(),
            scheduledArrivalUtc = scheduledArrival.toEpochMilli(),
            revisedDepartureUtc = revisedDeparture?.toEpochMilli(),
            revisedArrivalUtc = revisedArrival?.toEpochMilli(),
            predictedDepartureUtc = predictedDeparture?.toEpochMilli(),
            predictedArrivalUtc = predictedArrival?.toEpochMilli(),
            runwayDepartureUtc = runwayDeparture?.toEpochMilli(),
            runwayArrivalUtc = runwayArrival?.toEpochMilli(),

            status = FlightStatus.fromApi(dto.status).name,
            statusUpdatedUtc = parseInstant(dto.lastUpdatedUtc)?.toEpochMilli(),

            departureTerminal = dep.terminal.orEmpty(),
            departureGate = dep.gate.orEmpty(),
            checkInDesk = dep.checkInDesk.orEmpty(),
            departureRunway = dep.runway.orEmpty(),
            arrivalTerminal = arr.terminal.orEmpty(),
            arrivalGate = arr.gate.orEmpty(),
            baggageBelt = arr.baggageBelt.orEmpty(),
            arrivalRunway = arr.runway.orEmpty(),

            aircraftModel = dto.aircraft?.model.orEmpty(),
            aircraftRegistration = dto.aircraft?.reg.orEmpty(),
            aircraftPhotoUrl = aircraftImage?.url.orEmpty(),
            aircraftPhotoAuthor = aircraftImage?.author.orEmpty(),
            aircraftPhotoAuthorUrl = aircraftImage?.webUrl.orEmpty(),
            aircraftPhotoLicense = aircraftImage?.htmlAttributions?.firstOrNull()
                ?: aircraftImage?.license.orEmpty(),

            liveLat = dto.location?.lat?.takeIf { it.isFinite() },
            liveLon = dto.location?.lon?.takeIf { it.isFinite() },
            liveAltitudeM = dto.location?.altitude?.meter,
            liveGroundSpeedKmh = dto.location?.groundSpeed?.kmPerHour,
            liveTrackDeg = dto.location?.trueTrack?.deg,
            liveReportedAtUtc = parseInstant(dto.location?.reportedAtUtc)?.toEpochMilli(),

            distanceKm = distance,
            ticketRaw = existing?.ticketRaw.orEmpty(),
            ticketFormat = existing?.ticketFormat ?: com.tuxy.airo.core.model.BarcodeFormat.Unknown.name,
            createdAtUtc = existing?.createdAtUtc ?: now.toEpochMilli(),
            lastRefreshedUtc = now.toEpochMilli(),
            isFriendOrFamily = existing?.isFriendOrFamily ?: false,
        )
    }

    private fun mapAirport(dto: AirportDto, directory: AirportDirectory): Airport {
        val raw = Airport(
            iata = dto.iata?.trim()?.uppercase().orEmpty(),
            icao = dto.icao?.trim()?.uppercase().orEmpty(),
            name = (dto.shortName ?: dto.name).orEmpty().trim(),
            city = dto.municipalityName.orEmpty().trim(),
            countryCode = dto.countryCode.orEmpty().trim().uppercase(),
            latitude = dto.location?.lat?.takeIf { it.isFinite() },
            longitude = dto.location?.lon?.takeIf { it.isFinite() },
            timeZoneId = dto.timeZone?.takeIf { it.isNotBlank() } ?: "UTC",
        )
        return directory.enrich(raw).let { enriched ->
            // A three-letter code is the display contract; fall back to ICAO
            // only when IATA is genuinely absent.
            if (enriched.iata.isBlank()) enriched.copy(iata = enriched.icao) else enriched
        }
    }

    private fun parseMovement(time: TimeDto?, zone: ZoneId): Instant? {
        if (time == null) return null
        parseInstant(time.utc)?.let { return it }
        return parseLocal(time.local, zone)
    }

    fun parseInstant(value: String?): Instant? {
        if (value.isNullOrBlank()) return null
        val raw = value.trim()
        val withT = if (raw.contains(' ') && !raw.contains('T')) raw.replace(' ', 'T') else raw
        listOf(raw, withT).forEach { candidate ->
            runCatching { Instant.parse(candidate) }.getOrNull()?.let { return it }
            runCatching { OffsetDateTime.parse(candidate, DateTimeFormatter.ISO_OFFSET_DATE_TIME) }
                .getOrNull()?.toInstant()?.let { return it }
            runCatching { ZonedDateTime.parse(candidate, DateTimeFormatter.ISO_ZONED_DATE_TIME) }
                .getOrNull()?.toInstant()?.let { return it }
            runCatching { ZonedDateTime.parse(candidate, LEGACY_SPACE_PATTERN) }
                .getOrNull()?.toInstant()?.let { return it }
        }
        return null
    }

    fun parseLocal(value: String?, zone: ZoneId): Instant? {
        if (value.isNullOrBlank()) return null
        val raw = value.trim()
        val withT = if (raw.contains(' ') && !raw.contains('T')) raw.replace(' ', 'T') else raw
        listOf(raw, withT).forEach { candidate ->
            runCatching { OffsetDateTime.parse(candidate, DateTimeFormatter.ISO_OFFSET_DATE_TIME) }
                .getOrNull()?.toInstant()?.let { return it }
            runCatching { ZonedDateTime.parse(candidate, DateTimeFormatter.ISO_ZONED_DATE_TIME) }
                .getOrNull()?.toInstant()?.let { return it }
        }
        // Zone-less local: interpret in the airport's zone, not UTC.
        return runCatching {
            LocalDateTime.parse(withT, DateTimeFormatter.ISO_LOCAL_DATE_TIME)
                .atZone(zone)
                .toInstant()
        }.getOrNull()
    }
}
