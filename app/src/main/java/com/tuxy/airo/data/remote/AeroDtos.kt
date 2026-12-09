package com.tuxy.airo.data.remote

import com.squareup.moshi.Json

/*
 * Hand-written DTOs for the AeroDataBox contract. They are deliberately
 * nullable and defaulted: incomplete "stub" flights are common, and the mapper
 * decides which ones are usable. Keeping DTOs separate from Room and the
 * domain model means API changes stop here.
 */

data class FlightDto(
    val number: String = "",
    val callSign: String? = null,
    val status: String? = null,
    val lastUpdatedUtc: String? = null,
    val departure: MovementDto? = null,
    val arrival: MovementDto? = null,
    val airline: AirlineDto? = null,
    val aircraft: AircraftDto? = null,
    val location: LocationDto? = null,
    val greatCircleDistance: DistanceDto? = null,
)

data class MovementDto(
    val airport: AirportDto? = null,
    val scheduledTime: TimeDto? = null,
    val revisedTime: TimeDto? = null,
    val predictedTime: TimeDto? = null,
    val runwayTime: TimeDto? = null,
    val terminal: String? = null,
    val gate: String? = null,
    val checkInDesk: String? = null,
    val baggageBelt: String? = null,
    val runway: String? = null,
)

data class AirportDto(
    val iata: String? = null,
    val icao: String? = null,
    val name: String? = null,
    val shortName: String? = null,
    val municipalityName: String? = null,
    val countryCode: String? = null,
    val timeZone: String? = null,
    val location: GeoDto? = null,
)

data class GeoDto(
    val lat: Double? = null,
    val lon: Double? = null,
)

data class TimeDto(
    val utc: String? = null,
    val local: String? = null,
)

data class AirlineDto(
    val name: String? = null,
    val iata: String? = null,
    val icao: String? = null,
)

data class AircraftDto(
    val model: String? = null,
    val reg: String? = null,
    val image: ResourceDto? = null,
)

data class ResourceDto(
    val url: String? = null,
    val webUrl: String? = null,
    val author: String? = null,
    val title: String? = null,
    val license: String? = null,
    val htmlAttributions: List<String>? = null,
)

data class LocationDto(
    val lat: Double? = null,
    val lon: Double? = null,
    val altitude: DistanceDto? = null,
    val groundSpeed: SpeedDto? = null,
    val trueTrack: AzimuthDto? = null,
    val reportedAtUtc: String? = null,
)

data class DistanceDto(
    val km: Double? = null,
    val meter: Double? = null,
    val feet: Double? = null,
)

data class SpeedDto(
    val kmPerHour: Double? = null,
    val kt: Double? = null,
)

data class AzimuthDto(
    val deg: Double? = null,
)

data class ApiErrorDto(
    val message: String? = null,
    val title: String? = null,
    @Json(name = "status") val statusCode: Int? = null,
)
