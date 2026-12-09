package com.tuxy.airo.feature.board

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.outlined.FlightTakeoff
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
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
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.tuxy.airo.R
import com.tuxy.airo.core.model.BoardDirection
import com.tuxy.airo.core.model.BoardFlight
import com.tuxy.airo.core.model.FlightStatus
import com.tuxy.airo.core.time.AiroTime
import com.tuxy.airo.data.prefs.Settings
import com.tuxy.airo.di.AppContainer
import com.tuxy.airo.ui.components.SegmentedTabs
import com.tuxy.airo.ui.components.StatusPill
import com.tuxy.airo.ui.components.StatusTone
import com.tuxy.airo.ui.text.statusLabel
import java.time.Instant
import java.time.ZoneId

@Composable
fun FlightBoardDialog(
    container: AppContainer,
    initialCode: String,
    onDismiss: () -> Unit,
) {
    val viewModel: FlightBoardViewModel = viewModel(
        key = "board-${initialCode.uppercase()}",
        factory = remember(container, initialCode) {
            FlightBoardViewModel.Factory(
                container.flightApi,
                container.settings,
                container.airportDirectory,
                initialCode,
            )
        },
    )
    val state by viewModel.state.collectAsStateWithLifecycle()
    val settings by container.settings.settings
        .collectAsStateWithLifecycle(initialValue = Settings())

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.96f)
                .widthIn(max = 980.dp)
                .fillMaxHeight(0.92f)
                .imePadding(),
            shape = RoundedCornerShape(32.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
        ) {
            Column(Modifier.fillMaxSize().padding(18.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Outlined.FlightTakeoff,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = stringResource(R.string.airport_board),
                        style = MaterialTheme.typography.headlineSmall,
                        modifier = Modifier.weight(1f),
                    )
                    StatusPill(
                        text = stringResource(R.string.preview),
                        tone = StatusTone.Info,
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(
                            Icons.Filled.Close,
                            contentDescription = stringResource(R.string.close),
                        )
                    }
                }

                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = state.code,
                        onValueChange = viewModel::setCode,
                        label = { Text(stringResource(R.string.board_airport_code)) },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { viewModel.search() }),
                        shape = RoundedCornerShape(18.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = viewModel::search,
                        enabled = !state.loading && state.code.length == 3,
                    ) {
                        Icon(
                            Icons.Outlined.Search,
                            contentDescription = stringResource(R.string.search_flights),
                        )
                    }
                }

                Spacer(Modifier.height(10.dp))
                SegmentedTabs(
                    options = listOf(
                        stringResource(R.string.board_departures),
                        stringResource(R.string.board_arrivals),
                    ),
                    selectedIndex = state.direction.ordinal,
                    onSelect = {
                        viewModel.setDirection(
                            if (it == 0) BoardDirection.Departures else BoardDirection.Arrivals,
                        )
                    },
                )
                Row(
                    modifier = Modifier.padding(top = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FilterChip(
                        selected = state.windowHours == 6,
                        onClick = { viewModel.setWindow(6) },
                        label = { Text(stringResource(R.string.board_next_6h)) },
                    )
                    FilterChip(
                        selected = state.windowHours == 12,
                        onClick = { viewModel.setWindow(12) },
                        label = { Text(stringResource(R.string.board_next_12h)) },
                    )
                    Spacer(Modifier.weight(1f))
                    IconButton(onClick = viewModel::load, enabled = !state.loading) {
                        Icon(
                            Icons.Filled.Refresh,
                            contentDescription = stringResource(R.string.cd_refresh),
                        )
                    }
                }

                val zone = state.zoneId
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = buildString {
                            val airport = state.airport
                            if (airport != null) {
                                append(airport.iata)
                                if (airport.city.isNotBlank()) append(" · ").append(airport.city)
                            } else {
                                append(state.code)
                            }
                        },
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = buildString {
                            append(
                                AiroTime.formatTime(
                                    state.board?.from ?: Instant.now(),
                                    zone,
                                    settings.use24Hour,
                                ),
                            )
                            append(" – ")
                            append(
                                AiroTime.formatTime(
                                    state.board?.to ?: Instant.now(),
                                    zone,
                                    settings.use24Hour,
                                ),
                            )
                        },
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
                            items(board.flights, key = { "${it.number}-${it.scheduledAt}" }) { flight ->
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
            if (flight.terminal.isNotBlank() || flight.gate.isNotBlank()) {
                Text(
                    text = listOf(flight.terminal, flight.gate)
                        .filter { it.isNotBlank() }
                        .joinToString(" · "),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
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
