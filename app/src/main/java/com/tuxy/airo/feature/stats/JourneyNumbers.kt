package com.tuxy.airo.feature.stats

import androidx.compose.animation.BoundsTransform
import androidx.compose.animation.animateBounds
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.Route
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.LookaheadScope
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import com.tuxy.airo.R
import com.tuxy.airo.core.time.AiroTime
import com.tuxy.airo.core.model.TravelStats

/** The wide, ticket-cornered cards in the bento. */
private val SpotlightShape = RoundedCornerShape(
    topStart = 28.dp,
    topEnd = 28.dp,
    bottomEnd = 8.dp,
    bottomStart = 28.dp,
)

private data class NumberCardDetail(val label: String, val value: String)

private data class NumberCardSpec(
    val key: String,
    val icon: ImageVector,
    val value: String,
    val label: String,
    val container: Color,
    val contentColor: Color,
    val shape: Shape,
    val watermark: ImageVector? = null,
    val sparkline: List<Float> = emptyList(),
    val details: List<NumberCardDetail> = emptyList(),
)

/**
 * "By the numbers": five cards where tapping one expands it to the full width
 * with a springy bounds animation. The rest of the cards reflow around it and
 * only one card can be open at a time.
 */
@Composable
internal fun JourneyNumbersSection(stats: TravelStats, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val yearlyFlights = remember(stats.byYear) {
        stats.byYear.sortedBy { it.year }.map { it.flights.toFloat() }.takeLast(7)
    }
    val flightsValue = pluralStringResource(
        R.plurals.stats_flights_count,
        stats.flights,
        stats.flights,
    )
    val busiestYearSummary = stats.busiestYear?.let { year ->
        stats.byYear.firstOrNull { it.year == year }
    }
    val specs = listOf(
        NumberCardSpec(
            key = "avg_flight",
            icon = Icons.Outlined.Schedule,
            value = AiroTime.formatDuration(stats.averageFlightDuration),
            label = stringResource(R.string.stats_avg_flight),
            container = scheme.secondaryContainer,
            contentColor = scheme.onSecondaryContainer,
            shape = SpotlightShape,
            watermark = Icons.Outlined.Schedule,
            details = listOf(
                NumberCardDetail(
                    label = stringResource(R.string.time_in_air),
                    value = AiroTime.formatDuration(stats.duration),
                ),
                NumberCardDetail(
                    label = stringResource(R.string.stats_chart_flights),
                    value = flightsValue,
                ),
            ),
        ),
        NumberCardSpec(
            key = "busiest_year",
            icon = Icons.Outlined.CalendarMonth,
            value = stats.busiestYear?.toString() ?: "—",
            label = stringResource(R.string.stats_busiest_year),
            container = scheme.tertiaryContainer,
            contentColor = scheme.onTertiaryContainer,
            shape = MaterialTheme.shapes.large,
            sparkline = yearlyFlights,
            details = if (busiestYearSummary == null) {
                emptyList()
            } else {
                listOf(
                    NumberCardDetail(
                        label = stringResource(R.string.stats_chart_flights),
                        value = pluralStringResource(
                            R.plurals.stats_flights_count,
                            busiestYearSummary.flights,
                            busiestYearSummary.flights,
                        ),
                    ),
                    NumberCardDetail(
                        label = stringResource(R.string.distance_flown),
                        value = stringResource(
                            R.string.km,
                            formatNumber(busiestYearSummary.distanceKm),
                        ),
                    ),
                    NumberCardDetail(
                        label = stringResource(R.string.time_in_air),
                        value = AiroTime.formatDuration(busiestYearSummary.duration),
                    ),
                )
            },
        ),
        NumberCardSpec(
            key = "avg_distance",
            icon = Icons.Outlined.Route,
            value = stringResource(R.string.km, formatNumber(stats.averageDistanceKm)),
            label = stringResource(R.string.stats_avg_distance),
            container = scheme.primaryContainer,
            contentColor = scheme.onPrimaryContainer,
            shape = SpotlightShape,
            watermark = Icons.Outlined.Route,
            details = listOf(
                NumberCardDetail(
                    label = stringResource(R.string.distance_flown),
                    value = stringResource(R.string.km, formatNumber(stats.distanceKm)),
                ),
                NumberCardDetail(
                    label = stringResource(R.string.stats_chart_flights),
                    value = flightsValue,
                ),
            ),
        ),
        NumberCardSpec(
            key = "co2",
            icon = Icons.Outlined.Cloud,
            value = stringResource(R.string.co2_kg_value, formatNumber(stats.co2Kg)),
            label = stringResource(R.string.carbon_total),
            container = scheme.secondaryContainer,
            contentColor = scheme.onSecondaryContainer,
            shape = MaterialTheme.shapes.large,
            details = listOf(
                NumberCardDetail(
                    label = stringResource(R.string.stats_co2_per_flight),
                    value = stringResource(
                        R.string.co2_kg_value,
                        formatNumber(stats.co2PerFlightKg),
                    ),
                ),
                NumberCardDetail(
                    label = stringResource(R.string.stats_chart_flights),
                    value = flightsValue,
                ),
            ),
        ),
        NumberCardSpec(
            key = "longest_flight",
            icon = Icons.Outlined.Route,
            value = stats.longestFlight?.label ?: "—",
            label = stringResource(R.string.stats_longest_flight),
            container = scheme.tertiaryContainer,
            contentColor = scheme.onTertiaryContainer,
            shape = MaterialTheme.shapes.large,
            details = listOf(
                NumberCardDetail(
                    label = stringResource(R.string.distance_flown),
                    value = stats.longestFlight?.let {
                        stringResource(R.string.km, formatNumber(it.distanceKm))
                    } ?: "—",
                ),
                NumberCardDetail(
                    label = stringResource(R.string.time_in_air),
                    value = stats.longestFlight?.let {
                        AiroTime.formatDuration(it.duration)
                    } ?: "—",
                ),
            ),
        ),
    )
    var expandedKey by rememberSaveable(stats.selectedYear) { mutableStateOf<String?>(null) }

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        JourneySectionHeader(title = stringResource(R.string.stats_numbers))
        NumbersBento(
            specs = specs,
            expandedKey = expandedKey,
            onToggle = { key ->
                expandedKey = if (expandedKey == key) null else key
            },
        )
    }
}

