package com.tuxy.airo.core.model

/**
 * AeroDataBox status values, normalised. "Canceled" and "Cancelled" both occur
 * in the wild, so parsing is case- and spelling-tolerant.
 */
enum class FlightStatus {
    Unknown,
    Expected,
    EnRoute,
    CheckIn,
    Boarding,
    GateClosed,
    Departed,
    Delayed,
    Approaching,
    Arrived,
    Cancelled,
    Diverted,
    CanceledUncertain;

    val isTerminal: Boolean
        get() = this == Arrived || this == Cancelled || this == Diverted

    val isDisrupted: Boolean
        get() = this == Cancelled || this == Diverted || this == Delayed || this == CanceledUncertain

    companion object {
        fun fromApi(value: String?): FlightStatus = when (value?.trim()?.lowercase()) {
            "expected" -> Expected
            "enroute", "en route" -> EnRoute
            "checkin", "check in", "check-in" -> CheckIn
            "boarding" -> Boarding
            "gateclosed", "gate closed" -> GateClosed
            "departed" -> Departed
            "delayed" -> Delayed
            "approaching" -> Approaching
            "arrived" -> Arrived
            "canceled", "cancelled" -> Cancelled
            "diverted" -> Diverted
            "canceleduncertain", "cancelleduncertain" -> CanceledUncertain
            else -> Unknown
        }
    }
}

/** A human-facing stage derived from status and effective times. */
enum class FlightPhase {
    Planned,
    CheckIn,
    Boarding,
    GateClosed,
    Departed,
    EnRoute,
    Landing,
    Landed,
    Cancelled,
    Diverted,
}
