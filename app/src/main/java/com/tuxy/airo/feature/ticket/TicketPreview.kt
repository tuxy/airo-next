package com.tuxy.airo.feature.ticket

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.tooling.preview.PreviewScreenSizes
import com.tuxy.airo.core.model.Airport
import com.tuxy.airo.core.model.Flight
import com.tuxy.airo.core.model.FlightStatus
import com.tuxy.airo.data.prefs.Settings
import com.tuxy.airo.ui.theme.AiroTheme
import java.time.Instant

private val previewFlight = Flight(
    callSign = "SQ 318",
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
