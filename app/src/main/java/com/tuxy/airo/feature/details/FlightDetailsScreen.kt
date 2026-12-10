package com.tuxy.airo.feature.details

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Flight
import androidx.compose.material.icons.filled.FlightLand
import androidx.compose.material.icons.filled.FlightTakeoff
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.outlined.AirplaneTicket
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.FlightTakeoff
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Luggage
import androidx.compose.material.icons.outlined.MeetingRoom
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import android.webkit.WebView
import android.webkit.WebViewClient
import coil3.compose.AsyncImage
import com.tuxy.airo.R
import com.tuxy.airo.core.model.Airport
import com.tuxy.airo.core.model.CabinClass
import com.tuxy.airo.core.model.CarbonEstimator
import com.tuxy.airo.core.model.Flight
import com.tuxy.airo.core.model.FlightPhase
import com.tuxy.airo.core.model.Geo
import com.tuxy.airo.core.model.JetLagPlanner
import com.tuxy.airo.core.time.AiroTime
import com.tuxy.airo.data.local.WeatherSnapshot
import com.tuxy.airo.data.prefs.Settings
import com.tuxy.airo.ui.components.AirlineMark
import com.tuxy.airo.ui.components.AiroCard
import com.tuxy.airo.ui.components.AiroTopBar
import com.tuxy.airo.ui.components.EmptyState
import com.tuxy.airo.ui.components.FlightProgressLine
import com.tuxy.airo.ui.components.FlightRouteMap
import com.tuxy.airo.ui.components.InfoChip
import com.tuxy.airo.ui.components.LabelValue
import com.tuxy.airo.ui.components.PhasePill
import com.tuxy.airo.ui.components.StatusPill
import com.tuxy.airo.ui.components.WeatherCard
import com.tuxy.airo.ui.components.WeatherDetailDialog
import com.tuxy.airo.ui.components.formatShortDuration
import com.tuxy.airo.ui.components.rememberNow
import java.time.Duration
import java.time.Instant
import java.time.ZoneId

