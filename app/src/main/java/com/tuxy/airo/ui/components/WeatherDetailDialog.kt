package com.tuxy.airo.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.tuxy.airo.R
import com.tuxy.airo.core.model.Airport
import com.tuxy.airo.core.time.AiroTime
import com.tuxy.airo.data.local.WeatherSnapshot
import com.tuxy.airo.data.prefs.TemperatureUnit

@Composable
fun WeatherDetailDialog(
    airport: Airport,
    snapshot: WeatherSnapshot,
    unit: TemperatureUnit,
    use24Hour: Boolean,
    onDismiss: () -> Unit,
) {
    val locale = LocalConfiguration.current.locales[0]
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Outlined.Cloud, contentDescription = null) },
        title = {
            Text("${airport.iata} · ${airport.shortPlace}")
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row {
                    WeatherDetailValue(
                        label = stringResource(R.string.temperature),
                        value = temperatureText(snapshot.temperatureC, unit),
                        modifier = Modifier.weight(1f),
                    )
                    WeatherDetailValue(
                        label = stringResource(R.string.dew_point),
                        value = snapshot.dewpointC?.let { temperatureText(it, unit) } ?: "—",
                        modifier = Modifier.weight(1f),
                    )
                }
                Row {
                    WeatherDetailValue(
                        label = stringResource(R.string.wind),
                        value = windText(snapshot),
                        modifier = Modifier.weight(1f),
                    )
                    WeatherDetailValue(
                        label = stringResource(R.string.visibility),
                        value = snapshot.visibility.ifBlank { "—" },
                        modifier = Modifier.weight(1f),
                    )
                }
                Row {
                    WeatherDetailValue(
                        label = stringResource(R.string.pressure),
                        value = snapshot.pressureHpa?.let { "${it.toInt()} hPa" } ?: "—",
                        modifier = Modifier.weight(1f),
                    )
                    WeatherDetailValue(
                        label = stringResource(R.string.flight_category),
                        value = snapshot.flightCategory.ifBlank { "—" },
                        modifier = Modifier.weight(1f),
                    )
                }
                WeatherDetailValue(
                    label = stringResource(R.string.cloud_cover),
                    value = snapshot.clouds.ifBlank { "—" },
                )
                snapshot.observedAt?.let { observed ->
                    WeatherDetailValue(
                        label = stringResource(R.string.observed),
                        value = AiroTime.formatDateTime(observed, airport.timeZone, use24Hour, locale),
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.raw_metar).uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = snapshot.raw.ifBlank { "—" },
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = stringResource(R.string.weather_source_note),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.outline,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.close)) }
        },
    )
}

@Composable
private fun WeatherDetailValue(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Column(modifier.padding(vertical = 2.dp)) {
        Text(
            text = label.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}
