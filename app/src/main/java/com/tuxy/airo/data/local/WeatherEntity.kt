package com.tuxy.airo.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

/** Cached METAR. Kept small and disposable; weather is refreshed opportunistically. */
@Entity(tableName = "weather_cache")
data class WeatherEntity(
    @PrimaryKey val icao: String,
    val stationName: String = "",
    val raw: String = "",
    val temperatureC: Double? = null,
    val dewpointC: Double? = null,
    val windDirectionDeg: Int? = null,
    val windSpeedKt: Int? = null,
    val visibility: String = "",
    val pressureHpa: Double? = null,
    val flightCategory: String = "",
    val clouds: String = "",
    val observedAtUtc: Long? = null,
    val fetchedAtUtc: Long = System.currentTimeMillis(),
)

data class WeatherSnapshot(
    val icao: String,
    val stationName: String,
    val raw: String,
    val temperatureC: Double?,
    val dewpointC: Double?,
    val windDirectionDeg: Int?,
    val windSpeedKt: Int?,
    val visibility: String,
    val pressureHpa: Double?,
    val flightCategory: String,
    val clouds: String,
    val observedAt: java.time.Instant?,
    val fetchedAt: java.time.Instant,
) {
    fun toEntity(): WeatherEntity = WeatherEntity(
        icao = icao,
        stationName = stationName,
        raw = raw,
        temperatureC = temperatureC,
        dewpointC = dewpointC,
        windDirectionDeg = windDirectionDeg,
        windSpeedKt = windSpeedKt,
        visibility = visibility,
        pressureHpa = pressureHpa,
        flightCategory = flightCategory,
        clouds = clouds,
        observedAtUtc = observedAt?.toEpochMilli(),
        fetchedAtUtc = fetchedAt.toEpochMilli(),
    )
}

fun WeatherEntity.toSnapshot(): WeatherSnapshot = WeatherSnapshot(
    icao = icao,
    stationName = stationName,
    raw = raw,
    temperatureC = temperatureC,
    dewpointC = dewpointC,
    windDirectionDeg = windDirectionDeg,
    windSpeedKt = windSpeedKt,
    visibility = visibility,
    pressureHpa = pressureHpa,
    flightCategory = flightCategory,
    clouds = clouds,
    observedAt = observedAtUtc?.let(java.time.Instant::ofEpochMilli),
    fetchedAt = java.time.Instant.ofEpochMilli(fetchedAtUtc),
)
