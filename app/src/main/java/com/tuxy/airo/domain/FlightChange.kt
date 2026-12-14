package com.tuxy.airo.domain

import com.tuxy.airo.core.model.FlightStatus
import java.time.Instant

enum class ChangeField {
    Gate,
    Terminal,
    Baggage,
    CheckInDesk,
}

sealed interface ChangeItem {
    data class Status(val from: FlightStatus, val to: FlightStatus) : ChangeItem
    data class Value(val field: ChangeField, val from: String, val to: String) : ChangeItem
    data class Time(
        val departure: Boolean,
        val from: Instant,
        val to: Instant,
    ) : ChangeItem
}

/** One flight's user-relevant changes, grouped into a single notification. */
data class FlightChange(
    val flightId: Long,
    val callSign: String,
    val originIata: String,
    val destinationIata: String,
    val originZone: String,
    val destinationZone: String,
    val items: List<ChangeItem>,
) {
    val hasChanges: Boolean get() = items.isNotEmpty()
}