@Composable
fun FlightDetailsScreen(
    flight: Flight?,
    settings: Settings,
    weather: WeatherUiState,
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    onDelete: () -> Unit,
    onShowTicket: () -> Unit,
    onShareItinerary: (Flight) -> Unit,
    onShareCalendar: (Flight) -> Unit,
    onCopyItinerary: (Flight) -> Unit,
    onOpenBoard: (String, String) -> Unit = { _, _ -> },
    onBack: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    if (flight == null) {
        Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }

    val now = rememberNow()
    var menuOpen by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var weatherDetail by remember { mutableStateOf<Pair<Airport, WeatherSnapshot>?>(null) }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            icon = { Icon(Icons.Filled.Delete, contentDescription = null) },
            title = { Text(stringResource(R.string.delete_flight_title)) },
            text = { Text(stringResource(R.string.delete_flight_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmDelete = false
                        onDelete()
                    },
                ) {
                    Text(stringResource(R.string.delete_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }

    Column(modifier.fillMaxSize()) {
        AiroTopBar(
            title = "${flight.origin.iata} → ${flight.destination.iata}",
            subtitle = "${flight.callSign} · ${AiroTime.formatDateLong(flight.localDeparture.toLocalDate())}",
            actions = {
                if (onBack != null) {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back),
                        )
                    }
                }
                if (isRefreshing) {
                    CircularProgressIndicator(
                        modifier = Modifier
                            .padding(10.dp)
                            .size(20.dp),
                        strokeWidth = 2.dp,
                    )
                } else {
                    IconButton(onClick = onRefresh) {
                        Icon(
                            Icons.Filled.Refresh,
                            contentDescription = stringResource(R.string.cd_refresh),
                        )
                    }
                }
                Box {
                    IconButton(onClick = { menuOpen = true }) {
                        Icon(
                            Icons.Filled.MoreVert,
                            contentDescription = stringResource(R.string.cd_more),
                        )
                    }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.share_itinerary)) },
                            leadingIcon = {
                                Icon(Icons.Filled.Share, contentDescription = null)
                            },
                            onClick = {
                                menuOpen = false
                                onShareItinerary(flight)
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.copy_itinerary)) },
                            leadingIcon = {
                                Icon(Icons.Outlined.ContentCopy, contentDescription = null)
                            },
                            onClick = {
                                menuOpen = false
                                onCopyItinerary(flight)
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.add_to_calendar)) },
                            leadingIcon = {
                                Icon(Icons.Filled.CalendarMonth, contentDescription = null)
                            },
                            onClick = {
                                menuOpen = false
                                onShareCalendar(flight)
                            },
                        )
                        HorizontalDivider()
                        DropdownMenuItem(
                            text = {
                                Text(
                                    stringResource(R.string.delete_flight_title),
                                    color = MaterialTheme.colorScheme.error,
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    Icons.Filled.Delete,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                )
                            },
                            onClick = {
                                menuOpen = false
                                confirmDelete = true
                            },
                        )
                    }
                }
            },
        )

        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = onRefresh,
            modifier = Modifier.fillMaxSize(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(start = 16.dp, end = 16.dp, bottom = 40.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                    DetailHero(flight, settings, now)
                    NextActionCard(flight, settings, now)
                if (flight.hasCoordinates) {
                        AiroCard(
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                        ) {
                            FlightRouteMap(
                                flight = flight,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(230.dp)
                                    .clip(MaterialTheme.shapes.large),
                            )
                        }
                }
                if (weather.origin != null || weather.destination != null || weather.loading) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Outlined.Cloud,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                stringResource(R.string.weather_now),
                                style = MaterialTheme.typography.titleMedium,
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            WeatherCard(
                                airport = flight.origin,
                                snapshot = weather.origin,
                                unit = settings.temperatureUnit,
                                loading = weather.loading,
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    weather.origin?.let { weatherDetail = flight.origin to it }
                                },
                            )
                            WeatherCard(
                                airport = flight.destination,
                                snapshot = weather.destination,
                                unit = settings.temperatureUnit,
                                loading = weather.loading,
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    weather.destination?.let {
                                        weatherDetail = flight.destination to it
                                    }
                                },
                            )
                        }
                }
                    FlightBoardCard(
                    flight = flight,
                    settings = settings,
                    onClick = { onOpenBoard(flight.origin.iata, flight.destination.iata) },
                )
                if (flight.aircraft != null) {
                        AircraftCard(flight)
                }
                    BoardingPassCard(flight, onShowTicket)
                    JourneyContextCard(flight, settings)
                    DetailFooter(flight, settings)
            }
        }
    }

    weatherDetail?.let { (airport, snapshot) ->
        WeatherDetailDialog(
            airport = airport,
            snapshot = snapshot,
            unit = settings.temperatureUnit,
            use24Hour = settings.use24Hour,
            onDismiss = { weatherDetail = null },
        )
    }
}

