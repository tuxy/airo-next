package com.tuxy.airo.feature.ticket

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.tooling.preview.PreviewScreenSizes
import com.tuxy.airo.core.model.Airline
import com.tuxy.airo.core.model.Airport
import com.tuxy.airo.core.model.BarcodeFormat
import com.tuxy.airo.core.model.BoardingPass
import com.tuxy.airo.core.model.Flight
import com.tuxy.airo.core.model.FlightStatus
import com.tuxy.airo.data.prefs.Settings
import com.tuxy.airo.ui.theme.AiroTheme
import java.time.Instant

private val previewTicketRaw = "M1" + "DOE/JOHN".padEnd(20) + "E" + "ABC123 ".padEnd(7) +
    "SIN" + "LHR" + "SQ" + "00318" + "344" + "Y" + "012A" + "00001" + "1" + "000"

private val previewFlight = Flight(
    callSign = "SQ 318",
    airline = Airline(iata = "SQ", icao = "SIA", name = "Singapore Airlines"),
    origin = Airport(
        iata = "SIN",
        icao = "WSSS",
        name = "Changi",
        city = "Singapore",
        countryCode = "SG",
        timeZoneId = "Asia/Singapore",
    ),
    destination = Airport(
        iata = "LHR",
        icao = "EGLL",
        name = "Heathrow",
        city = "London",
        countryCode = "GB",
        timeZoneId = "Europe/London",
    ),
    scheduledDeparture = Instant.parse("2026-12-16T04:45:00Z"),
    scheduledArrival = Instant.parse("2026-12-16T19:10:00Z"),
    status = FlightStatus.Expected,
)

private val previewPass = BoardingPass(
    raw = previewTicketRaw,
    format = BarcodeFormat.Aztec,
    passengerName = "DOE/JOHN",
    bookingReference = "ABC123",
    from = "SIN",
    to = "LHR",
    carrier = "SQ",
    flightNumber = "318",
    cabin = com.tuxy.airo.core.model.CabinClass.Economy,
    seat = "12A",
)

@PreviewLightDark
@PreviewScreenSizes
@Composable
private fun TicketScreenPreview() {
    AiroTheme(darkTheme = true) {
        TicketScreen(
            flight = previewFlight,
            settings = Settings(),
            onSave = { _, _ -> },
            onRemove = {},
            onDismiss = {},
        )
    }
}

@PreviewLightDark
@Preview(name = "Ticket with boarding pass", widthDp = 390, heightDp = 840)
@Composable
private fun TicketScreenWithPassPreview() {
    AiroTheme(darkTheme = true) {
        TicketScreen(
            flight = previewFlight.copy(boardingPass = previewPass),
            settings = Settings(),
            onSave = { _, _ -> },
            onRemove = {},
            onDismiss = {},
        )
    }
}