@Composable
private fun NumbersBento(
    specs: List<NumberCardSpec>,
    expandedKey: String?,
    onToggle: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val gap = 10.dp
    val bounceTransform = remember {
        object : BoundsTransform {
            override fun createAnimationSpec(
                initialBounds: Rect,
                targetBounds: Rect,
            ): FiniteAnimationSpec<Rect> = spring<Rect>(
                dampingRatio = Spring.DampingRatioLowBouncy,
                stiffness = Spring.StiffnessMediumLow,
            )
        }
    }
    LookaheadScope {
        Layout(
            content = {
                specs.forEach { spec ->
                    key(spec.key) {
                        JourneyNumberCard(
                            spec = spec,
                            expanded = expandedKey == spec.key,
                            onClick = { onToggle(spec.key) },
                            modifier = Modifier.animateBounds(
                                lookaheadScope = this@LookaheadScope,
                                boundsTransform = bounceTransform,
                            ),
                        )
                    }
                }
            },
            modifier = modifier.fillMaxWidth(),
        ) { measurables, constraints ->
            val width = constraints.maxWidth
            val gapPx = gap.roundToPx()
            val halfWidth = ((width - gapPx) / 2).coerceAtLeast(1)
            val unboundedHeight = constraints.maxHeight == Constraints.Infinity
            val baseHeight = 140.dp.roundToPx().let { preferred ->
                if (unboundedHeight) preferred else preferred.coerceAtMost(constraints.maxHeight)
            }
            val expandedIndex = specs.indexOfFirst { it.key == expandedKey }.takeIf { it >= 0 }
            val placements = mutableListOf<Triple<Placeable, Int, Int>>()

            fun measureCard(index: Int, cardWidth: Int, expanded: Boolean): Placeable =
                measurables[index].measure(
                    Constraints(
                        minWidth = cardWidth,
                        maxWidth = cardWidth,
                        minHeight = baseHeight,
                        maxHeight = if (expanded) constraints.maxHeight else baseHeight,
                    ),
                )

            var bottom = 0
            if (expandedIndex != null) {
                // The open card takes the top row at full width; everything
                // else pairs up beneath it so there are never half rows left
                // dangling because of the open card's old position.
                val expandedCard = measureCard(expandedIndex, width, expanded = true)
                placements += Triple(expandedCard, 0, 0)
                bottom = expandedCard.height
                val remaining = specs.indices.filter { it != expandedIndex }
                var index = 0
                while (index < remaining.size) {
                    bottom += gapPx
                    val left = measureCard(remaining[index], halfWidth, expanded = false)
                    val right = remaining.getOrNull(index + 1)?.let {
                        measureCard(it, halfWidth, expanded = false)
                    }
                    placements += Triple(left, 0, bottom)
                    if (right != null) placements += Triple(right, halfWidth + gapPx, bottom)
                    bottom += left.height
                    index += 2
                }
            } else {
                // Resting state: the first four cards form two half rows and
                // the total-emissions card closes the bento at full width.
                val halfIndices = specs.indices.toList().dropLast(1)
                var index = 0
                while (index < halfIndices.size) {
                    if (index > 0) bottom += gapPx
                    val left = measureCard(halfIndices[index], halfWidth, expanded = false)
                    val right = halfIndices.getOrNull(index + 1)?.let {
                        measureCard(it, halfWidth, expanded = false)
                    }
                    placements += Triple(left, 0, bottom)
                    if (right != null) placements += Triple(right, halfWidth + gapPx, bottom)
                    bottom += left.height
                    index += 2
                }
                if (specs.isNotEmpty()) {
                    if (halfIndices.isNotEmpty()) bottom += gapPx
                    val closingCard = measureCard(specs.lastIndex, width, expanded = false)
                    placements += Triple(closingCard, 0, bottom)
                    bottom += closingCard.height
                }
            }
            val totalHeight = if (unboundedHeight) bottom else bottom.coerceAtMost(constraints.maxHeight)
            layout(width, totalHeight) {
                placements.forEach { (placeable, x, y) ->
                    placeable.placeRelative(x, y)
                }
            }
        }
    }
}

