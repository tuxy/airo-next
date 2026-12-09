package com.tuxy.airo.core.model

import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.roundToInt

/**
 * Distance-based CO₂e estimate for one passenger.
 *
 * Factors are deliberately conservative and transparent, in kg CO₂e per
 * passenger-kilometre, before any radiative-forcing multiplier:
 *   economy 0.115 · premium 0.170 · business 0.230 · first 0.290
 *
 * Short flights carry a load-factor/uplift penalty, long flights a small
 * efficiency credit. This is an indicative figure, not an offset calculation.
 */
object CarbonEstimator {
    fun estimateKg(distanceKm: Double, cabin: CabinClass = CabinClass.Economy): Double {
        if (!distanceKm.isFinite() || distanceKm <= 0.0) return 0.0
        val factor = when (cabin) {
            CabinClass.Economy -> 0.115
            CabinClass.PremiumEconomy -> 0.170
            CabinClass.Business -> 0.230
            CabinClass.First -> 0.290
            CabinClass.Unknown -> 0.115
        }
        val haulFactor = when {
            distanceKm < 800 -> 1.30
            distanceKm < 1_500 -> 1.18
            distanceKm > 8_000 -> 0.92
            else -> 1.0
        }
        return (distanceKm * factor * haulFactor * 10.0).roundToInt() / 10.0
    }

    fun roundedKg(value: Double): Int = value.roundToInt()

    /** A deliberately simple, transparent band for the estimate. */
    fun impact(kg: Double): CarbonImpact = when {
        kg < 150.0 -> CarbonImpact.Low
        kg < 600.0 -> CarbonImpact.Medium
        else -> CarbonImpact.High
    }
}

enum class CarbonImpact {
    Low,
    Medium,
    High,
}

/**
 * A practical jet-lag plan. It intentionally gives only sleep-timing guidance,
 * not medical advice, and normalises the time-zone difference to the shortest
 * body-clock shift (-12..+12 hours).
 */
data class JetLagPlan(
    val shiftHours: Double,
    val eastbound: Boolean,
    val nightlyMinutes: Int,
    val nights: Int,
    val significant: Boolean,
) {
    val shiftLabel: String
        get() {
            val sign = if (shiftHours >= 0) "+" else "−"
            val whole = abs(shiftHours).toInt()
            val half = if (abs(shiftHours) - whole >= 0.5) ".5" else ""
            return "$sign$whole$half h"
        }
}

object JetLagPlanner {
    fun plan(originOffsetSeconds: Int, destinationOffsetSeconds: Int): JetLagPlan {
        var hours = (destinationOffsetSeconds - originOffsetSeconds) / 3600.0
        while (hours > 12.0) hours -= 24.0
        while (hours <= -12.0) hours += 24.0

        val magnitude = abs(hours)
        val significant = magnitude >= 2.0
        if (!significant) {
            return JetLagPlan(
                shiftHours = hours,
                eastbound = hours > 0,
                nightlyMinutes = 0,
                nights = 0,
                significant = false,
            )
        }

        val nights = ceil(magnitude / 1.5).toInt().coerceIn(2, 5)
        val rawMinutes = (magnitude * 60.0 / nights).toInt()
        val nightly = ((rawMinutes + 7) / 15 * 15).coerceIn(15, 90)
        return JetLagPlan(
            shiftHours = hours,
            eastbound = hours > 0,
            nightlyMinutes = nightly,
            nights = nights,
            significant = true,
        )
    }
}
