package com.tuxy.airo.data.remote

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.time.Instant

data class LiveAircraft(
    val latitude: Double,
    val longitude: Double,
    val altitudeFeet: Int?,
    val groundSpeedKt: Int?,
    val heading: Float?,
    val observedAt: Instant = Instant.now(),
)

/** Public, keyless ADS-B positions from adsb.lol. */
class AdsbLolApi(private val client: OkHttpClient = OkHttpClient()) {
    suspend fun lookup(callsign: String): LiveAircraft? = withContext(Dispatchers.IO) {
        val normalized = callsign.replace(" ", "").uppercase()
        if (normalized.isBlank()) return@withContext null
        val request = Request.Builder()
            .url("https://api.adsb.lol/v2/callsign/$normalized")
            .header("User-Agent", com.tuxy.airo.BuildConfig.USER_AGENT)
            .build()
        runCatching {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@use null
                val root = JSONObject(response.body?.string().orEmpty())
                val aircraft = root.optJSONArray("ac")?.optJSONObject(0) ?: return@use null
                LiveAircraft(
                    latitude = aircraft.optDouble("lat", Double.NaN),
                    longitude = aircraft.optDouble("lon", Double.NaN),
                    altitudeFeet = aircraft.optInt("alt_baro", -1).takeIf { it >= 0 },
                    groundSpeedKt = aircraft.optInt("gs", -1).takeIf { it >= 0 },
                    heading = aircraft.optDouble("track", Double.NaN).takeIf { it.isFinite() }?.toFloat(),
                )
            }
        }.getOrNull()?.takeIf { it.latitude.isFinite() && it.longitude.isFinite() }
    }
}
