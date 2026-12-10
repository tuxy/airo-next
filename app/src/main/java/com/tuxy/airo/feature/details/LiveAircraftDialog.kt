package com.tuxy.airo.feature.details

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Flight
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.tuxy.airo.R
import com.tuxy.airo.core.model.Flight
import com.tuxy.airo.core.model.LivePosition
import com.tuxy.airo.core.time.AiroTime
import com.tuxy.airo.data.remote.AdsbLolApi
import com.tuxy.airo.data.remote.LiveAircraft
import com.tuxy.airo.ui.components.FlightRouteMap
import java.time.Duration
import java.time.Instant
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

@Composable
fun LiveAircraftDialog(
    flight: Flight,
    api: AdsbLolApi,
    onDismiss: () -> Unit,
) {
    var live by remember(flight.id) { mutableStateOf<LiveAircraft?>(null) }
    var loading by remember(flight.id) { mutableStateOf(true) }
    LaunchedEffect(flight.id) {
        live = api.lookup(flight.callSign)
        loading = false
    }
    val mapFlight = live?.let { position ->
        flight.copy(
            live = LivePosition(
                latitude = position.latitude,
                longitude = position.longitude,
                altitudeMeters = position.altitudeFeet?.let { it * 0.3048 },
                groundSpeedKmh = position.groundSpeedKt?.let { it * 1.852 },
                trackDegrees = position.heading?.toDouble(),
                reportedAt = position.observedAt,
            ),
        )
    } ?: flight

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background,
        ) {
            Column(Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.cd_back))
                    }
                    Text(
                        text = stringResource(R.string.live_aircraft),
                        style = MaterialTheme.typography.headlineSmall,
                    )
                }
                FlightRouteMap(
                    flight = mapFlight,
                    modifier = Modifier.fillMaxWidth().height(300.dp).padding(horizontal = 16.dp)
                        .clip(RoundedCornerShape(24.dp)),
                )
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        "${flight.callSign} · ${flight.origin.iata} → ${flight.destination.iata}",
                        style = MaterialTheme.typography.titleLarge,
                    )
                    when {
                        loading -> Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(Modifier.height(20.dp).width(20.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(10.dp))
                            Text(stringResource(R.string.live_searching))
                        }
                        live == null -> Text(
                            stringResource(R.string.live_unavailable),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        else -> {
                            val position = live!!
                            Text(
                                "Altitude ${position.altitudeFeet?.let { "$it ft" } ?: "—"} · " +
                                    "Speed ${position.groundSpeedKt?.let { "$it kt" } ?: "—"} · " +
                                    "Track ${position.heading?.toInt()?.let { "$it°" } ?: "—"}",
                                style = MaterialTheme.typography.bodyMedium,
                            )
                            Text(
                                "Position ${"%.4f".format(position.latitude)}, ${"%.4f".format(position.longitude)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            eta(flight, position, waypoint = false)?.let { eta ->
                                Text(
                                    stringResource(R.string.live_eta, AiroTime.formatCountdown(eta, Instant.now())),
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                            }
                            Text(
                                stringResource(R.string.live_adsb_note),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.outline,
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun eta(flight: Flight, live: LiveAircraft, waypoint: Boolean): Instant? {
    val destination = flight.destination
    val destLat = destination.latitude ?: return null
    val destLon = destination.longitude ?: return null
    val speed = live.groundSpeedKt?.takeIf { it > 50 } ?: return null
    val km = haversineKm(live.latitude, live.longitude, destLat, destLon)
    val hours = km / (speed * 1.852)
    return Instant.now().plus(Duration.ofMinutes((hours * 60).toLong().coerceAtLeast(1)))
}

private fun haversineKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
    val dLat = Math.toRadians(lat2 - lat1)
    val dLon = Math.toRadians(lon2 - lon1)
    val a = sin(dLat / 2) * sin(dLat / 2) +
        cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2) * sin(dLon / 2)
    return 6371.0 * 2 * atan2(sqrt(a), sqrt(1 - a))
}
