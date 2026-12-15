package com.tuxy.airo.feature.stats

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Flight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.tuxy.airo.R
import com.tuxy.airo.core.model.TravelStats
import com.tuxy.airo.core.time.AiroTime
import java.text.NumberFormat
import kotlin.math.roundToInt

internal fun formatNumber(value: Double): String =
    NumberFormat.getIntegerInstance().format(value.roundToInt())

/** A small heading that separates the showcase chapters without a heavy divider. */
@Composable
internal fun JourneySectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    supporting: String? = null,
) {
    Column(
        modifier = modifier.padding(top = 4.dp, start = 4.dp, end = 4.dp),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
        )
        if (supporting != null) {
            Spacer(Modifier.height(2.dp))
            Text(
                text = supporting,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/**
 * The merged hero/passport card: flights, distance, time in air and the
 * passport counts on one surface. Deliberately no background drawings or
 * watermarks; the gradient and typography carry the hierarchy.
 */
@Composable
internal fun JourneySummaryCard(
    stats: TravelStats,
    selectedYear: Int?,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    val ink = colorScheme.onPrimary
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        color = Color.Transparent,
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .background(Brush.linearGradient(listOf(colorScheme.primary, colorScheme.tertiary))),
        ) {
            Column(Modifier.padding(20.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(ink.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Flight,
                            contentDescription = null,
                            tint = ink,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = stringResource(R.string.flights_flown).uppercase(),
                        style = MaterialTheme.typography.labelMedium,
                        color = ink.copy(alpha = 0.82f),
                    )
                    Spacer(Modifier.weight(1f))
                    ScopePill(
                        text = selectedYear?.toString() ?: stringResource(R.string.all_time),
                        contentColor = ink,
                    )
                }
                Spacer(Modifier.height(14.dp))
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = stats.flights.toString(),
                        style = MaterialTheme.typography.displayLarge,
                        color = ink,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = stringResource(R.string.flights),
                        style = MaterialTheme.typography.titleMedium,
                        color = ink.copy(alpha = 0.85f),
                        modifier = Modifier.padding(bottom = 12.dp),
                    )
                }
                Spacer(Modifier.height(16.dp))
                Row {
                    SummaryMetric(
                        value = "${NumberFormat.getIntegerInstance().format(stats.distanceKm.roundToInt())} km",
                        label = stringResource(R.string.distance_flown),
                        color = ink,
                        modifier = Modifier.weight(1f),
                    )
                    SummaryMetric(
                        value = AiroTime.formatDuration(stats.duration),
                        label = stringResource(R.string.time_in_air),
                        color = ink,
                        modifier = Modifier.weight(1f),
                    )
                }
                Spacer(Modifier.height(16.dp))
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(ink.copy(alpha = 0.22f)),
                )
                Spacer(Modifier.height(14.dp))
                Row {
                    SummaryMetric(
                        value = stats.countries.toString(),
                        label = stringResource(R.string.countries_visited),
                        color = ink,
                        modifier = Modifier.weight(1f),
                    )
                    SummaryMetric(
                        value = stats.airports.toString(),
                        label = stringResource(R.string.airports_visited),
                        color = ink,
                        modifier = Modifier.weight(1f),
                    )
                    SummaryMetric(
                        value = stats.airlines.toString(),
                        label = stringResource(R.string.airlines_flown),
                        color = ink,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun SummaryMetric(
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
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = color.copy(alpha = 0.7f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun ScopePill(text: String, contentColor: Color) {
    Surface(
        shape = CircleShape,
        color = contentColor.copy(alpha = 0.16f),
        contentColor = contentColor,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        )
    }
}
