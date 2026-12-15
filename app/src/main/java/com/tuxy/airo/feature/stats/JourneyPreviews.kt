package com.tuxy.airo.feature.stats

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.tooling.preview.PreviewScreenSizes
import androidx.compose.ui.unit.dp
import com.tuxy.airo.core.model.CountedLabel
import com.tuxy.airo.core.model.LongestFlight
import com.tuxy.airo.core.model.MonthSummary
import com.tuxy.airo.core.model.RouteCount
import com.tuxy.airo.core.model.TravelStats
import com.tuxy.airo.core.model.YearSummary
import com.tuxy.airo.ui.theme.AiroTheme
import java.time.Duration
import java.time.LocalDate

private val previewStats = TravelStats(
    flights = 42,
    distanceKm = 187_430.0,
    duration = Duration.ofHours(214),
    co2Kg = 28_400.0,
    airports = 17,
    countries = 11,
    airlines = 9,
    topAirlines = listOf(
        CountedLabel("Singapore Airlines", "SQ", 14),
        CountedLabel("Qantas", "QF", 8),
        CountedLabel("British Airways", "BA", 6),
    ),
    topAirports = listOf(
        CountedLabel("Singapore Changi", "SIN", 18),
        CountedLabel("London Heathrow", "LHR", 11),
    ),
    topRoutes = listOf(
        RouteCount("SIN", "LHR", 6, 10888.0),
        RouteCount("SIN", "SYD", 4, 6300.0),
    ),
    byYear = listOf(
        YearSummary(2024, 9, 41_000.0, Duration.ofHours(48)),
        YearSummary(2025, 14, 61_000.0, Duration.ofHours(72)),
        YearSummary(2026, 19, 85_430.0, Duration.ofHours(94)),
    ),
    selectedYear = null,
    byMonth = listOf(
        MonthSummary(2026, 1, 2, 20_000.0, Duration.ofHours(24)),
        MonthSummary(2026, 6, 5, 41_000.0, Duration.ofHours(49)),
    ),
    longestFlight = LongestFlight("SIN", "LHR", 10_888.0, Duration.ofHours(14), LocalDate.of(2026, 12, 16)),
    domesticFlights = 8,
    internationalFlights = 34,
    busiestYear = 2026,
    busiestMonth = MonthSummary(2026, 10, 7, 22_000.0, Duration.ofHours(30)),
)

@PreviewLightDark
@PreviewScreenSizes
@Preview(name = "Journey summary compact", widthDp = 390, heightDp = 420)
@Composable
private fun JourneySummaryPreview() {
    AiroTheme(darkTheme = true) {
        Surface {
            JourneySummaryCard(
                stats = previewStats,
                selectedYear = null,
                modifier = Modifier.padding(16.dp),
            )
        }
    }
}

@PreviewLightDark
@Preview(name = "Journey numbers expanded", widthDp = 390, heightDp = 760)
@Composable
private fun JourneyNumbersPreview() {
    AiroTheme(darkTheme = true) {
        Surface {
            JourneyNumbersSection(
                stats = previewStats,
                modifier = Modifier.padding(16.dp),
            )
        }
    }
}
