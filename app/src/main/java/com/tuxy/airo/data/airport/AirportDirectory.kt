package com.tuxy.airo.data.airport

import com.tuxy.airo.core.model.Airport
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.time.ZoneId

/**
 * Offline airport metadata from OurAirports / mwgg's public dataset.
 *
 * The JSON asset is compact (IATA airports only) and parsed once on a
 * background thread. It fills in coordinates, city and time zone when the
 * flight API omits them, and powers local search without a network call.
 */
class AirportDirectory(private val assets: android.content.res.AssetManager) {

    @Volatile
    private var byIata: Map<String, Airport> = emptyMap()

    @Volatile
    private var byIcao: Map<String, Airport> = emptyMap()

    private val loadLock = Mutex()

    suspend fun ensureLoaded() {
        if (byIata.isNotEmpty()) return
        loadLock.withLock {
            if (byIata.isNotEmpty()) return
            val parsed = withContext(Dispatchers.IO) { parse() }
            byIata = parsed.associateBy { it.iata }
            byIcao = parsed.filter { it.icao.isNotBlank() }.associateBy { it.icao }
        }
    }

    fun find(iata: String?): Airport? =
        iata?.trim()?.uppercase()?.takeIf { it.isNotBlank() }?.let { byIata[it] }

    fun findByIcao(icao: String?): Airport? =
        icao?.trim()?.uppercase()?.takeIf { it.isNotBlank() }?.let { byIcao[it] }

    fun findAny(code: String?): Airport? = find(code) ?: findByIcao(code)

    /** Fill only absent fields; never overwrite authoritative API values. */
    fun enrich(input: Airport): Airport {
        val known = find(input.iata) ?: findByIcao(input.icao) ?: return input
        return input.copy(
            icao = input.icao.ifBlank { known.icao },
            name = input.name.ifBlank { known.name },
            city = input.city.ifBlank { known.city },
            countryCode = input.countryCode.ifBlank { known.countryCode },
            latitude = input.latitude ?: known.latitude,
            longitude = input.longitude ?: known.longitude,
            timeZoneId = input.timeZoneId
                .takeIf { it.isNotBlank() && it != "UTC" }
                ?: known.timeZoneId,
        )
    }

    fun search(query: String, limit: Int = 8): List<Airport> {
        val q = query.trim()
        if (q.length < 2) return emptyList()
        val upper = q.uppercase()
        return byIata.values
            .asSequence()
            .mapNotNull { airport ->
                val code = airport.iata
                val name = airport.name
                val city = airport.city
                val score = when {
                    code == upper -> 0
                    name.startsWith(q, ignoreCase = true) -> 1
                    city.startsWith(q, ignoreCase = true) -> 2
                    code.startsWith(upper) -> 3
                    name.contains(q, ignoreCase = true) -> 4
                    city.contains(q, ignoreCase = true) -> 5
                    else -> null
                }
                score?.let { it to airport }
            }
            .sortedWith(compareBy({ it.first }, { it.second.iata }))
            .take(limit)
            .map { it.second }
            .toList()
    }

    private fun parse(): List<Airport> {
        val text = assets.open("airports.json").bufferedReader().use { it.readText() }
        val array = JSONArray(text)
        val airports = ArrayList<Airport>(array.length())
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            val iata = obj.optString("iata").uppercase()
            if (iata.length != 3) continue
            val timezone = obj.optString("tz").takeIf { it.isNotBlank() } ?: "UTC"
            val safeTimezone = runCatching { ZoneId.of(timezone) }.getOrNull()?.id ?: "UTC"
            airports += Airport(
                iata = iata,
                icao = obj.optString("icao").uppercase(),
                name = obj.optString("name"),
                city = obj.optString("city"),
                countryCode = obj.optString("country").uppercase(),
                latitude = obj.optDouble("lat").takeUnless { it.isNaN() },
                longitude = obj.optDouble("lon").takeUnless { it.isNaN() },
                timeZoneId = safeTimezone,
            )
        }
        return airports
    }
}
