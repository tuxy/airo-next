package com.tuxy.airo.ui.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.draw.shadow
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Flight
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import coil3.compose.SubcomposeAsyncImage
import coil3.compose.SubcomposeAsyncImageContent
import com.tuxy.airo.R
import com.tuxy.airo.core.model.Airline
import com.tuxy.airo.core.model.Airport
import com.tuxy.airo.core.model.FlightPhase
import com.tuxy.airo.core.model.FlightStatus
import com.tuxy.airo.core.model.Layover
import com.tuxy.airo.data.local.WeatherSnapshot
import com.tuxy.airo.data.prefs.TemperatureUnit
import com.tuxy.airo.ui.text.phaseLabel
import com.tuxy.airo.ui.text.statusLabel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import java.time.Duration
import java.time.Instant
import kotlin.math.roundToInt

/** One clock ticker per screen, paused while the screen is not started. */
@Composable
fun rememberNow(intervalMs: Long = 60_000L): Instant {
    val lifecycleOwner = LocalLifecycleOwner.current
    var now by remember { mutableStateOf(Instant.now()) }
    LaunchedEffect(lifecycleOwner) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (isActive) {
                now = Instant.now()
                delay(intervalMs)
            }
        }
    }
    return now
}

@Composable
fun AiroCard(
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.surfaceContainerLow,
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    content: @Composable () -> Unit,
) {
    Surface(
        modifier = modifier
            .clip(MaterialTheme.shapes.large)
            .then(
                when {
                    onLongClick != null -> Modifier.combinedClickable(
                        onClick = { onClick?.invoke() },
                        onLongClick = onLongClick,
                    )
                    onClick != null -> Modifier.clickable(onClick = onClick)
                    else -> Modifier
                },
            ),
        shape = MaterialTheme.shapes.large,
        color = color,
        tonalElevation = 1.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
    ) {
        Box(Modifier.padding(contentPadding)) { content() }
    }
}

@Composable
fun AiroLogo(
    modifier: Modifier = Modifier,
    size: androidx.compose.ui.unit.Dp = 40.dp,
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(androidx.compose.ui.graphics.Color(0xFF0E2A3D)),
        contentAlignment = androidx.compose.ui.Alignment.Center,
    ) {
        Image(
            painter = painterResource(R.drawable.ic_airo_wing),
            contentDescription = stringResource(R.string.airo_logo),
            contentScale = androidx.compose.ui.layout.ContentScale.Fit,
            modifier = Modifier.fillMaxSize().padding(size * 0.12f),
        )
    }
}

@Composable
fun AiroTopBar(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    leading: (@Composable () -> Unit)? = null,
    actions: @Composable () -> Unit = {},
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = if (leading != null) 8.dp else 20.dp, end = 12.dp, top = 10.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        leading?.invoke()
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) { actions() }
    }
}

@Composable
fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    action: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.weight(1f),
        )
        action?.invoke()
    }
}

@Composable
fun StatusPill(
    status: FlightStatus,
    modifier: Modifier = Modifier,
) {
    val label = statusLabel(androidx.compose.ui.platform.LocalContext.current, status)
    StatusPill(text = label, tone = statusTone(status), modifier = modifier)
}

@Composable
fun PhasePill(
    phase: FlightPhase,
    modifier: Modifier = Modifier,
) {
    val label = phaseLabel(androidx.compose.ui.platform.LocalContext.current, phase)
    StatusPill(text = label, tone = phaseTone(phase), modifier = modifier)
}

enum class StatusTone { Neutral, Positive, Warning, Critical, Info }

@Composable
fun StatusPill(
    text: String,
    tone: StatusTone,
    modifier: Modifier = Modifier,
) {
    val colors = statusPillColors(tone)
    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = colors.first,
        contentColor = colors.second,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(
                Modifier
                    .size(6.dp)
                    .background(colors.second, CircleShape),
            )
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
            )
        }
    }
}

@Composable
fun statusPillColors(tone: StatusTone): Pair<Color, Color> {
    val scheme = MaterialTheme.colorScheme
    return when (tone) {
        StatusTone.Neutral -> scheme.surfaceContainerHighest to scheme.onSurfaceVariant
        StatusTone.Positive -> scheme.primaryContainer to scheme.onPrimaryContainer
        StatusTone.Warning -> scheme.secondaryContainer to scheme.onSecondaryContainer
        StatusTone.Critical -> scheme.errorContainer to scheme.onErrorContainer
        StatusTone.Info -> scheme.tertiaryContainer to scheme.onTertiaryContainer
    }
}