@Composable
private fun DetailHero(flight: Flight, settings: Settings, now: Instant) {
    val onHero = MaterialTheme.colorScheme.onPrimaryContainer
    val phase = flight.phase(now)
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
                        MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.88f),
                    ),
                ),
            ),
        ) {
            Column(Modifier.padding(20.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AirlineMark(flight.airline, size = 34)
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = flight.callSign,
                            style = MaterialTheme.typography.titleMedium,
                            color = onHero,
                        )
                        Text(
                            text = flight.airline.displayName,
                            style = MaterialTheme.typography.bodySmall,
                            color = onHero.copy(alpha = 0.75f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    PhasePill(phase)
                }
                Spacer(Modifier.height(18.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            flight.origin.iata,
                            style = MaterialTheme.typography.displayMedium,
                            color = onHero,
                        )
                        Text(
                            AiroTime.formatTime(
                                flight.effectiveDeparture,
                                flight.origin.timeZone,
                                settings.use24Hour,
                            ),
                            style = MaterialTheme.typography.titleLarge,
                            color = onHero,
                        )
                        if (flight.hasScheduleChange) {
                            Text(
                                AiroTime.formatTime(
                                    flight.scheduledDeparture,
                                    flight.origin.timeZone,
                                    settings.use24Hour,
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = onHero.copy(alpha = 0.65f),
                                textDecoration = TextDecoration.LineThrough,
                            )
                        }
                    }
                    Icon(
                        Icons.Filled.Flight,
                        contentDescription = null,
                        tint = onHero.copy(alpha = 0.55f),
                        modifier = Modifier.size(30.dp),
                    )
                    Column(
                        Modifier.weight(1f),
                        horizontalAlignment = Alignment.End,
                    ) {
                        Text(
                            flight.destination.iata,
                            style = MaterialTheme.typography.displayMedium,
                            color = onHero,
                        )
                        Text(
                            AiroTime.formatTime(
                                flight.effectiveArrival,
                                flight.destination.timeZone,
                                settings.use24Hour,
                            ),
                            style = MaterialTheme.typography.titleLarge,
                            color = onHero,
                        )
                        if (flight.hasScheduleChange) {
                            Text(
                                AiroTime.formatTime(
                                    flight.scheduledArrival,
                                    flight.destination.timeZone,
                                    settings.use24Hour,
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = onHero.copy(alpha = 0.65f),
                                textDecoration = TextDecoration.LineThrough,
                            )
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                FlightProgressLine(
                    progress = flight.progress(now),
                    accentColor = onHero,
                    trackColor = onHero.copy(alpha = 0.22f),
                    markerContentColor = MaterialTheme.colorScheme.primaryContainer,
                    height = 26,
                )
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = formatShortDuration(flight.effectiveDuration),
                        style = MaterialTheme.typography.labelMedium,
                        color = onHero.copy(alpha = 0.85f),
                    )
                    Spacer(Modifier.weight(1f))
                    val offset = AiroTime.formatOffsetDifference(
                        flight.origin.offsetAt(flight.effectiveDeparture),
                        flight.destination.offsetAt(flight.effectiveArrival),
                    )
                    if (offset.isNotBlank()) {
                        Text(
                            text = offset,
                            style = MaterialTheme.typography.labelMedium,
                            color = onHero.copy(alpha = 0.85f),
                        )
                    }
                }
            }
        }
    }
}

private data class FlightStage(
    val label: String,
    val time: java.time.Instant,
    val detail: String,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
    val zone: java.time.ZoneId,
)

@Composable
private fun NextActionCard(flight: Flight, settings: Settings, now: Instant) {
    val phase = flight.phase(now)
    val checkIn = flight.effectiveDeparture.minus(Duration.ofHours(3))
    val boarding = flight.effectiveDeparture.minus(Duration.ofMinutes(45))
    val stages = listOf(
        FlightStage(
            stringResource(R.string.check_in),
            checkIn,
            buildString {
                if (flight.departureTerminal.isNotBlank()) append(flight.departureTerminal)
                if (flight.checkInDesk.isNotBlank()) {
                    if (isNotEmpty()) append(" · ")
                    append(flight.checkInDesk)
                }
            }.ifBlank { flight.origin.iata },
            Icons.Outlined.MeetingRoom,
            flight.origin.timeZone,
        ),
        FlightStage(
            stringResource(R.string.boarding),
            boarding,
            buildString {
                if (flight.departureGate.isNotBlank()) append("${stringResource(R.string.gate)} ${flight.departureGate}")
                else append(flight.departureTerminal.ifBlank { flight.origin.iata })
            },
            Icons.Filled.FlightTakeoff,
            flight.origin.timeZone,
        ),
        FlightStage(
            stringResource(R.string.take_off),
            flight.effectiveDeparture,
            "${flight.origin.iata} · ${flight.origin.shortPlace}",
            Icons.Filled.FlightTakeoff,
            flight.origin.timeZone,
        ),
        FlightStage(
            stringResource(R.string.landing),
            flight.effectiveArrival,
            "${flight.destination.iata} · ${flight.destination.shortPlace}",
            Icons.Filled.FlightLand,
            flight.destination.timeZone,
        ),
    )
    val current = when (phase) {
        FlightPhase.Planned, FlightPhase.CheckIn -> 0
        FlightPhase.Boarding, FlightPhase.GateClosed -> 1
        FlightPhase.Departed, FlightPhase.EnRoute -> 2
        else -> 3
    }
    val pager = rememberPagerState(initialPage = current) { stages.size }
    AiroCard(color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(R.string.flight_stages).uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = stringResource(R.string.swipe_for_stages),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.outline,
                )
            }
            HorizontalPager(
                state = pager,
                modifier = Modifier.fillMaxWidth().height(108.dp),
                pageSpacing = 12.dp,
            ) { page ->
                val stage = stages[page]
                Row(
                    modifier = Modifier.fillMaxSize().padding(vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        shape = CircleShape,
                        color = if (page == current) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHighest
                        },
                        contentColor = if (page == current) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    ) {
                        Icon(stage.icon, contentDescription = null, modifier = Modifier.padding(10.dp))
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = stage.label,
                                style = MaterialTheme.typography.titleMedium,
                            )
                            if (page == current) {
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = stringResource(R.string.now),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                        Text(
                            text = AiroTime.formatTime(stage.time, stage.zone, settings.use24Hour),
                            style = MaterialTheme.typography.headlineSmall,
                            color = if (page == current) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                        )
                        if (stage.detail.isNotBlank()) {
                            Text(
                                text = stage.detail,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                stages.indices.forEach { index ->
                    Box(
                        Modifier
                            .padding(horizontal = 3.dp)
                            .size(if (index == pager.currentPage) 7.dp else 5.dp)
                            .clip(CircleShape)
                            .background(
                                if (index == pager.currentPage) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.outlineVariant
                                },
                            ),
                    )
                }
            }
        }
    }
}

