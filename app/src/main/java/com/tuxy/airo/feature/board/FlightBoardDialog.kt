package com.tuxy.airo.feature.board

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.tuxy.airo.R
import com.tuxy.airo.core.model.AirportDelayIndex
import com.tuxy.airo.core.model.AirportDelayIndexCalculator
import com.tuxy.airo.core.model.BoardDirection
import com.tuxy.airo.core.model.BoardFlight
import com.tuxy.airo.core.model.DelayIndexLevel
import com.tuxy.airo.core.model.FlightStatus
import com.tuxy.airo.core.time.AiroTime
import com.tuxy.airo.data.prefs.Settings
import com.tuxy.airo.di.AppContainer
import com.tuxy.airo.ui.components.AiroTopBar
import com.tuxy.airo.ui.components.SegmentedTabs
import com.tuxy.airo.ui.components.StatusPill
import com.tuxy.airo.ui.components.StatusTone
import com.tuxy.airo.ui.text.statusLabel
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.launch

@Composable
fun FlightBoardScreen(
    container: AppContainer,
    initialCode: String,
    destinationCode: String,
    onDismiss: () -> Unit,
) {
    val airports = listOf(
        initialCode.trim().uppercase().take(3).ifBlank { "SIN" },
        destinationCode.trim().uppercase().take(3).ifBlank { initialCode.trim().uppercase().take(3) },
    )
    val pagerState = rememberPagerState(pageCount = { 4 })
    val boardOwner = remember {
        object : ViewModelStoreOwner {
            override val viewModelStore = ViewModelStore()
        }
    }
    DisposableEffect(boardOwner) {
        onDispose { boardOwner.viewModelStore.clear() }
    }
    val scope = rememberCoroutineScope()
    val primary = pagerState.currentPage / 2
    val secondary = pagerState.currentPage % 2

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
            Column(Modifier.fillMaxSize()) {
                AiroTopBar(
                    title = stringResource(R.string.airport_board),
                    leading = {
                        IconButton(onClick = onDismiss) {
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = stringResource(R.string.cd_back),
                            )
                        }
                    },
                    actions = {
                        StatusPill(
                            text = stringResource(R.string.preview),
                            tone = StatusTone.Info,
                        )
                    },
                )
                Column(
                    Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 8.dp),
                ) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.board_airport_section),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                SegmentedTabs(
                    options = airports,
                    selectedIndex = primary,
                    onSelect = { index ->
                        scope.launch {
                            pagerState.animateScrollToPage(index * 2 + secondary)
                        }
                    },
                    modifier = Modifier.padding(top = 4.dp),
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.board_direction_section),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                SegmentedTabs(
                    options = listOf(
                        stringResource(R.string.board_departures),
                        stringResource(R.string.board_arrivals),
                    ),
                    selectedIndex = secondary,
                    onSelect = { index ->
                        scope.launch {
                            pagerState.animateScrollToPage(primary * 2 + index)
                        }
                    },
                    modifier = Modifier.padding(top = 4.dp),
                )
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier.weight(1f).padding(top = 8.dp),
                    beyondViewportPageCount = 1,
                ) { page ->
                    BoardPage(
                        container = container,
                        owner = boardOwner,
                        airportIata = airports[page / 2],
                        direction = if (page % 2 == 0) {
                            BoardDirection.Departures
                        } else {
                            BoardDirection.Arrivals
                        },
                    )
                }
                }
            }
        }
}

