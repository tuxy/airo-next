package com.tuxy.airo.data.remote

import com.tuxy.airo.core.model.BoardDirection
import com.tuxy.airo.core.model.BoardFlight
import com.tuxy.airo.core.model.FlightStatus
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
                val scheduled = FlightMapper.parseInstant(movement.scheduledTime?.utc)
                    ?: FlightMapper.parseInstant(movement.scheduledTime?.local)
                    ?: return@mapNotNull null
                BoardFlight(
                    number = row.number.trim(),
                    airlineName = row.airline?.name.orEmpty(),
                    airlineIata = row.airline?.iata.orEmpty(),
                    counterpartIata = airport.iata.orEmpty().uppercase(),
                    counterpartName = (airport.shortName ?: airport.name).orEmpty(),
                    counterpartCity = airport.municipalityName.orEmpty(),
                    scheduledAt = scheduled,
                    revisedAt = FlightMapper.parseInstant(movement.revisedTime?.utc)
                        ?: FlightMapper.parseInstant(movement.revisedTime?.local),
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