@Composable
private fun FlightBoardCard(
    flight: Flight,
    settings: Settings,
    onClick: () -> Unit,
) {
    AiroCard(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        onClick = onClick,
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(R.string.flight_details),
                    style = MaterialTheme.typography.titleMedium,
                )
                Spacer(Modifier.weight(1f))
                StatusPill(flight.status)
                Spacer(Modifier.width(8.dp))
                Icon(
                    Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.outline,
                    modifier = Modifier.size(18.dp),
                )
            }
            Spacer(Modifier.height(14.dp))
            Row {
                BoardSide(
                    label = stringResource(R.string.departure),
                    airport = flight.origin,
                    time = AiroTime.formatTime(
                        flight.effectiveDeparture,
                        flight.origin.timeZone,
                        settings.use24Hour,
                    ),
                    originalTime = flight.scheduledDeparture.takeIf { flight.hasScheduleChange }?.let {
                        AiroTime.formatTime(it, flight.origin.timeZone, settings.use24Hour)
                    },
                    date = AiroTime.formatDateShort(flight.localDeparture.toLocalDate()),
                    terminal = flight.departureTerminal,
                    gate = flight.departureGate,
                    extraLabel = stringResource(R.string.check_in_desk),
                    extraValue = flight.checkInDesk,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(24.dp))
                BoardSide(
                    label = stringResource(R.string.arrival),
                    airport = flight.destination,
                    time = AiroTime.formatTime(
                        flight.effectiveArrival,
                        flight.destination.timeZone,
                        settings.use24Hour,
                    ),
                    originalTime = flight.scheduledArrival.takeIf { flight.hasScheduleChange }?.let {
                        AiroTime.formatTime(it, flight.destination.timeZone, settings.use24Hour)
                    },
                    date = AiroTime.formatDateShort(flight.localArrival.toLocalDate()),
                    terminal = flight.arrivalTerminal,
                    gate = flight.arrivalGate,
                    extraLabel = stringResource(R.string.baggage_belt),
                    extraValue = flight.baggageBelt,
                    modifier = Modifier.weight(1f),
                )
            }
            HorizontalDivider(
                modifier = Modifier.padding(vertical = 12.dp),
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                LabelValue(
                    stringResource(R.string.duration),
                    formatShortDuration(flight.effectiveDuration),
                    modifier = Modifier.weight(1f),
                )
                LabelValue(
                    stringResource(R.string.aircraft),
                    flight.aircraft?.model?.ifBlank { "—" } ?: "—",
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun BoardSide(
    label: String,
    airport: com.tuxy.airo.core.model.Airport,
    time: String,
    originalTime: String?,
    date: String,
    terminal: String,
    gate: String,
    extraLabel: String,
    extraValue: String,
    modifier: Modifier = Modifier,
) {
    Column(modifier) {
        Text(
            text = label.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = airport.iata,
            style = MaterialTheme.typography.headlineLarge,
            fontWeight = FontWeight.ExtraBold,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = airport.shortPlace,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(6.dp))
        if (originalTime != null && originalTime != time) {
            Text(
                text = originalTime,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.outline,
                textDecoration = TextDecoration.LineThrough,
            )
        }
        Text(
            text = time,
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.primary,
        )
        Text(
            text = date,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(8.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (terminal.isNotBlank()) {
                InfoChip(
                    text = "T$terminal",
                    leading = {
                        Icon(
                            Icons.Outlined.MeetingRoom,
                            contentDescription = null,
                            modifier = Modifier.size(12.dp),
                        )
                    },
                )
            }
            if (gate.isNotBlank()) {
                InfoChip(text = "${stringResource(R.string.gate)} $gate")
            }
            if (extraValue.isNotBlank()) {
                InfoChip(
                    text = "$extraLabel $extraValue",
                    leading = {
                        Icon(
                            Icons.Outlined.Luggage,
                            contentDescription = null,
                            modifier = Modifier.size(12.dp),
                        )
                    },
                )
            }
        }
    }
}

@Composable
private fun AircraftCard(flight: Flight) {
    val aircraft = flight.aircraft ?: return
    var photoAspect by remember(aircraft.photoUrl) { mutableStateOf<Float?>(null) }
    var showInfo by remember { mutableStateOf(false) }
    val source = aircraft.photoAuthorUrl.ifBlank { aircraft.photoUrl }
    AiroCard(color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(
                        if (aircraft.hasPhoto && photoAspect != null) {
                            Modifier.aspectRatio(photoAspect!!)
                        } else {
                            Modifier.aspectRatio(16f / 9f)
                        },
                    )
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                    .clickable { showInfo = true },
                contentAlignment = Alignment.Center,
            ) {
                if (!aircraft.hasPhoto) {
                    Icon(
                        Icons.Filled.Flight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f),
                        modifier = Modifier.size(64.dp),
                    )
                } else {
                    AsyncImage(
                        model = aircraft.photoUrl,
                        contentDescription = stringResource(R.string.aircraft),
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize(),
                        onSuccess = { state ->
                            val size = state.painter.intrinsicSize
                            if (size.width.isFinite() && size.height.isFinite() &&
                                size.width > 0f && size.height > 0f
                            ) {
                                photoAspect = size.width / size.height
                            }
                        },
                    )
                }
            }
            Column(Modifier.padding(16.dp)) {
                Text(
                    text = aircraft.model.ifBlank { stringResource(R.string.aircraft) },
                    style = MaterialTheme.typography.titleMedium,
                )
                if (aircraft.registration.isNotBlank()) {
                    Text(
                        text = "${stringResource(R.string.aircraft_registration)} ${aircraft.registration}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (aircraft.photoAuthor.isNotBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = stringResource(R.string.photo_credit, aircraft.photoAuthor),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.outline,
                    )
                }
            }
        }
    }
    if (showInfo) {
        AircraftInfoDialog(
            aircraft = aircraft,
            source = source,
            onDismiss = { showInfo = false },
        )
    }
}