@Composable
private fun BoardPage(
    container: AppContainer,
    owner: ViewModelStoreOwner,
    airportIata: String,
    direction: BoardDirection,
) {
    val viewModel: FlightBoardViewModel = viewModel(
        viewModelStoreOwner = owner,
        key = "board-$airportIata-${direction.name}",
        factory = remember(container, airportIata, direction) {
            FlightBoardViewModel.Factory(
                container.flightApi,
                container.settings,
                container.airportDirectory,
                airportIata,
                direction,
            )
        },
    )
    val state by viewModel.state.collectAsStateWithLifecycle()
    val settings by container.settings.settings
        .collectAsStateWithLifecycle(initialValue = Settings())
    val zone = state.zoneId
    val delayIndex = remember(state.board) {
        state.board?.flights?.let(AirportDelayIndexCalculator::calculate)
    }

    Column(Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = buildString {
                        append(airportIata)
                        state.airport?.city?.takeIf { it.isNotBlank() }?.let {
                            append(" · ").append(it)
                        }
                    },
                    style = MaterialTheme.typography.titleSmall,
                )
                Text(
                    text = AiroTime.formatTime(
                        state.board?.from ?: Instant.now(),
                        zone,
                        settings.use24Hour,
                    ) + " – " + AiroTime.formatTime(
                        state.board?.to ?: Instant.now(),
                        zone,
                        settings.use24Hour,
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.outline,
                )
                if (delayIndex != null) {
                    Spacer(Modifier.height(4.dp))
                    DelayIndexBadge(delayIndex)
                }
            }
            IconButton(onClick = viewModel::load, enabled = !state.loading) {
                Icon(
                    Icons.Filled.Refresh,
                    contentDescription = stringResource(R.string.cd_refresh),
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.board_time),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.outline,
                modifier = Modifier.width(76.dp),
            )
            Text(
                text = stringResource(R.string.board_flight),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.outline,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = stringResource(R.string.board_status),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.outline,
            )
        }
        when {
            state.loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            state.error != null -> Column(
                Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Text(
                    text = state.error.orEmpty(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                TextButton(onClick = viewModel::load) {
                    Text(stringResource(R.string.retry))
                }
            }
            state.board == null || state.board!!.flights.isEmpty() -> Box(
                Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(R.string.board_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            else -> {
                val board = state.board!!
                LazyColumn(Modifier.fillMaxSize()) {
                    itemsIndexed(
                        items = board.flights,
                        key = { index, flight -> "$index-${flight.number}-${flight.scheduledAt}" },
                    ) { _, flight ->
                        BoardRow(
                            flight = flight,
                            zone = zone,
                            use24Hour = settings.use24Hour,
                            direction = board.direction,
                        )
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                        )
                    }
                    item {
                        Text(
                            text = stringResource(R.string.board_prototype_note),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.outline,
                            modifier = Modifier.padding(vertical = 12.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DelayIndexBadge(index: AirportDelayIndex, modifier: Modifier = Modifier) {
    val colors = when (index.level) {
        DelayIndexLevel.Low -> MaterialTheme.colorScheme.primaryContainer to
            MaterialTheme.colorScheme.onPrimaryContainer
        DelayIndexLevel.Moderate -> MaterialTheme.colorScheme.secondaryContainer to
            MaterialTheme.colorScheme.onSecondaryContainer
        DelayIndexLevel.High -> MaterialTheme.colorScheme.errorContainer to
            MaterialTheme.colorScheme.onErrorContainer
    }
    val level = when (index.level) {
        DelayIndexLevel.Low -> stringResource(R.string.board_delay_level_low)
        DelayIndexLevel.Moderate -> stringResource(R.string.board_delay_level_moderate)
        DelayIndexLevel.High -> stringResource(R.string.board_delay_level_high)
    }
    Column(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Surface(
                shape = CircleShape,
                color = colors.first,
                contentColor = colors.second,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Box(
                        Modifier
                            .size(5.dp)
                            .background(colors.second, CircleShape),
                    )
                    Text(
                        text = stringResource(R.string.board_delay_index_badge, index.score),
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                    )
                }
            }
            Spacer(Modifier.width(6.dp))
            Text(
                text = level,
                style = MaterialTheme.typography.labelSmall,
                color = colors.second,
                maxLines = 1,
            )
        }
        Spacer(Modifier.height(2.dp))
        Text(
            text = if (index.averageDelayMinutes > 0) {
                stringResource(
                    R.string.board_delay_detail,
                    index.averageDelayMinutes,
                    index.delayedFlights,
                    index.assessedFlights,
                )
            } else {
                stringResource(
                    R.string.board_delay_detail_on_time,
                    index.delayedFlights,
                    index.assessedFlights,
                )
            },
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.outline,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun BoardRow(
    flight: BoardFlight,
    zone: ZoneId,
    use24Hour: Boolean,
    direction: BoardDirection,
) {
    val context = LocalContext.current
    val scheduled = flight.scheduledAt
    val revised = flight.revisedAt?.takeIf { scheduled != null && it != scheduled }
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.width(72.dp)) {
            if (revised != null && scheduled != null) {
                Text(
                    text = AiroTime.formatTime(scheduled, zone, use24Hour),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.outline,
                    textDecoration = TextDecoration.LineThrough,
                )
                Text(
                    text = AiroTime.formatTime(revised, zone, use24Hour),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            } else {
                Text(
                    text = scheduled?.let { AiroTime.formatTime(it, zone, use24Hour) } ?: "—",
                    style = MaterialTheme.typography.titleMedium,
                )
                flight.ignoredRevisedAt?.let { ignored ->
                    Text(
                        text = AiroTime.formatTime(ignored, zone, use24Hour),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.outline,
                    )
                }
            }
        }
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = flight.number,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                if (flight.airlineName.isNotBlank()) {
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = flight.airlineName,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Text(
                text = buildString {
                    if (flight.counterpartIata.isNotBlank()) append(flight.counterpartIata)
                    if (flight.counterpartCity.isNotBlank()) {
                        if (isNotEmpty()) append(" · ")
                        append(flight.counterpartCity)
                    }
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Column(horizontalAlignment = Alignment.End) {
            StatusPill(
                text = statusLabel(context, flight.status),
                tone = flight.status.boardTone(),
            )
        }
    }
}

private fun FlightStatus.boardTone(): StatusTone = when (this) {
    FlightStatus.Cancelled,
    FlightStatus.Diverted,
    FlightStatus.CanceledUncertain,
    FlightStatus.GateClosed,
    -> StatusTone.Critical
    FlightStatus.Delayed -> StatusTone.Warning
    FlightStatus.Boarding,
    FlightStatus.CheckIn,
    -> StatusTone.Info
    FlightStatus.Departed,
    FlightStatus.Arrived,
    FlightStatus.EnRoute,
    FlightStatus.Approaching,
    -> StatusTone.Positive
    else -> StatusTone.Neutral
}
