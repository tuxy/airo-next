package com.tuxy.airo.feature.stats

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Public
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.tuxy.airo.R
import com.tuxy.airo.core.model.Flight
import com.tuxy.airo.core.model.TravelStats
import com.tuxy.airo.data.prefs.Settings
import com.tuxy.airo.ui.components.AiroCard
import com.tuxy.airo.ui.components.AiroTopBar
import com.tuxy.airo.ui.components.EmptyState
import com.tuxy.airo.ui.components.JourneyMap

@Composable
fun StatsScreen(
    stats: TravelStats,
    flights: List<Flight>,
    settings: Settings,
    selectedYear: Int?,
    onSelectYear: (Int?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val mapFlights = remember(flights, selectedYear) {
        flights.filter { flight ->
            !flight.isUpcoming() &&
                !flight.isFriendOrFamily &&
                (selectedYear == null || flight.localDeparture.year == selectedYear) &&
                flight.hasCoordinates
        }
    }
    Column(modifier.fillMaxSize()) {
        AiroTopBar(
            title = stringResource(R.string.travel_stats),
            subtitle = stringResource(R.string.travel_stats_subtitle),
        )
        // The horizontal padding lives on the items rather than the list so the
        // Moments carousel can bleed to the screen edges while every other
        // section keeps the same 16 dp gutter as before.
        LazyColumn(
            contentPadding = PaddingValues(bottom = 110.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            item("years") {
                val years = stats.byYear.map { it.year }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(horizontal = 16.dp),
                ) {
                    FilterChip(
                        selected = selectedYear == null,
                        onClick = { onSelectYear(null) },
                        label = { Text(stringResource(R.string.all_time)) },
                    )
                    years.forEach { year ->
                        FilterChip(
                            selected = selectedYear == year,
                            onClick = { onSelectYear(year) },
                            label = { Text(year.toString()) },
                        )
                    }
                }
            }

            if (stats.isEmpty) {
                item("empty") {
                    EmptyState(
                        title = stringResource(R.string.stats_empty_title),
                        body = stringResource(R.string.stats_empty_body),
                        modifier = Modifier
                            .fillParentMaxHeight(0.55f)
                            .padding(horizontal = 16.dp),
                        icon = {
                            Icon(
                                Icons.Filled.Public,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(56.dp),
                            )
                        },
                    )
                }
            } else {
                // The map now sits directly under the year filter.
                if (mapFlights.isNotEmpty()) {
                    item("map") {
                        AiroCard(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                        ) {
                            JourneyMap(
                                flights = mapFlights,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(300.dp)
                                    .clip(MaterialTheme.shapes.large),
                            )
                        }
                    }
                }
                item("summary") {
                    JourneySummaryCard(
                        stats = stats,
                        selectedYear = selectedYear,
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                }
                item("numbers") {
                    JourneyNumbersSection(
                        stats = stats,
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                }
                item("note") {
                    Text(
                        text = stringResource(R.string.stats_carbon_note),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.outline,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                    )
                }
            }
        }
    }
}
