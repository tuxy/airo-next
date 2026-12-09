package com.tuxy.airo.data.remote

/*
 * AeroDataBox airport FIDS (flight information display) response. The same
 * movement shape is used for departures and arrivals; for a departure the
 * movement airport is the destination, for an arrival it is the origin.
 */
data class BoardResponseDto(
    val departures: List<BoardFlightDto>? = null,
    val arrivals: List<BoardFlightDto>? = null,
)

data class BoardFlightDto(
    val movement: BoardMovementDto? = null,
    val number: String = "",
    val status: String? = null,
    val airline: AirlineDto? = null,
    val aircraft: AircraftDto? = null,
    val isCargo: Boolean = false,
    val codeshareStatus: String? = null,
)

data class BoardMovementDto(
    val airport: AirportDto? = null,
    val scheduledTime: TimeDto? = null,
    val revisedTime: TimeDto? = null,
    val terminal: String? = null,
    val gate: String? = null,
    val checkInDesk: String? = null,
)
