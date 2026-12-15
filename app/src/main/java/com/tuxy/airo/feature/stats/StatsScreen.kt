package com.tuxy.airo.feature.stats

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.FlightTakeoff
import androidx.compose.material.icons.outlined.Route
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.pluralStringResource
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
import java.time.Month
import java.time.format.TextStyle
import java.util.Locale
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
                            value = stringResource(
                                R.string.co2_kg_value,
                                formatNumber(stats.co2Kg),
                            ),
                            label = stringResource(R.string.carbon_total),
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                item("metrics3") {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        MetricTile(
                            icon = Icons.Outlined.Schedule,
                            value = AiroTime.formatDuration(stats.averageFlightDuration),
                            label = stringResource(R.string.stats_avg_flight),
                            modifier = Modifier.weight(1f),
                        )
                        MetricTile(
                            icon = Icons.Outlined.Route,
                            value = stringResource(
                                R.string.km,
                                formatNumber(stats.averageDistanceKm),
                            ),
                            label = stringResource(R.string.stats_avg_distance),
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                item("metrics4") {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        MetricTile(
                            icon = Icons.Outlined.Cloud,
                            value = stringResource(
                                R.string.co2_kg_value,
                                formatNumber(stats.co2PerFlightKg),
                            ),
                            label = stringResource(R.string.stats_co2_per_flight),
                            modifier = Modifier.weight(1f),
                        )
                        MetricTile(
                            icon = Icons.Outlined.CalendarMonth,
                            value = stats.busiestYear?.toString() ?: "—",
                            label = stringResource(R.string.stats_busiest_year),
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                item("timeline") {
                    JourneyTimelineCard(stats, selectedYear)
                }
                item("highlights") {
                    HighlightsCard(stats, selectedYear)
                }
                item("domestic") {
                    DomesticInternationalCard(stats)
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

private enum class TimelineMetric { Flights, Distance }

private data class TimelineBar(
    val label: String,
    val value: Double,
)

@Composable
private fun JourneyTimelineCard(stats: TravelStats, selectedYear: Int?) {
    val locale = LocalConfiguration.current.locales[0]
    var metric by remember { mutableStateOf(TimelineMetric.Flights) }
    val bars = remember(stats, selectedYear, metric) {
        if (selectedYear != null) {
            stats.byMonth.map { month ->
                TimelineBar(
                    label = Month.of(month.month)
                        .getDisplayName(TextStyle.SHORT, locale),
                    value = if (metric == TimelineMetric.Flights) {
                        month.flights.toDouble()
                    } else {
                        month.distanceKm
                    },
                )
            }
        } else {
            stats.byYear.sortedBy { it.year }.map { year ->
                TimelineBar(
                    label = year.year.toString(),
                    value = if (metric == TimelineMetric.Flights) {
                        year.flights.toDouble()
                    } else {
                        year.distanceKm
                    },
                )
            }
        }
    }
    if (bars.isEmpty()) return

    val subtitle = when {
        selectedYear != null && metric == TimelineMetric.Flights ->
            stringResource(R.string.stats_timeline_flights_by_month, selectedYear)
        selectedYear != null ->
            stringResource(R.string.stats_timeline_distance_by_month, selectedYear)
        metric == TimelineMetric.Flights ->
            stringResource(R.string.stats_timeline_flights_by_year)
        else ->
            stringResource(R.string.stats_timeline_distance_by_year)
    }
    val peak = bars.maxByOrNull { it.value }
    val peakText = if (peak != null && peak.value > 0.0) {
        val valueText = if (metric == TimelineMetric.Flights) {
            val count = peak.value.roundToInt()
            pluralStringResource(R.plurals.stats_flights_count, count, count)
        } else {
            stringResource(R.string.km, formatNumber(peak.value))
        }
        stringResource(R.string.stats_chart_peak, "${peak.label} · $valueText")
    } else {
        null
    }

    AiroCard(color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(Modifier.padding(16.dp)) {
            Text(
                text = stringResource(R.string.stats_timeline),
                style = MaterialTheme.typography.titleMedium,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = metric == TimelineMetric.Flights,
                    onClick = { metric = TimelineMetric.Flights },
                    label = { Text(stringResource(R.string.stats_chart_flights)) },
                )
                FilterChip(
                    selected = metric == TimelineMetric.Distance,
                    onClick = { metric = TimelineMetric.Distance },
                    label = { Text(stringResource(R.string.stats_chart_distance)) },
                )
            }
            Spacer(Modifier.height(14.dp))
            TimelineBarChart(
                bars = bars,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(150.dp),
            )
            Spacer(Modifier.height(6.dp))
            val labelStep = if (bars.size <= 8) 1 else 2
            Row(Modifier.fillMaxWidth()) {
                bars.forEachIndexed { index, bar ->
                    Box(
                        modifier = Modifier.weight(1f),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (index % labelStep == 0) {
                            Text(
                                text = bar.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Clip,
                            )
                        }
                    }
                }
            }
            if (peakText != null) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = peakText,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.outline,
                )
            }
        }
    }
}

@Composable
private fun TimelineBarChart(
    bars: List<TimelineBar>,
    color: Color,
    modifier: Modifier = Modifier,
) {
    if (bars.isEmpty()) return
    var started by remember(bars) { mutableStateOf(false) }
    LaunchedEffect(bars) { started = true }
    val reveal by animateFloatAsState(
        targetValue = if (started) 1f else 0f,
        animationSpec = tween(durationMillis = 550),
        label = "timelineBars",
    )
    val maxValue = bars.maxOfOrNull { it.value }?.takeIf { it > 0.0 } ?: 1.0
    val trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)

    Canvas(modifier) {
        val bottom = size.height
        val topInset = 6.dp.toPx()
        val chartHeight = (bottom - topInset).coerceAtLeast(1f)
        val slot = size.width / bars.size
        val barWidth = (slot * 0.55f)
            .coerceAtMost(40.dp.toPx())
            .coerceAtLeast(4.dp.toPx())

        listOf(0.25f, 0.5f, 0.75f, 1f).forEach { fraction ->
            val y = bottom - chartHeight * fraction
            drawLine(
                color = gridColor,
                start = Offset(0f, y),
                end = Offset(size.width, y),
                strokeWidth = 1.dp.toPx(),
            )
        }

        bars.forEachIndexed { index, bar ->
            val fraction = (bar.value / maxValue).toFloat().coerceIn(0f, 1f)
            val barHeight = chartHeight * fraction * reveal
            val left = slot * index + (slot - barWidth) / 2f
            if (barHeight > 0.5f) {
                val top = bottom - barHeight
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(color, color.copy(alpha = 0.55f)),
                        startY = top,
                        endY = bottom,
                    ),
                    topLeft = Offset(left, top),
                    size = Size(barWidth, barHeight),
                    cornerRadius = CornerRadius(
                        x = barWidth / 2f,
                        y = (barWidth / 2f).coerceAtMost(barHeight / 2f),
                    ),
                )
            } else {
                drawRoundRect(
                    color = trackColor,
                    topLeft = Offset(left, bottom - 3.dp.toPx()),
                    size = Size(barWidth, 3.dp.toPx()),
                    cornerRadius = CornerRadius(barWidth / 2f, 1.5.dp.toPx()),
                )
            }
        }
    }
}

