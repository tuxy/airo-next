package com.tuxy.airo.data.remote

import com.tuxy.airo.core.model.BoardDirection
import com.tuxy.airo.core.model.BoardFlight
import com.tuxy.airo.core.model.FlightStatus
import java.time.Duration
import java.time.Instant

object BoardMapper {
    fun toDomain(
        dto: BoardResponseDto,
        airportIata: String,
        airportName: String,
        direction: BoardDirection,
        from: Instant,
        to: Instant,
    ): com.tuxy.airo.core.model.AirportBoard {
        val rows = when (direction) {
            BoardDirection.Departures -> dto.departures
            BoardDirection.Arrivals -> dto.arrivals
        }.orEmpty().filterNot {
            // A codeshare is the same metal as its operating flight; listing
            // both makes the board noisy and duplicates status/gate.
            it.codeshareStatus.equals("IsCodeshared", ignoreCase = true)
        }

        return com.tuxy.airo.core.model.AirportBoard(
            airportIata = airportIata,
            airportName = airportName,
            direction = direction,
            from = from,
            to = to,
            flights = rows.mapNotNull { row ->
                val movement = row.movement ?: return@mapNotNull null
                val airport = movement.airport ?: return@mapNotNull null
                // Prefer the provider's offset-bearing local timestamp; some
                // FIDS rows carry a misleading/duplicated UTC field.
                val scheduled = FlightMapper.parseInstant(movement.scheduledTime?.local)
                    ?: FlightMapper.parseInstant(movement.scheduledTime?.utc)
                    ?: return@mapNotNull null
                // Ignore stale rows whose scheduled movement predates the
                // board window; some FIDS rows carry a revised time from today
                // while the original movement is from yesterday.
                if (scheduled.isBefore(from.minus(Duration.ofHours(2)))) {
                    return@mapNotNull null
                }
                val parsedRevised = FlightMapper.parseInstant(movement.revisedTime?.local)
                    ?: FlightMapper.parseInstant(movement.revisedTime?.utc)
                // FIDS occasionally reports multi-hour/day revisions that are
                // data artefacts; keep the scheduled time and status rather
                // than rendering an implausible strike-through.
                val revised = parsedRevised?.takeIf { candidate ->
                    Duration.between(scheduled, candidate).abs() <= Duration.ofHours(6)
                }
                val ignoredRevised = parsedRevised?.takeIf { candidate ->
                    Duration.between(scheduled, candidate).abs() > Duration.ofHours(6)
                }
                BoardFlight(
                    number = row.number.trim(),
                    airlineName = row.airline?.name.orEmpty(),
                    airlineIata = row.airline?.iata.orEmpty(),
                    counterpartIata = airport.iata.orEmpty().uppercase(),
                    counterpartName = (airport.shortName ?: airport.name).orEmpty(),
                    counterpartCity = airport.municipalityName.orEmpty(),
                    scheduledAt = scheduled,
                    revisedAt = revised,
                    ignoredRevisedAt = ignoredRevised,
                    status = FlightStatus.fromApi(row.status),
                    terminal = movement.terminal.orEmpty(),
                    gate = movement.gate.orEmpty(),
                    checkInDesk = movement.checkInDesk.orEmpty(),
                    aircraftModel = row.aircraft?.model.orEmpty(),
                    aircraftRegistration = row.aircraft?.reg.orEmpty(),
                    isCargo = row.isCargo,
                    isCodeshare = row.codeshareStatus.equals("IsCodeshared", ignoreCase = true),
                )
            }.sortedBy { it.scheduledAt },
        )
    }
}
