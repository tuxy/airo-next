package com.tuxy.airo.feature.flights

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Flight
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.AirplaneTicket
import androidx.compose.material.icons.outlined.Luggage
import androidx.compose.material.icons.outlined.MeetingRoom
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.tuxy.airo.R
import com.tuxy.airo.core.model.Flight
import com.tuxy.airo.core.model.FlightPhase
import com.tuxy.airo.core.model.FlightStatus
import com.tuxy.airo.core.model.Journey
import com.tuxy.airo.core.model.JourneyGrouper
import com.tuxy.airo.core.model.TravelStatsCalculator
import com.tuxy.airo.core.time.AiroTime
import com.tuxy.airo.data.prefs.Settings
import com.tuxy.airo.ui.components.AirlineMark
import com.tuxy.airo.ui.components.AiroCard
import com.tuxy.airo.ui.components.AiroTopBar
import com.tuxy.airo.ui.components.EmptyState
import com.tuxy.airo.ui.components.FlightProgressLine
import com.tuxy.airo.ui.components.InfoChip
import com.tuxy.airo.ui.components.LayoverChip
import com.tuxy.airo.ui.components.PhasePill
import com.tuxy.airo.ui.components.SegmentedTabs
import com.tuxy.airo.ui.components.StatusPill
import com.tuxy.airo.ui.components.formatShortDuration
import java.time.Duration
import kotlin.math.roundToInt
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.launch