@Composable
private fun JourneyNumberCard(
    spec: NumberCardSpec,
    expanded: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = if (expanded) MaterialTheme.shapes.extraLarge else spec.shape
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioLowBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "numberChevron",
    )
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = shape,
        color = spec.container,
        contentColor = spec.contentColor,
        shadowElevation = if (expanded) 4.dp else 0.dp,
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .clip(shape),
        ) {
            val watermark = spec.watermark
            if (!expanded && watermark != null) {
                Icon(
                    imageVector = watermark,
                    contentDescription = null,
                    tint = spec.contentColor.copy(alpha = 0.12f),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(8.dp)
                        .size(64.dp),
                )
            }
            Column(
                Modifier
                    .fillMaxSize()
                    .padding(16.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(spec.contentColor.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = spec.icon,
                            contentDescription = null,
                            tint = spec.contentColor,
                            modifier = Modifier.size(17.dp),
                        )
                    }
                    Spacer(Modifier.weight(1f))
                    if (spec.sparkline.size > 1) {
                        MomentSparkline(
                            values = spec.sparkline,
                            color = spec.contentColor,
                            modifier = Modifier
                                .width(40.dp)
                                .height(22.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                    }
                    Icon(
                        imageVector = Icons.Filled.ExpandMore,
                        contentDescription = null,
                        tint = spec.contentColor.copy(alpha = 0.75f),
                        modifier = Modifier
                            .size(20.dp)
                            .rotate(chevronRotation),
                    )
                }
                if (expanded) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = spec.value,
                        style = MaterialTheme.typography.headlineMedium,
                        color = spec.contentColor,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = spec.label,
                        style = MaterialTheme.typography.labelMedium,
                        color = spec.contentColor.copy(alpha = 0.78f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (spec.details.isNotEmpty()) {
                        Spacer(Modifier.height(12.dp))
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .height(1.dp)
                                .background(spec.contentColor.copy(alpha = 0.18f)),
                        )
                        Spacer(Modifier.height(8.dp))
                        spec.details.forEach { detail ->
                            NumberDetailRow(detail, spec.contentColor)
                        }
                    }
                } else {
                    Spacer(Modifier.weight(1f))
                    Text(
                        text = spec.value,
                        style = MaterialTheme.typography.headlineSmall,
                        color = spec.contentColor,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = spec.label,
                        style = MaterialTheme.typography.labelMedium,
                        color = spec.contentColor.copy(alpha = 0.78f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun NumberDetailRow(detail: NumberCardDetail, color: Color) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = detail.label,
            style = MaterialTheme.typography.labelMedium,
            color = color.copy(alpha = 0.74f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = detail.value,
            style = MaterialTheme.typography.titleSmall,
            color = color,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun MomentSparkline(
    values: List<Float>,
    color: Color,
    modifier: Modifier = Modifier,
) {
    if (values.isEmpty()) return
    Canvas(modifier) {
        val max = values.maxOrNull()?.takeIf { it > 0f } ?: 1f
        val gap = 3.dp.toPx()
        val barWidth = ((size.width - gap * (values.size - 1)) / values.size).coerceAtLeast(1f)
        values.forEachIndexed { index, value ->
            val fraction = (value / max).coerceIn(0f, 1f)
            val barHeight = ((size.height - 2.dp.toPx()) * fraction).coerceAtLeast(2.dp.toPx())
            drawRoundRect(
                color = color.copy(alpha = if (value == max) 0.85f else 0.35f),
                topLeft = Offset(index * (barWidth + gap), size.height - barHeight),
                size = Size(barWidth, barHeight),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f),
            )
        }
    }
}
