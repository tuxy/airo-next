package com.tuxy.airo.core.model

import java.time.Duration
import kotlin.math.roundToInt

enum class DelayIndexLevel {
    Low,
    Moderate,
    High;

    companion object {
        fun fromScore(score: Int): DelayIndexLevel = when {
            score <= 3 -> Low
            score <= 6 -> Moderate
            else -> High
        }
    }
}

/**
 * A compact 0-10 delay reading for one airport board.
 *
 * [score] is derived from the average positive delay across the board's
 * scheduled movements, where a revised departure/arrival later than the
 * scheduled time counts as delay. Early revisions are treated as on time and
 * flights without a revised time are treated as on schedule.
 */
data class AirportDelayIndex(
    val score: Int,
    val level: DelayIndexLevel,
    val assessedFlights: Int,
    val delayedFlights: Int,
    val averageDelayMinutes: Int,
) {
    val hasData: Boolean get() = assessedFlights > 0
}

object AirportDelayIndexCalculator {

    const val MAX_SCORE = 10

    /** A flight at least this many minutes late counts as delayed. */
    const val DELAY_THRESHOLD_MINUTES = 5L

    /** Average delay minutes per point on the 0-10 scale (30 min = 10). */
    private const val MINUTES_PER_SCORE_POINT = 3.0

    /**
     * @return null when the board has no flight with a scheduled movement.
     *         Compute from the board's own flights only; no network access.
     */
    fun calculate(flights: List<BoardFlight>): AirportDelayIndex? {
        val delays = flights.mapNotNull { flight ->
            val scheduled = flight.scheduledAt ?: return@mapNotNull null
            val revised = flight.revisedAt
            if (revised == null) {
                0L
            } else {
                Duration.between(scheduled, revised).toMinutes().coerceAtLeast(0L)
            }
        }
        if (delays.isEmpty()) return null

        val averageDelayMinutes = delays.average()
        val score = (averageDelayMinutes / MINUTES_PER_SCORE_POINT)
            .roundToInt()
            .coerceIn(0, MAX_SCORE)

        return AirportDelayIndex(
            score = score,
            level = DelayIndexLevel.fromScore(score),
            assessedFlights = delays.size,
            delayedFlights = delays.count { it >= DELAY_THRESHOLD_MINUTES },
            averageDelayMinutes = averageDelayMinutes.roundToInt(),
        )
    }
}