@Composable
fun FlightsScreen(
    flights: List<Flight>,
    settings: Settings,
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    onSelect: (Flight) -> Unit,
    onAdd: () -> Unit,
    onOpenJourney: () -> Unit,
    onDeleteFlights: (List<Flight>) -> Unit,
    modifier: Modifier = Modifier,
    selectedFlightId: Long? = null,
    showHero: Boolean = true,
    now: Instant = rememberNowForFlights(),
) {
    var searchActive by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    var selectedFlightIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var pendingDelete by remember { mutableStateOf<List<Flight>?>(null) }
    val showFab = LocalConfiguration.current.screenWidthDp < 600
    val searchFocus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current

    // Back closes search instead of leaving the list (or exiting the app).
    // This handler is only enabled while the search field is open, so it never
    // shadows the root tab handler when search is idle.
    BackHandler(enabled = searchActive) {
        searchActive = false
        query = ""
        selectedFlightIds = emptySet()
        focusManager.clearFocus()
        keyboard?.hide()
    }

    LaunchedEffect(searchActive) {
        if (searchActive) {
            searchFocus.requestFocus()
            keyboard?.show()
        } else {
            focusManager.clearFocus()
            keyboard?.hide()
        }
    }

    val upcoming = remember(flights, now) {
        flights.filter { it.isUpcoming(now) }.sortedBy { it.effectiveDeparture }
    }
    val past = remember(flights, now) {
        flights.filter { !it.isUpcoming(now) }.sortedByDescending { it.effectiveArrival }
    }
    val pagerState = rememberPagerState(pageCount = { 2 })
    val scope = rememberCoroutineScope()
    val page = pagerState.currentPage
    LaunchedEffect(flights) {
        selectedFlightIds = selectedFlightIds.filterTo(mutableSetOf()) { id ->
            flights.any { it.id == id }
        }
    }
    val journeyStats = remember(flights) { TravelStatsCalculator.calculate(flights) }

    Box(modifier = modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            if (selectedFlightIds.isNotEmpty()) {
                AiroTopBar(
                    title = pluralStringResource(
                        R.plurals.plural_flights_selected,
                        selectedFlightIds.size,
                        selectedFlightIds.size,
                    ),
                    subtitle = stringResource(R.string.selected_flights),
                    actions = {
                        IconButton(
                            onClick = {
                                pendingDelete = flights.filter { it.id in selectedFlightIds }
                            },
                        ) {
                            Icon(
                                Icons.Filled.Delete,
                                contentDescription = stringResource(R.string.delete),
                                tint = MaterialTheme.colorScheme.error,
                            )
                        }
                        IconButton(onClick = { selectedFlightIds = emptySet() }) {
                            Icon(
                                Icons.Filled.Clear,
                                contentDescription = stringResource(R.string.cd_close),
                            )
                        }
                    },
                )
            } else {
                AiroTopBar(
                    title = stringResource(R.string.my_flights),
                    subtitle = when {
                        page == 0 && upcoming.isEmpty() -> stringResource(R.string.no_upcoming_flights)
                        page == 1 && past.isEmpty() -> stringResource(R.string.no_past_flights)
                        else -> {
                            val count = if (page == 0) upcoming.size else past.size
                            pluralStringResource(R.plurals.plural_flights, count, count)
                        }
                    },
                    actions = {
                        IconButton(onClick = { searchActive = !searchActive }) {
                            Icon(
                                if (searchActive) Icons.Filled.Clear else Icons.Filled.Search,
                                contentDescription = stringResource(R.string.search_flights),
                            )
                        }
                        IconButton(onClick = onRefresh, enabled = !isRefreshing) {
                            if (isRefreshing) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.dp,
                                )
                            } else {
                                Icon(
                                    Icons.Filled.Refresh,
                                    contentDescription = stringResource(R.string.cd_refresh),
                                )
                            }
                        }
                    },
                )
            }

            AnimatedVisibility(visible = searchActive) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 4.dp)
                        .focusRequester(searchFocus),
                    placeholder = { Text(stringResource(R.string.search_flights_hint)) },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    trailingIcon = if (query.isNotBlank()) {
                        {
                            IconButton(onClick = { query = "" }) {
                                Icon(
                                    Icons.Filled.Clear,
                                    contentDescription = stringResource(R.string.cd_close),
                                )
                            }
                        }
                    } else {
                        null
                    },
                    singleLine = true,
                    shape = CircleShape,
                    keyboardOptions = KeyboardOptions.Default,
                    keyboardActions = KeyboardActions(onSearch = { searchActive = false }),
                    colors = OutlinedTextFieldDefaults.colors(
                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                    ),
                )
            }

            SegmentedTabs(
                options = listOf(
                    stringResource(R.string.upcoming),
                    stringResource(R.string.past),
                ),
                selectedIndex = page,
                onSelect = { index ->
                    scope.launch { pagerState.animateScrollToPage(index) }
                },
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
            )

            HorizontalPager(
                state = pagerState,
                modifier = Modifier.weight(1f),
                beyondViewportPageCount = 1,
                userScrollEnabled = false,
            ) { pageIndex ->
                FlightsPage(
                    pageIndex = pageIndex,
                    source = if (pageIndex == 0) upcoming else past,
                    query = query,
                    showHero = showHero && pageIndex == 0,
                    isRefreshing = isRefreshing,
                    onRefresh = onRefresh,
                    onSelect = onSelect,
                    onAdd = onAdd,
                    onOpenJourney = onOpenJourney,
                    selectedFlightIds = selectedFlightIds,
                    onToggleSelection = { flight ->
                        selectedFlightIds = if (flight.id in selectedFlightIds) {
                            selectedFlightIds - flight.id
                        } else {
                            selectedFlightIds + flight.id
                        }
                    },
                    selectedFlightId = selectedFlightId,
                    settings = settings,
                    now = now,
                    journeyStats = journeyStats,
                )
            }
        }

    pendingDelete?.let { targets ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text(stringResource(R.string.delete_flights_title)) },
            text = {
                Text(
                    pluralStringResource(
                        R.plurals.delete_flights_body,
                        targets.size,
                        targets.size,
                    ),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingDelete = null
                        selectedFlightIds = emptySet()
                        onDeleteFlights(targets)
                    },
                ) {
                    Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }
    }
}

