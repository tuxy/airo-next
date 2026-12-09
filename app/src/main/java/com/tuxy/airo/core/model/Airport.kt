package com.tuxy.airo.core.model

import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * Airport identity as Airo needs it. Coordinates and the Olson time zone are
 * optional at the model level because the API can omit them; the offline
 * airport directory fills them in when possible.
 */
data class Airport(
    val iata: String = "",
    val icao: String = "",
    val name: String = "",
    val city: String = "",
    val countryCode: String = "",
    val latitude: Double? = null,
    val longitude: Double? = null,
    val timeZoneId: String = "UTC",
) {
    val timeZone: ZoneId
        get() = runCatching { ZoneId.of(timeZoneId.ifBlank { "UTC" }) }.getOrDefault(ZoneId.of("UTC"))

    val hasCoordinates: Boolean
        get() = latitude != null && longitude != null &&
            latitude.isFinite() && longitude.isFinite() &&
            latitude in -90.0..90.0 && longitude in -180.0..180.0

    val displayName: String
        get() = name.ifBlank { city.ifBlank { iata } }

    val shortPlace: String
        get() = city.ifBlank { name.ifBlank { iata } }

    fun localTime(instant: Instant): ZonedDateTime = instant.atZone(timeZone)

    fun offsetAt(instant: Instant): Int = timeZone.rules.getOffset(instant).totalSeconds
}

data class Airline(
    val iata: String = "",
    val icao: String = "",
    val name: String = "",
) {
    val displayName: String
        get() = name.ifBlank { iata.ifBlank { "Unknown airline" } }
}

data class Aircraft(
    val model: String = "",
    val registration: String = "",
    val photoUrl: String = "",
    val photoAuthor: String = "",
    val photoAuthorUrl: String = "",
    val photoLicense: String = "",
) {
    val hasPhoto: Boolean get() = photoUrl.isNotBlank()
}

data class LivePosition(
    val latitude: Double,
    val longitude: Double,
    val altitudeMeters: Double? = null,
    val groundSpeedKmh: Double? = null,
    val trackDegrees: Double? = null,
    val reportedAt: Instant? = null,
) {
    val hasFix: Boolean
        get() = latitude.isFinite() && longitude.isFinite() &&
            latitude in -90.0..90.0 && longitude in -180.0..180.0
}
