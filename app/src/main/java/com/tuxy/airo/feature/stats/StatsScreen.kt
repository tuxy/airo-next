package com.tuxy.airo.feature.stats

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Flight
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.outlined.AirplanemodeActive
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.FlightTakeoff
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.tuxy.airo.R
import com.tuxy.airo.core.model.CountedLabel
import com.tuxy.airo.core.model.Flight
import com.tuxy.airo.core.model.RouteCount
import com.tuxy.airo.core.model.TravelStats
import com.tuxy.airo.core.time.AiroTime
import com.tuxy.airo.data.prefs.Settings
import com.tuxy.airo.ui.components.AiroCard
import com.tuxy.airo.ui.components.AiroTopBar
import com.tuxy.airo.ui.components.EmptyState
import com.tuxy.airo.ui.components.JourneyMap
import java.text.NumberFormat
import kotlin.math.roundToInt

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
                (selectedYear == null || flight.localDeparture.year == selectedYear) &&
                flight.hasCoordinates
        }
    }
    Column(modifier.fillMaxSize()) {
        AiroTopBar(
            title = stringResource(R.string.travel_stats),
            subtitle = stringResource(R.string.travel_stats_subtitle),
        )
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 110.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            item("years") {
                val years = stats.byYear.map { it.year }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
                        modifier = Modifier.fillParentMaxHeight(0.55f),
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
                item("hero") {
                    JourneyHero(stats)
                }
                if (mapFlights.isNotEmpty()) {
                    item("map") {
                        AiroCard(color = MaterialTheme.colorScheme.surfaceContainerLow) {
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
                item("metrics") {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        MetricTile(
                            icon = Icons.Filled.Public,
                            value = stats.countries.toString(),
                            label = stringResource(R.string.countries_visited),
                            modifier = Modifier.weight(1f),
                        )
                        MetricTile(
                            icon = Icons.Outlined.FlightTakeoff,
                            value = stats.airports.toString(),
                            label = stringResource(R.string.airports_visited),
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                item("metrics2") {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        MetricTile(
                            icon = Icons.Outlined.AirplanemodeActive,
                            value = stats.airlines.toString(),
                            label = stringResource(R.string.airlines_flown),
                            modifier = Modifier.weight(1f),
                        )
                        MetricTile(
                            icon = Icons.Outlined.Cloud,
                            value = stringResource(R.string.co2_kg_value, stats.co2Kg.roundToInt().toString()),
                            label = stringResource(R.string.carbon_total),
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                if (stats.topAirlines.isNotEmpty()) {
                    item("airlines") {
                        CountCard(
                            title = stringResource(R.string.top_airlines),
                            items = stats.topAirlines,
                        )
                    }
                }
                if (stats.topAirports.isNotEmpty()) {
                    item("airports") {
                        CountCard(
                            title = stringResource(R.string.top_airports),
                            items = stats.topAirports,
                        )
                    }
                }
                if (stats.topRoutes.isNotEmpty()) {
                    item("routes") {
                        RouteCard(stats.topRoutes)
                    }
                }
                item("note") {
                    Text(
                        text = stringResource(R.string.stats_carbon_note),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.outline,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun JourneyHero(stats: TravelStats) {
    val onHero = MaterialTheme.colorScheme.onPrimaryContainer
    Surface(
        shape = MaterialTheme.shapes.extraLarge,
        color = Color.Transparent,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Box(
            Modifier.background(
                Brush.linearGradient(
                    listOf(
                        MaterialTheme.colorScheme.primaryContainer,
                        MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.85f),
                    ),
                ),
            ),
        ) {
            Column(Modifier.padding(20.dp)) {
                Text(
                    text = stringResource(R.string.flights_flown).uppercase(),
                    style = MaterialTheme.typography.labelMedium,
                    color = onHero.copy(alpha = 0.7f),
                )
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = stats.flights.toString(),
                        style = MaterialTheme.typography.displayLarge,
                        color = onHero,
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = stringResource(R.string.flights),
                        style = MaterialTheme.typography.titleMedium,
                        color = onHero.copy(alpha = 0.8f),
                        modifier = Modifier.padding(bottom = 10.dp),
                    )
                }
                Spacer(Modifier.height(16.dp))
                Row {
                    HeroMetric(
                        value = "${NumberFormat.getIntegerInstance().format(stats.distanceKm.roundToInt())} km",
                        label = stringResource(R.string.distance_flown),
                        modifier = Modifier.weight(1f),
                        color = onHero,
                    )
                    HeroMetric(
                        value = AiroTime.formatDuration(stats.duration),
                        label = stringResource(R.string.time_in_air),
                        modifier = Modifier.weight(1f),
                        color = onHero,
                    )
                }
            }
        }
    }
}

@Composable
private fun HeroMetric(
    value: String,
    label: String,
    color: Color,
    modifier: Modifier = Modifier,
) {
    Column(modifier) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge,
            color = color,
            fontWeight = FontWeight.SemiBold,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = color.copy(alpha = 0.7f),
        )
    }
}

@Composable
private fun MetricTile(
    icon: ImageVector,
    value: String,
    label: String,
    modifier: Modifier = Modifier,
) {
    AiroCard(modifier = modifier, color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(Modifier.padding(14.dp)) {
            Icon(
                icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
            )
        }
    }
}

@Composable
private fun CountCard(title: String, items: List<CountedLabel>) {
    val max = items.maxOfOrNull { it.count }?.coerceAtLeast(1) ?: 1
    AiroCard(color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(Modifier.padding(16.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(12.dp))
            items.forEach { item ->
                Row(
                    modifier = Modifier.padding(vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = item.label,
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.width(150.dp),
                    )
                    Box(
                        Modifier
                            .weight(1f)
                            .height(8.dp)
                            .background(
                                MaterialTheme.colorScheme.surfaceContainerHighest,
                                CircleShape,
                            ),
                    ) {
                        Box(
                            Modifier
                                .fillMaxWidth(item.count.toFloat() / max)
                                .height(8.dp)
                                .background(MaterialTheme.colorScheme.primary, CircleShape),
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = item.count.toString(),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun RouteCard(routes: List<RouteCount>) {
    AiroCard(color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(Modifier.padding(16.dp)) {
            Text(
                stringResource(R.string.top_routes),
                style = MaterialTheme.typography.titleMedium,
            )
            Spacer(Modifier.height(10.dp))
            routes.forEach { route ->
                Row(
                    modifier = Modifier.padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        Icons.Outlined.FlightTakeoff,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = route.label,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = "${route.count}×",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