@Composable
private fun FlightsPage(
    pageIndex: Int,
    source: List<Flight>,
    query: String,
    showHero: Boolean,
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    onSelect: (Flight) -> Unit,
    onAdd: () -> Unit,
    onOpenJourney: () -> Unit,
    selectedFlightIds: Set<Long>,
    onToggleSelection: (Flight) -> Unit,
    selectedFlightId: Long?,
    settings: Settings,
    now: Instant,
    journeyStats: com.tuxy.airo.core.model.TravelStats,
) {
    val heroFlight = if (showHero && query.isBlank()) {
        JourneyGrouper.group(source).firstOrNull()?.flights?.singleOrNull()
    } else {
        null
    }
    val filtered = remember(source, query, heroFlight) {
        val withoutHero = if (heroFlight != null) {
            source.filter { it.id != heroFlight.id }
        } else {
            source
        }
        if (query.isBlank()) {
            withoutHero
        } else {
            val q = query.trim()
            withoutHero.filter { flight ->
                flight.callSign.contains(q, ignoreCase = true) ||
                    flight.origin.iata.contains(q, ignoreCase = true) ||
                    flight.destination.iata.contains(q, ignoreCase = true) ||
                    flight.origin.city.contains(q, ignoreCase = true) ||
                    flight.destination.city.contains(q, ignoreCase = true) ||
                    flight.airline.displayName.contains(q, ignoreCase = true)
            }
        }
    }
    val groups: List<Pair<LocalDate, List<Journey>>> = remember(filtered, pageIndex) {
        JourneyGrouper.group(filtered)
            .groupBy { it.first.departureDate }
            .toSortedMap(if (pageIndex == 0) compareBy { it } else compareByDescending { it })
            .map { (date, journeys) -> date to journeys.sortedBy { it.departure } }
    }

    PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = onRefresh,
        modifier = Modifier.fillMaxSize(),
    ) {
        LazyColumn(
            contentPadding = PaddingValues(bottom = 104.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            if (heroFlight != null && query.isBlank()) {
                item("hero") {
                    NextFlightHero(
                        flight = heroFlight,
                        settings = settings,
                        now = now,
                        onClick = {
                            if (selectedFlightIds.isNotEmpty()) {
                                onToggleSelection(heroFlight)
                            } else {
                                onSelect(heroFlight)
                            }
                        },
                        onLongClick = { onToggleSelection(heroFlight) },
                        multiSelected = heroFlight.id in selectedFlightIds,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                    )
                }
            }

            if (query.isNotBlank()) {
                item("resultCount") {
                    Text(
                        text = pluralStringResource(
                            R.plurals.plural_flights,
                            filtered.size,
                            filtered.size,
                        ),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 22.dp, vertical = 8.dp),
                    )
                }
            }

            if (groups.isEmpty()) {
                if (heroFlight == null) {
                    item("empty") {
                        FlightsEmptyState(
                            isPast = pageIndex == 1,
                            onAdd = onAdd,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            } else {
                groups.forEach { (date, journeys) ->
                    val flightCount = journeys.sumOf { it.flights.size }
                    item(key = "date-${date}") {
                        DateHeader(date = date, count = flightCount, now = now)
                    }
                    journeys.forEach { journey ->
                        journey.flights.forEachIndexed { index, flight ->
                            item(key = "flight-${flight.id}") {
                                Column {
                                    if (index > 0) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(top = 4.dp, bottom = 4.dp),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            LayoverChip(
                                                layover = journey.layovers[index - 1],
                                            )
                                        }
                                    }
                                    FlightCard(
                                        flight = flight,
                                        settings = settings,
                                        now = now,
                                        selected = flight.id == selectedFlightId,
                                        multiSelected = flight.id in selectedFlightIds,
                                        onClick = {
                                            if (selectedFlightIds.isNotEmpty()) {
                                                onToggleSelection(flight)
                                            } else {
                                                onSelect(flight)
                                            }
                                        },
                                        onLongClick = { onToggleSelection(flight) },
                                        modifier = Modifier.padding(
                                            horizontal = 16.dp,
                                            vertical = 5.dp,
                                        ),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (heroFlight != null && groups.isEmpty()) {
                item("onlyFlight") {
                    Text(
                        text = stringResource(R.string.no_other_flights),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.outline,
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 18.dp),
                    )
                }
            }

            if (pageIndex == 0 && !journeyStats.isEmpty) {
                item("journeyTeaser") {
                    AiroCard(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        onClick = onOpenJourney,
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                Icons.Filled.Public,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(20.dp),
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.journey_so_far),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = pluralStringResource(
                                        R.plurals.plural_flights,
                                        journeyStats.flights,
                                        journeyStats.flights,
                                    ) + " · " + stringResource(
                                        R.string.km,
                                        java.text.NumberFormat.getIntegerInstance()
                                            .format(journeyStats.distanceKm.roundToInt()),
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun rememberNowForFlights(): Instant = com.tuxy.airo.ui.components.rememberNow()

@Composable
private fun DateHeader(date: LocalDate, count: Int, now: Instant) {
    val today = now.atZone(ZoneId.systemDefault()).toLocalDate()
    val label = when (date) {
        today -> stringResource(R.string.today)
        today.plusDays(1) -> stringResource(R.string.tomorrow)
        today.minusDays(1) -> stringResource(R.string.yesterday)
        else -> AiroTime.formatDateShort(date)
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 22.dp, end = 22.dp, top = 18.dp, bottom = 6.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = if (date.year != today.year) "· ${date.year}" else "",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.weight(1f))
        Text(
            text = pluralStringResource(R.plurals.plural_flights, count, count),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
fun FlightCard(
    flight: Flight,
    settings: Settings,
    now: Instant,
    selected: Boolean,
    multiSelected: Boolean = false,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val phase = flight.phase(now)
    val isPast = !flight.isUpcoming(now)
    AiroCard(
        modifier = modifier,
        color = when {
            multiSelected -> MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f)
            selected -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
            else -> MaterialTheme.colorScheme.surfaceContainerLow
        },
        onClick = onClick,
        onLongClick = onLongClick,
    ) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AirlineMark(flight.airline, size = 34)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = flight.callSign,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                        )
                        if (multiSelected) {
                            Spacer(Modifier.width(6.dp))
                            Icon(
                                Icons.Filled.CheckCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                    Text(
                        text = flight.airline.displayName,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (phase == FlightPhase.Cancelled || phase == FlightPhase.Diverted) {
                    PhasePill(phase)
                } else if (flight.hasKnownStatus) {
                    StatusPill(flight.status)
                } else {
                    StatusPill(
                        text = stringResource(R.string.scheduled),
                        tone = com.tuxy.airo.ui.components.StatusTone.Neutral,
                    )
                }
            }

            if (flight.isFriendOrFamily) {
                Spacer(Modifier.height(6.dp))
                InfoChip(text = stringResource(R.string.friend_or_family))
            }

            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                AirportEnd(
                    iata = flight.origin.iata,
                    city = flight.origin.city.ifBlank { flight.origin.name },
                    time = AiroTime.formatTime(
                        flight.effectiveDeparture,
                        flight.origin.timeZone,
                        settings.use24Hour,
                    ),
                    original = flight.scheduledDeparture.takeIf { flight.hasScheduleChange }?.let {
                        AiroTime.formatTime(it, flight.origin.timeZone, settings.use24Hour)
                    },
                    alignEnd = false,
                    modifier = Modifier.weight(1f),
                )
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.width(86.dp),
                ) {
                    Text(
                        text = formatShortDuration(flight.effectiveDuration),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                    Spacer(Modifier.height(3.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier
                                .height(1.dp)
                                .weight(1f)
                                .background(MaterialTheme.colorScheme.outlineVariant),
                        )
                        Icon(
                            Icons.Filled.Flight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .padding(horizontal = 3.dp)
                                .size(13.dp),
                        )
                        Box(
                            Modifier
                                .height(1.dp)
                                .weight(1f)
                                .background(MaterialTheme.colorScheme.outlineVariant),
                        )
                    }
                }
                AirportEnd(
                    iata = flight.destination.iata,
                    city = flight.destination.city.ifBlank { flight.destination.name },
                    time = AiroTime.formatTime(
                        flight.effectiveArrival,
                        flight.destination.timeZone,
                        settings.use24Hour,
                    ),
                    original = flight.scheduledArrival.takeIf { flight.hasScheduleChange }?.let {
                        AiroTime.formatTime(it, flight.destination.timeZone, settings.use24Hour)
                    },
                    alignEnd = true,
                    modifier = Modifier.weight(1f),
                )
            }

            if (flight.hasDeparted(now) && !flight.hasArrived(now) || phase == FlightPhase.Landing) {
                Spacer(Modifier.height(10.dp))
                FlightProgressLine(progress = flight.progress(now), height = 20)
            }

            Spacer(Modifier.height(10.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (flight.departureTerminal.isNotBlank()) {
                    InfoChip(
                        text = "${stringResource(R.string.terminal)} ${flight.departureTerminal}",
                        leading = {
                            Icon(
                                Icons.Outlined.MeetingRoom,
                                contentDescription = null,
                                modifier = Modifier.size(12.dp),
                            )
                        },
                    )
                }
                if (flight.departureGate.isNotBlank()) {
                    InfoChip(text = "${stringResource(R.string.gate)} ${flight.departureGate}")
                }
                if (flight.baggageBelt.isNotBlank() && isPast) {
                    InfoChip(
                        text = "${stringResource(R.string.baggage_belt)} ${flight.baggageBelt}",
                        leading = {
                            Icon(
                                Icons.Outlined.Luggage,
                                contentDescription = null,
                                modifier = Modifier.size(12.dp),
                            )
                        },
                    )
                }
                if (flight.boardingPass != null) {
                    InfoChip(
                        text = stringResource(R.string.boarding_pass),
                        leading = {
                            Icon(
                                Icons.Outlined.AirplaneTicket,
                                contentDescription = null,
                                modifier = Modifier.size(12.dp),
                            )
                        },
                    )
                }
                Spacer(Modifier.weight(1f))
                if (isPast) {
                    Text(
                        text = AiroTime.formatDateShort(flight.localArrival.toLocalDate()),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.outline,
                    )
                }
            }
        }
    }
}

@Composable
private fun AirportEnd(
    iata: String,
    city: String,
    time: String,
    original: String?,
    alignEnd: Boolean,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        horizontalAlignment = if (alignEnd) Alignment.End else Alignment.Start,
    ) {
        Text(
            text = iata.ifBlank { "???" },
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.ExtraBold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
        )
        Text(
            text = city,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(2.dp))
        if (original != null && original != time) {
            Text(
                text = original,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.outline,
                textDecoration = TextDecoration.LineThrough,
            )
        }
        Text(
            text = time,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = if (original != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
fun NextFlightHero(
    flight: Flight,
    settings: Settings,
    now: Instant,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    multiSelected: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val primaryContainer = MaterialTheme.colorScheme.primaryContainer
    val tertiaryContainer = MaterialTheme.colorScheme.tertiaryContainer
    val onHero = MaterialTheme.colorScheme.onPrimaryContainer
    val countdown = AiroTime.formatCountdown(flight.effectiveDeparture, now)
    val phase = flight.phase(now)

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.extraLarge)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick),
        shape = MaterialTheme.shapes.extraLarge,
        color = Color.Transparent,
        border = if (multiSelected) {
            BorderStroke(3.dp, MaterialTheme.colorScheme.primary)
        } else {
            null
        },
    ) {
        Box(
            Modifier.background(
                Brush.linearGradient(
                    listOf(primaryContainer, tertiaryContainer.copy(alpha = 0.85f)),
                ),
            ),
        ) {
            Column(Modifier.padding(20.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "${stringResource(R.string.next_flight).uppercase()} · $countdown",
                        style = MaterialTheme.typography.labelMedium,
                        color = onHero.copy(alpha = 0.8f),
                        maxLines = 1,
                    )
                    Spacer(Modifier.weight(1f))
                    PhasePill(phase)
                }
                if (flight.isFriendOrFamily) {
                    Spacer(Modifier.height(6.dp))
                    InfoChip(text = stringResource(R.string.friend_or_family))
                }
                Spacer(Modifier.height(18.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = flight.origin.iata,
                            style = MaterialTheme.typography.displayMedium,
                            color = onHero,
                        )
                        Text(
                            text = AiroTime.formatTime(
                                flight.effectiveDeparture,
                                flight.origin.timeZone,
                                settings.use24Hour,
                            ),
                            style = MaterialTheme.typography.titleLarge,
                            color = onHero,
                        )
                        Text(
                            text = flight.origin.city.ifBlank { flight.origin.name },
                            style = MaterialTheme.typography.bodySmall,
                            color = onHero.copy(alpha = 0.75f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = null,
                        tint = onHero.copy(alpha = 0.55f),
                        modifier = Modifier.size(28.dp),
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.End,
                    ) {
                        Text(
                            text = flight.destination.iata,
                            style = MaterialTheme.typography.displayMedium,
                            color = onHero,
                        )
                        Text(
                            text = AiroTime.formatTime(
                                flight.effectiveArrival,
                                flight.destination.timeZone,
                                settings.use24Hour,
                            ),
                            style = MaterialTheme.typography.titleLarge,
                            color = onHero,
                        )
                        Text(
                            text = flight.destination.city.ifBlank { flight.destination.name },
                            style = MaterialTheme.typography.bodySmall,
                            color = onHero.copy(alpha = 0.75f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "${flight.callSign} · ${flight.airline.displayName}",
                        style = MaterialTheme.typography.labelMedium,
                        color = onHero.copy(alpha = 0.85f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.weight(1f))
                    if (flight.departureGate.isNotBlank()) {
                        Text(
                            text = "${stringResource(R.string.gate)} ${flight.departureGate}",
                            style = MaterialTheme.typography.labelMedium,
                            color = onHero,
                        )
                    }
                }
                Spacer(Modifier.height(14.dp))
                FlightProgressLine(
                    progress = flight.progress(now),
                    height = 24,
                    accentColor = onHero,
                    trackColor = onHero.copy(alpha = 0.22f),
                    markerContentColor = primaryContainer,
                )
            }
        }
    }
}

@Composable
private fun FlightsEmptyState(
    isPast: Boolean,
    onAdd: () -> Unit,
    modifier: Modifier = Modifier,
) {
    EmptyState(
        title = if (isPast) stringResource(R.string.no_past_flights) else stringResource(R.string.no_flights_title),
        body = if (isPast) {
            stringResource(R.string.stats_empty_body)
        } else {
            stringResource(R.string.no_flights_body)
        },
        modifier = modifier,
        icon = {
            com.tuxy.airo.ui.components.AiroLogo(size = 56.dp)
        },
        action = null,
    )

}
