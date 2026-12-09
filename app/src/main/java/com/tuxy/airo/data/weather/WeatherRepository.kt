package com.tuxy.airo.data.weather

import android.content.Context
import com.tuxy.airo.data.local.WeatherDao
import com.tuxy.airo.data.local.WeatherSnapshot
import com.tuxy.airo.data.local.toSnapshot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.time.Duration
import java.time.Instant
import java.util.concurrent.TimeUnit

/**
 * Current airport conditions from aviationweather.gov (US public domain).
 *
 * METAR is a snapshot, not a forecast, so the UI only presents it as useful
 * context when a flight is near. Responses are cached in Room and a stale cache
 * is preferred to an empty card when the network is unavailable.
 */
class WeatherRepository(
    private val context: Context,
    private val dao: WeatherDao,
    private val client: OkHttpClient = defaultClient(),
) {
    suspend fun get(icao: String): WeatherSnapshot? = withContext(Dispatchers.IO) {
        val code = icao.trim().uppercase()
        if (code.length < 3) return@withContext null
        val cached = dao.get(code)?.toSnapshot()
        if (cached != null && Duration.between(cached.fetchedAt, Instant.now()) < TTL) {
            return@withContext cached
        }

        val fetched = runCatching { fetch(code) }.getOrNull()
        if (fetched != null) {
            dao.put(fetched.toEntity())
            dao.deleteOlderThan(Instant.now().minus(Duration.ofDays(2)).toEpochMilli())
            fetched
        } else {
            cached
        }
    }

    suspend fun clearCache() = withContext(Dispatchers.IO) { dao.clear() }

    suspend fun cacheCount(): Int = withContext(Dispatchers.IO) { dao.count() }

    private fun fetch(icao: String): WeatherSnapshot? {
        val url = "https://aviationweather.gov/api/data/metar?ids=$icao&format=json&hours=2"
        val request = Request.Builder()
            .url(url)
            .header("Accept", "application/json")
            .header("User-Agent", com.tuxy.airo.BuildConfig.USER_AGENT)
            .build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return null
            val body = response.body?.string().orEmpty()
            if (body.isBlank()) return null
            val array = JSONArray(body)
            val obj = array.optJSONObject(0) ?: return null
            return parse(icao, obj)
        }
    }

    private fun parse(icao: String, obj: JSONObject): WeatherSnapshot {
        val cloudsArray = obj.optJSONArray("clouds")
        val clouds = buildString {
            if (cloudsArray != null) {
                for (i in 0 until cloudsArray.length()) {
                    val cloud = cloudsArray.optJSONObject(i) ?: continue
                    if (isNotEmpty()) append(' ')
                    append(cloud.optString("cover"))
                    val base = cloud.optInt("base", -1)
                    if (base > 0) append(base.toString().padStart(3, '0'))
                }
            }
        }
        val obsTime = obj.optLong("obsTime", 0L)
            .takeIf { it > 0 }
            ?.let(Instant::ofEpochSecond)
            ?: parseIso(obj.optString("reportTime"))

        return WeatherSnapshot(
            icao = obj.optString("icaoId").ifBlank { icao },
            stationName = obj.optString("name"),
            raw = obj.optString("rawOb"),
            temperatureC = obj.optDouble("temp").takeUnless { it.isNaN() },
            dewpointC = obj.optDouble("dewp").takeUnless { it.isNaN() },
            windDirectionDeg = obj.optString("wdir").toIntOrNull(),
            windSpeedKt = obj.optInt("wspd", 0).takeIf { it > 0 || obj.has("wspd") },
            visibility = obj.optString("visib"),
            pressureHpa = obj.optDouble("altim").takeUnless { it.isNaN() },
            flightCategory = obj.optString("fltCat"),
            clouds = clouds,
            observedAt = obsTime,
            fetchedAt = Instant.now(),
        )
    }

    private fun parseIso(value: String?): Instant? =
        value?.takeIf { it.isNotBlank() }?.let {
            runCatching { Instant.parse(it) }.getOrNull()
        }

    companion object {
        private val TTL: Duration = Duration.ofMinutes(25)

        fun defaultClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .build()
    }
}
