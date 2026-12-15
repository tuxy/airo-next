package com.tuxy.airo.background

import com.tuxy.airo.core.model.Flight
import com.tuxy.airo.core.model.FlightStatus
import com.tuxy.airo.data.prefs.RefreshMode
import java.time.Duration
import java.time.Instant

enum class RefreshReason {
    NoUpcomingFlights,
    ActiveFlight,
    DepartureWithinHour,
    DepartureToday,
    DepartureThisWeek,
    DepartureLater,
    FixedInterval,
}

data class RefreshPlan(
    val delay: Duration?,
    val reason: RefreshReason,
)

/**
 * Battery-aware refresh cadence.
 *
 * The app does not poll on a fixed global timer. It looks at the nearest
 * upcoming flight, polls only as often as that flight could plausibly change,
 * and stops entirely when nothing is upcoming. While airborne the cadence is
 * relaxed because position updates are expensive and rarely change the plan.
 */
object RefreshPolicy {

    fun plan(
        flights: List<Flight>,
        mode: RefreshMode,
        fixedIntervalHours: Int,
        now: Instant = Instant.now(),
    ): RefreshPlan {
        val upcoming = flights.filter {
            it.isUpcoming(now) && it.status != FlightStatus.Cancelled
        }
        val awaitingLanding = flights.filter {
            it.status in setOf(
                FlightStatus.Departed,
                FlightStatus.EnRoute,
                FlightStatus.Approaching,
            ) &&
                !it.effectiveArrival.isAfter(now) &&
                it.effectiveArrival.isAfter(now.minus(Duration.ofDays(2)))
        }
        if (awaitingLanding.isNotEmpty()) {
            return RefreshPlan(Duration.ofMinutes(15), RefreshReason.ActiveFlight)
        }
        if (upcoming.isEmpty()) {
            return RefreshPlan(null, RefreshReason.NoUpcomingFlights)
        }

        if (mode == RefreshMode.Fixed) {
            return RefreshPlan(
                delay = Duration.ofHours(fixedIntervalHours.toLong().coerceIn(1, 168)),
                reason = RefreshReason.FixedInterval,
            )
        }

        val active = upcoming
            .filter { it.hasDeparted(now) && !it.hasArrived(now) }
            .minByOrNull { it.effectiveArrival }
        if (active != null) {
            return RefreshPlan(Duration.ofMinutes(30), RefreshReason.ActiveFlight)
        }

        val next = upcoming.minByOrNull { it.effectiveDeparture } ?: return RefreshPlan(
            null,
            RefreshReason.NoUpcomingFlights,
        )
        val untilDeparture = Duration.between(now, next.effectiveDeparture)
        val delay = when {
            untilDeparture <= Duration.ofHours(1) -> Duration.ofMinutes(15)
            untilDeparture <= Duration.ofHours(6) -> Duration.ofMinutes(30)
            untilDeparture <= Duration.ofHours(24) -> Duration.ofHours(2)
            untilDeparture <= Duration.ofHours(72) -> Duration.ofHours(4)
            untilDeparture <= Duration.ofDays(7) -> Duration.ofHours(8)
            else -> Duration.ofHours(24)
        }
        val reason = when {
            untilDeparture <= Duration.ofHours(1) -> RefreshReason.DepartureWithinHour
            untilDeparture <= Duration.ofHours(24) -> RefreshReason.DepartureToday
            untilDeparture <= Duration.ofDays(7) -> RefreshReason.DepartureThisWeek
            else -> RefreshReason.DepartureLater
        }
        return RefreshPlan(delay, reason)
    }
}