@Composable
private fun HighlightsCard(stats: TravelStats, selectedYear: Int?) {
    val locale = LocalConfiguration.current.locales[0]
    val longest = stats.longestFlight
    val route = stats.mostFlownRoute
    val airline = stats.mostFlownAirline
    val busiestMonth = stats.busiestMonth
    val busiestYear = stats.busiestYear
    if (
        longest == null &&
        route == null &&
        airline == null &&
        busiestMonth == null &&
        (selectedYear != null || busiestYear == null)
    ) {
        return
    }
    AiroCard(color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = stringResource(R.string.stats_highlights),
                style = MaterialTheme.typography.titleMedium,
            )
            if (longest != null) {
                HighlightRow(
                    icon = Icons.Outlined.FlightTakeoff,
                    label = stringResource(R.string.stats_longest_flight),
                    value = longest.label,
                    supporting = stringResource(
                        R.string.stats_longest_flight_detail,
                        formatNumber(longest.distanceKm),
                        AiroTime.formatDuration(longest.duration),
                    ),
                )
            }
            if (route != null) {
                HighlightRow(
                    icon = Icons.Outlined.Route,
                    label = stringResource(R.string.stats_most_flown_route),
                    value = route.label,
                    supporting = pluralStringResource(
                        R.plurals.stats_flights_count,
                        route.count,
                        route.count,
                    ),
                )
            }
            if (airline != null) {
                HighlightRow(
                    icon = Icons.Outlined.AirplanemodeActive,
                    label = stringResource(R.string.stats_most_flown_airline),
                    value = airline.label,
                    supporting = pluralStringResource(
                        R.plurals.stats_flights_count,
                        airline.count,
                        airline.count,
                    ),
                )
            }
            if (selectedYear == null && busiestYear != null) {
                val flightsInYear = stats.byYear.firstOrNull { it.year == busiestYear }?.flights
                HighlightRow(
                    icon = Icons.Outlined.CalendarMonth,
                    label = stringResource(R.string.stats_busiest_year),
                    value = busiestYear.toString(),
                    supporting = flightsInYear?.let {
                        pluralStringResource(R.plurals.stats_flights_count, it, it)
                    },
                )
            }
            if (busiestMonth != null) {
                val monthLabel = Month.of(busiestMonth.month)
                    .getDisplayName(TextStyle.SHORT, locale)
                HighlightRow(
                    icon = Icons.Outlined.CalendarMonth,
                    label = stringResource(R.string.stats_busiest_month),
                    value = "$monthLabel ${busiestMonth.year}",
                    supporting = pluralStringResource(
                        R.plurals.stats_flights_count,
                        busiestMonth.flights,
                        busiestMonth.flights,
                    ),
                )
            }
        }
    }
}

