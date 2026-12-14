package com.tuxy.airo.core.model

import java.time.Instant

enum class BoardDirection(val apiValue: String) {
    Departures("Departure"),
    Arrivals("Arrival"),
}

data class BoardFlight(
    val number: String,
    val airlineName: String,
    val airlineIata: String,
    val counterpartIata: String,
    val counterpartName: String,
    val counterpartCity: String,
    val scheduledAt: Instant?,
    val revisedAt: Instant?,
    val ignoredRevisedAt: Instant? = null,
    val status: FlightStatus,
    val terminal: String = "",
    val gate: String = "",
    val checkInDesk: String = "",
    val aircraftModel: String = "",
    val aircraftRegistration: String = "",
    val isCargo: Boolean = false,
    val isCodeshare: Boolean = false,
)

data class AirportBoard(
    val airportIata: String,
    val airportName: String,
    val direction: BoardDirection,
    val from: Instant,
    val to: Instant,
    val flights: List<BoardFlight>,
)