fun statusTone(status: FlightStatus): StatusTone = when (status) {
    FlightStatus.Cancelled, FlightStatus.Diverted, FlightStatus.CanceledUncertain -> StatusTone.Critical
    FlightStatus.Delayed -> StatusTone.Warning
    FlightStatus.Boarding, FlightStatus.Departed, FlightStatus.EnRoute,
    FlightStatus.Approaching, FlightStatus.GateClosed -> StatusTone.Info
    FlightStatus.Arrived -> StatusTone.Positive
    FlightStatus.CheckIn -> StatusTone.Positive
    else -> StatusTone.Neutral
}

fun phaseTone(phase: FlightPhase): StatusTone = when (phase) {
    FlightPhase.Cancelled, FlightPhase.Diverted -> StatusTone.Critical
    FlightPhase.CheckIn, FlightPhase.Boarding, FlightPhase.Departed,
    FlightPhase.EnRoute, FlightPhase.Landing, FlightPhase.GateClosed -> StatusTone.Info
    FlightPhase.Landed -> StatusTone.Positive
    else -> StatusTone.Neutral
}

@Composable
fun SegmentedTabs(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .padding(4.dp),
    ) {
        val count = options.size.coerceAtLeast(1)
        val spacing = 4.dp
        val itemWidth = (maxWidth - spacing * (count - 1)) / count
        val indicatorOffset by animateDpAsState(
            targetValue = itemWidth * selectedIndex + spacing * selectedIndex,
            label = "segmentedIndicator",
        )

        Row(Modifier.fillMaxWidth()) {
            Box(
                Modifier
                    .offset(x = indicatorOffset)
                    .width(itemWidth)
                    .height(38.dp)
                    .shadow(1.dp, CircleShape)
                    .background(MaterialTheme.colorScheme.surface, CircleShape),
            )
            Spacer(Modifier.width(0.dp))
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(spacing),
        ) {
            options.forEachIndexed { index, label ->
                val selected = index == selectedIndex
                val interactionSource = remember { MutableInteractionSource() }
                val content = if (selected) {
                    MaterialTheme.colorScheme.onSurface
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(38.dp)
                        .clip(CircleShape)
                        .clickable(
                            interactionSource = interactionSource,
                            indication = null,
                        ) { onSelect(index) },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge,
                        color = content,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
fun AirlineMark(
    airline: Airline,
    modifier: Modifier = Modifier,
    size: Int = 40,
) {
    Box(
        modifier = modifier
            .size(size.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceContainerHighest),
        contentAlignment = Alignment.Center,
    ) {
        if (airline.icao.isNotBlank()) {
            SubcomposeAsyncImage(
                model = "https://raw.githubusercontent.com/Jxck-S/airline-logos/main/radarbox_logos/${airline.icao}.png",
                contentDescription = stringResource(R.string.cd_airline_logo),
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize().padding(6.dp),
                loading = {},
                error = {
                    Text(
                        text = airline.iata.ifBlank { "✈" },
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                },
                success = { SubcomposeAsyncImageContent() },
            )
        } else {
            Text(
                text = airline.iata.ifBlank { "✈" },
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
fun LabelValue(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    emphasize: Boolean = false,
    valueColor: Color = MaterialTheme.colorScheme.onSurface,
) {
    Column(modifier) {
        Text(
            text = label.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(3.dp))
        Text(
            text = value,
            style = if (emphasize) {
                MaterialTheme.typography.titleMedium
            } else {
                MaterialTheme.typography.bodyMedium
            },
            fontWeight = if (emphasize) FontWeight.SemiBold else FontWeight.Normal,
            color = valueColor,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun InfoChip(
    text: String,
    modifier: Modifier = Modifier,
    leading: (@Composable () -> Unit)? = null,
) {
    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            leading?.invoke()
            Text(text, style = MaterialTheme.typography.labelMedium, maxLines = 1)
        }
    }
}

/** A route line with a moving aircraft marker. */
@Composable
fun FlightProgressLine(
    progress: Float,
    modifier: Modifier = Modifier,
    height: Int = 28,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    trackColor: Color = MaterialTheme.colorScheme.outlineVariant,
    markerContentColor: Color = MaterialTheme.colorScheme.onPrimary,
) {
    val animated by animateFloatAsState(progress.coerceIn(0f, 1f), label = "flightProgress")
    val track = trackColor
    val accent = accentColor
    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(height.dp),
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val y = size.height / 2f
            val start = 10.dp.toPx()
            val end = size.width - 10.dp.toPx()
            drawLine(
                color = track,
                start = Offset(start, y),
                end = Offset(end, y),
                strokeWidth = 3.dp.toPx(),
                cap = StrokeCap.Round,
            )
            drawLine(
                color = accent,
                start = Offset(start, y),
                end = Offset(start + (end - start) * animated, y),
                strokeWidth = 3.dp.toPx(),
                cap = StrokeCap.Round,
            )
            drawCircle(color = accent, radius = 4.dp.toPx(), center = Offset(start, y))
            drawCircle(
                color = accent.copy(alpha = 0.25f),
                radius = 8.dp.toPx(),
                center = Offset(start + (end - start) * animated, y),
            )
        }
        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .offset(x = (maxWidth - 22.dp) * animated)
                .size(22.dp)
                .background(accent, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Filled.Flight,
                contentDescription = null,
                tint = markerContentColor,
                modifier = Modifier
                    .size(14.dp)
                    .rotate(90f),
            )
        }
    }
}

@Composable
fun EmptyState(
    title: String,
    body: String,
    modifier: Modifier = Modifier,
    icon: (@Composable () -> Unit)? = null,
    action: (@Composable () -> Unit)? = null,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 32.dp, vertical = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        icon?.invoke()
        Spacer(Modifier.height(14.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = body,
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (action != null) {
            Spacer(Modifier.height(20.dp))
            action()
        }
    }
}

@Composable
fun LayoverChip(layover: Layover, modifier: Modifier = Modifier) {
    val tone = when {
        layover.isNegative -> StatusTone.Critical
        layover.isShort -> StatusTone.Warning
        else -> StatusTone.Neutral
    }
    val colors = statusPillColors(tone)
    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = colors.first,
        contentColor = colors.second,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Text(
                text = if (layover.isNegative) {
                    "Connection impossible"
                } else {
                    "${layover.airport.iata} · ${formatShortDuration(layover.duration)}"
                },
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
            )
        }
    }
}

@Composable
fun WeatherCard(
    airport: Airport,
    snapshot: WeatherSnapshot?,
    unit: TemperatureUnit,
    loading: Boolean,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
) {
    AiroCard(
        modifier = modifier,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        onClick = onClick,
    ) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    airport.iata,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    airport.shortPlace,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (loading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                    )
                } else if (onClick != null && snapshot != null) {
                    Icon(
                        Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = stringResource(R.string.weather_details),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            if (snapshot == null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Outlined.CloudOff,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.outline,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        stringResource(R.string.weather_unavailable),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        temperatureText(snapshot.temperatureC, unit),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            windText(snapshot),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            "Vis ${snapshot.visibility.ifBlank { "—" }} · ${snapshot.flightCategory.ifBlank { "—" }}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

            }
        }
    }
}

fun temperatureText(celsius: Double?, unit: TemperatureUnit): String {
    if (celsius == null) return "—"
    return when (unit) {
        TemperatureUnit.Celsius -> "${celsius.roundToInt()}°C"
        TemperatureUnit.Fahrenheit -> "${(celsius * 9 / 5 + 32).roundToInt()}°F"
    }
}

fun windText(snapshot: WeatherSnapshot): String {
    val direction = snapshot.windDirectionDeg?.let { "$it° " } ?: ""
    val speed = snapshot.windSpeedKt?.let { "$it kt" } ?: "calm"
    return "Wind $direction$speed"
}

fun formatShortDuration(duration: Duration): String {
    val minutes = duration.toMinutes().coerceAtLeast(0)
    return if (minutes >= 60) "${minutes / 60}h ${minutes % 60}m" else "${minutes}m"
}

@Composable
fun ConnectionBadge(online: Boolean, modifier: Modifier = Modifier) {
    InfoChip(
        text = if (online) "Online" else stringResource(R.string.offline),
        modifier = modifier,
        leading = {
            Icon(
                Icons.Filled.Wifi,
                contentDescription = null,
                modifier = Modifier.size(12.dp),
            )
        },
    )
}

@Composable
fun HeroGradient(primary: Color, secondary: Color): Brush = Brush.linearGradient(
    listOf(
        primary.copy(alpha = 0.92f),
        secondary.copy(alpha = 0.72f),
    ),
)

@Composable
fun Divider(modifier: Modifier = Modifier) {
    HorizontalDivider(
        modifier = modifier,
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
    )
}