@Composable
private fun AircraftInfoDialog(
    aircraft: com.tuxy.airo.core.model.Aircraft,
    source: String,
    onDismiss: () -> Unit,
) {
    var showSource by remember { mutableStateOf(false) }
    BackHandler { onDismiss() }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        Surface(
            modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing),
            color = MaterialTheme.colorScheme.background,
        ) {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = onDismiss) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back),
                        )
                    }
                    Text(
                        text = stringResource(R.string.aircraft),
                        style = MaterialTheme.typography.headlineSmall,
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(4f / 3f)
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                    contentAlignment = Alignment.Center,
                ) {
                    if (aircraft.hasPhoto) {
                        AsyncImage(
                            model = aircraft.photoUrl,
                            contentDescription = stringResource(R.string.aircraft),
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        Icon(
                            Icons.Filled.Flight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f),
                            modifier = Modifier.size(96.dp),
                        )
                    }
                }
                Column(Modifier.padding(20.dp)) {
                    Text(
                        text = aircraft.model.ifBlank { stringResource(R.string.aircraft) },
                        style = MaterialTheme.typography.headlineSmall,
                    )
                    if (aircraft.registration.isNotBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "${stringResource(R.string.aircraft_registration)} ${aircraft.registration}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (aircraft.photoAuthor.isNotBlank()) {
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = stringResource(R.string.photo_credit, aircraft.photoAuthor),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (aircraft.photoLicense.isNotBlank()) {
                        Text(
                            text = aircraft.photoLicense,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.outline,
                        )
                    }
                    if (source.isNotBlank()) {
                        Spacer(Modifier.height(18.dp))
                        OutlinedButton(onClick = { showSource = true }) {
                            Icon(Icons.Filled.OpenInNew, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(R.string.photo_source))
                        }
                    }
                }
            }
        }
    }
    if (showSource) {
        PhotoSourceWebView(url = source, onDismiss = { showSource = false })
    }
}