@Composable
private fun HighlightRow(
    icon: ImageVector,
    label: String,
    value: String,
    supporting: String?,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(18.dp),
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = label.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.outline,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (supporting != null) {
                Text(
                    text = supporting,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun DomesticInternationalCard(stats: TravelStats) {
    val domestic = stats.domesticFlights
    val international = stats.internationalFlights
    if (domestic + international == 0) return
    val domesticColor = MaterialTheme.colorScheme.primary
    val internationalColor = MaterialTheme.colorScheme.tertiary

    AiroCard(color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(Modifier.padding(16.dp)) {
            Text(
                text = stringResource(R.string.stats_domestic_vs_international),
                style = MaterialTheme.typography.titleMedium,
            )
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(12.dp)
                    .clip(CircleShape),
            ) {
                if (domestic > 0) {
                    Box(
                        Modifier
                            .weight(domestic.toFloat())
                            .fillMaxHeight()
                            .background(domesticColor),
                    )
                }
                if (international > 0) {
                    Box(
                        Modifier
                            .weight(international.toFloat())
                            .fillMaxHeight()
                            .background(internationalColor),
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(18.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                LegendItem(
                    color = domesticColor,
                    label = stringResource(R.string.stats_domestic),
                    count = domestic,
                )
                LegendItem(
                    color = internationalColor,
                    label = stringResource(R.string.stats_international),
                    count = international,
                )
            }
        }
    }
}

@Composable
private fun LegendItem(color: Color, label: String, count: Int) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color),
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.width(4.dp))
        Text(
            text = pluralStringResource(R.plurals.stats_flights_count, count, count),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
        )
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

private fun formatNumber(value: Double): String =
    NumberFormat.getIntegerInstance().format(value.roundToInt())