@Composable
private fun PhotoSourceWebView(url: String, onDismiss: () -> Unit) {
    var webView by remember { mutableStateOf<WebView?>(null) }
    BackHandler {
        if (webView?.canGoBack() == true) webView?.goBack() else onDismiss()
    }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        Surface(
            modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing),
            color = MaterialTheme.colorScheme.background,
        ) {
            Column(Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = onDismiss) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back),
                        )
                    }
                    Text(
                        text = stringResource(R.string.photo_source),
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { context ->
                        WebView(context).apply {
                            webViewClient = WebViewClient()
                            settings.javaScriptEnabled = true
                            settings.domStorageEnabled = true
                            loadUrl(url)
                            webView = this
                        }
                    },
                )
            }
        }
    }
}

@Composable
private fun BoardingPassCard(flight: Flight, onShowTicket: () -> Unit) {
    val pass = flight.boardingPass
    AiroCard(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        onClick = onShowTicket,
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            ) {
                Icon(
                    Icons.Outlined.AirplaneTicket,
                    contentDescription = null,
                    modifier = Modifier.padding(10.dp),
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.boarding_pass),
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    text = if (pass == null) {
                        stringResource(R.string.no_boarding_pass)
                    } else {
                        buildString {
                            if (pass.passengerName.isNotBlank()) append(pass.displayName)
                            if (pass.seat.isNotBlank()) {
                                if (isNotEmpty()) append(" · ")
                                append("${stringResource(R.string.seat)} ${pass.seat}")
                            }
                        }
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(
                Icons.AutoMirrored.Filled.ArrowForward,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun JourneyContextCard(flight: Flight, settings: Settings) {
    val distance = flight.distanceKm ?: Geo.distanceKm(
        flight.origin.latitude,
        flight.origin.longitude,
        flight.destination.latitude,
        flight.destination.longitude,
    ) ?: 0.0
    val carbon = CarbonEstimator.estimateKg(
        distance,
        flight.boardingPass?.cabin ?: CabinClass.Economy,
    )
    val carbonImpact = CarbonEstimator.impact(carbon)
    val jetLag = JetLagPlanner.plan(
        originOffsetSeconds = flight.origin.offsetAt(flight.effectiveDeparture),
        destinationOffsetSeconds = flight.destination.offsetAt(flight.effectiveArrival),
    )

    AiroCard(color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Outlined.Info,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    stringResource(R.string.carbon_estimate),
                    style = MaterialTheme.typography.titleMedium,
                )
                Spacer(Modifier.weight(1f))
                StatusPill(
                    text = stringResource(
                        when (carbonImpact) {
                            com.tuxy.airo.core.model.CarbonImpact.Low -> R.string.impact_low
                            com.tuxy.airo.core.model.CarbonImpact.Medium -> R.string.impact_medium
                            com.tuxy.airo.core.model.CarbonImpact.High -> R.string.impact_high
                        },
                    ),
                    tone = when (carbonImpact) {
                        com.tuxy.airo.core.model.CarbonImpact.Low -> com.tuxy.airo.ui.components.StatusTone.Positive
                        com.tuxy.airo.core.model.CarbonImpact.Medium -> com.tuxy.airo.ui.components.StatusTone.Warning
                        com.tuxy.airo.core.model.CarbonImpact.High -> com.tuxy.airo.ui.components.StatusTone.Critical
                    },
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.carbon_kg, carbon.toString()),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.primary,
            )
            HorizontalDivider(
                modifier = Modifier.padding(vertical = 12.dp),
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Outlined.Schedule,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.tertiary,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    stringResource(R.string.jet_lag),
                    style = MaterialTheme.typography.titleMedium,
                )
                Spacer(Modifier.weight(1f))
                if (jetLag.significant) {
                    StatusPill(
                        text = jetLag.shiftLabel,
                        tone = com.tuxy.airo.ui.components.StatusTone.Info,
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            if (jetLag.significant) {
                Text(
                    text = stringResource(
                        if (jetLag.eastbound) {
                            R.string.jet_lag_advice_east
                        } else {
                            R.string.jet_lag_advice_west
                        },
                        jetLag.nightlyMinutes,
                        jetLag.nights,
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = stringResource(R.string.jet_lag_disclaimer),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.outline,
                )
            } else {
                Text(
                    text = stringResource(R.string.jet_lag_advice_short),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun DetailFooter(flight: Flight, settings: Settings) {
    AiroCard(color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(R.string.data_attribution),
                    style = MaterialTheme.typography.titleSmall,
                )
                Spacer(Modifier.weight(1f))
                Text(
                    text = "Airo 2.0",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.outline,
                )
            }
            Spacer(Modifier.height(10.dp))
            FooterRow(
                label = stringResource(R.string.last_updated_label),
                value = AiroTime.formatDateTime(
                    flight.statusUpdatedAt ?: flight.lastRefreshedAt ?: flight.createdAt,
                    flight.origin.timeZone,
                    settings.use24Hour,
                ) + " ${flight.origin.iata}",
            )
            FooterRow(
                label = stringResource(R.string.flight_data_source),
                value = "AeroDataBox / AiroAPI",
            )
            FooterRow(
                label = stringResource(R.string.weather_source),
                value = "aviationweather.gov",
            )
            FooterRow(
                label = stringResource(R.string.map_source),
                value = "OpenStreetMap · OpenFreeMap",
            )
        }
    }
}

@Composable
private fun FooterRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = androidx.compose.ui.text.style.TextAlign.End,
            modifier = Modifier.weight(1.4f),
        )
    }
}
