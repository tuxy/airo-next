package com.tuxy.airo.data.remote

import com.tuxy.airo.data.remote.FailureKind.Forbidden
import com.tuxy.airo.data.remote.FailureKind.InvalidUrl
import com.tuxy.airo.data.remote.FailureKind.Network
import com.tuxy.airo.data.remote.FailureKind.NotConfigured
import com.tuxy.airo.data.remote.FailureKind.NotFound
import com.tuxy.airo.data.remote.FailureKind.Parse
import com.tuxy.airo.data.remote.FailureKind.RateLimited
import com.tuxy.airo.data.remote.FailureKind.Server
import com.tuxy.airo.data.remote.FailureKind.Timeout
import com.tuxy.airo.data.remote.FailureKind.Unauthorized
import com.tuxy.airo.data.remote.FailureKind.Unknown
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.Cache
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.IOException
import java.net.SocketTimeoutException
import java.time.LocalDate
import java.util.concurrent.TimeUnit

enum class FailureKind {
    NotConfigured,
    InvalidUrl,
    Unauthorized,
    Forbidden,
    NotFound,
    RateLimited,
    Server,
    Network,
    Timeout,
    Parse,
    Unknown,
}

sealed interface ApiResult<out T> {
    data class Success<T>(val data: T) : ApiResult<T>

    data class Failure(
        val kind: FailureKind,
        val httpCode: Int? = null,
        val detail: String? = null,
        val cause: Throwable? = null,
    ) : ApiResult<Nothing>
}

/**
 * Small, dependency-light AeroDataBox client (OkHttp + Moshi).
 *
 * The client owns an HTTP cache so a repeated refresh can be answered with a
 * 304 and no billable API call. Requests are sequential by default because the
 * provider's entry plans allow roughly one request per second.
 */
class FlightApi(
    private val cacheDir: File,
    private val client: OkHttpClient = defaultClient(cacheDir),
    private val moshi: Moshi = defaultMoshi,
) {
    private val listType = Types.newParameterizedType(List::class.java, FlightDto::class.java)
    private val listAdapter = moshi.adapter<List<FlightDto>>(listType)
    private val boardAdapter = moshi.adapter(BoardResponseDto::class.java)
    private val errorAdapter = moshi.adapter(ApiErrorDto::class.java)

    suspend fun getFlight(
        flightNumber: String,
        date: LocalDate,
        config: ApiConfig,
    ): ApiResult<List<FlightDto>> = withContext(Dispatchers.IO) {
        if (!config.isConfigured) {
            return@withContext ApiResult.Failure(
                NotConfigured,
                detail = "No API endpoint is configured.",
            )
        }

        val normalized = normalizeFlightNumber(flightNumber)
        if (normalized.isBlank()) {
            return@withContext ApiResult.Failure(
                InvalidUrl,
                detail = "Enter a flight number.",
            )
        }

        val url = buildUrl(config, normalized, date)
            ?: return@withContext ApiResult.Failure(
                InvalidUrl,
                detail = "The configured endpoint is not a valid URL.",
            )

        val request = Request.Builder()
            .url(url)
            .header("Accept", "application/json")
            .header("User-Agent", com.tuxy.airo.BuildConfig.USER_AGENT)
            .apply {
                config.apiKey?.takeIf { it.isNotBlank() }?.let { key ->
                    if (config.isRapidApi) {
                        header("x-rapidapi-key", key)
                        header("x-rapidapi-host", url.host)
                    } else {
                        header("x-magicapi-key", key)
                        header("x-api-key", key)
                    }
                }
            }
            .build()

        var failure: ApiResult.Failure? = null
        repeat(MAX_ATTEMPTS) { attempt ->
            val outcome = execute(request)
            when (outcome) {
                is Outcome.Ok -> return@withContext parseFlights(outcome.body)
                is Outcome.Http -> {
                    failure = mapHttpError(outcome.code, outcome.body)
                    if (!outcome.code.isRetryable() || attempt == MAX_ATTEMPTS - 1) {
                        return@withContext failure
                    }
                }
                is Outcome.Network -> {
                    failure = if (outcome.error is SocketTimeoutException) {
                        ApiResult.Failure(Timeout, cause = outcome.error)
                    } else {
                        ApiResult.Failure(Network, cause = outcome.error)
                    }
                    if (attempt == MAX_ATTEMPTS - 1) return@withContext failure
                }
            }
            delay(RETRY_DELAYS_MS[attempt])
        }
        failure ?: ApiResult.Failure(Unknown)
    }


    /**
     * Airport departures/arrivals board (FIDS). AeroDataBox limits the query
     * window to 12 hours, so the caller supplies short local-time bounds.
     */
    suspend fun getBoard(
        airportIata: String,
        airportName: String,
        fromLocal: String,
        toLocal: String,
        direction: com.tuxy.airo.core.model.BoardDirection,
        from: java.time.Instant,
        to: java.time.Instant,
        config: ApiConfig,
    ): ApiResult<com.tuxy.airo.core.model.AirportBoard> = withContext(Dispatchers.IO) {
        if (!config.isConfigured) {
            return@withContext ApiResult.Failure(
                NotConfigured,
                detail = "No API endpoint is configured.",
            )
        }
        val code = airportIata.trim().uppercase()
        if (code.length != 3 || code.any { !it.isLetter() }) {
            return@withContext ApiResult.Failure(InvalidUrl, detail = "Enter a 3-letter airport code.")
        }
        val url = buildBoardUrl(config, code, fromLocal, toLocal, direction)
            ?: return@withContext ApiResult.Failure(
                InvalidUrl,
                detail = "The configured endpoint is not a valid URL.",
            )
        val request = Request.Builder()
            .url(url)
            .header("Accept", "application/json")
            .header("User-Agent", com.tuxy.airo.BuildConfig.USER_AGENT)
            .apply {
                config.apiKey?.takeIf { it.isNotBlank() }?.let { key ->
                    if (config.isRapidApi) {
                        header("x-rapidapi-key", key)
                        header("x-rapidapi-host", url.host)
                    } else {
                        header("x-magicapi-key", key)
                        header("x-api-key", key)
                    }
                }
            }
            .build()

        var failure: ApiResult.Failure? = null
        repeat(MAX_ATTEMPTS) { attempt ->
            when (val outcome = execute(request)) {
                is Outcome.Ok -> {
                    val parsed = runCatching {
                        boardAdapter.fromJson(outcome.body)
                            ?: BoardResponseDto()
                    }.fold(
                        onSuccess = { dto ->
                            ApiResult.Success(
                                BoardMapper.toDomain(
                                    dto = dto,
                                    airportIata = code,
                                    airportName = airportName,
                                    direction = direction,
                                    from = from,
                                    to = to,
                                ),
                            )
                        },
                        onFailure = {
                            ApiResult.Failure(Parse, detail = "Unexpected board response.", cause = it)
                        },
                    )
                    return@withContext parsed
                }
                is Outcome.Http -> {
                    failure = mapHttpError(outcome.code, outcome.body)
                    if (!outcome.code.isRetryable() || attempt == MAX_ATTEMPTS - 1) {
                        return@withContext failure
                    }
                }
                is Outcome.Network -> {
                    failure = if (outcome.error is SocketTimeoutException) {
                        ApiResult.Failure(Timeout, cause = outcome.error)
                    } else {
                        ApiResult.Failure(Network, cause = outcome.error)
                    }
                    if (attempt == MAX_ATTEMPTS - 1) return@withContext failure
                }
            }
            delay(RETRY_DELAYS_MS[attempt])
        }
        failure ?: ApiResult.Failure(Unknown)
    }

    /**
     * Lightweight reachability probe. Any HTTP answer other than auth failure
     * proves DNS/TLS/connectivity and a reachable service.
     */
    suspend fun testConnection(config: ApiConfig): ApiResult<Unit> = withContext(Dispatchers.IO) {
        if (!config.isConfigured) {
            return@withContext ApiResult.Failure(NotConfigured)
        }
        val url = config.baseUrl.toHttpUrlOrNull()
            ?: return@withContext ApiResult.Failure(InvalidUrl)
        val request = Request.Builder()
            .url(url)
            .header("Accept", "application/json")
            .header("User-Agent", com.tuxy.airo.BuildConfig.USER_AGENT)
            .apply {
                config.apiKey?.takeIf { it.isNotBlank() }?.let { key ->
                    if (config.isRapidApi) {
                        header("x-rapidapi-key", key)
                        header("x-rapidapi-host", url.host)
                    } else {
                        header("x-magicapi-key", key)
                    }
                }
            }
            .get()
            .build()
        when (val outcome = execute(request)) {
            is Outcome.Ok -> ApiResult.Success(Unit)
            is Outcome.Http -> when (outcome.code) {
                401 -> ApiResult.Failure(Unauthorized, 401)
                403 -> ApiResult.Failure(Forbidden, 403)
                else -> ApiResult.Success(Unit)
            }
            is Outcome.Network -> ApiResult.Failure(
                if (outcome.error is SocketTimeoutException) Timeout else Network,
                cause = outcome.error,
            )
        }
    }

    private fun buildBoardUrl(
        config: ApiConfig,
        airportIata: String,
        fromLocal: String,
        toLocal: String,
        direction: com.tuxy.airo.core.model.BoardDirection,
    ) = config.baseUrl.toHttpUrlOrNull()
        ?.newBuilder()
        ?.apply {
            if (build().pathSegments.lastOrNull() != "flights") {
                addPathSegment("flights")
            }
            addPathSegment("Airports")
            addPathSegment("iata")
            addPathSegment(airportIata)
            addPathSegment(fromLocal)
            addPathSegment(toLocal)
            addQueryParameter("direction", direction.apiValue)
            addQueryParameter("withCancelled", "true")
        }
        ?.build()

    private fun buildUrl(config: ApiConfig, flightNumber: String, date: LocalDate) =
        config.baseUrl.toHttpUrlOrNull()
            ?.newBuilder()
            ?.apply {
                // A user may paste either an origin or an origin that already
                // includes /flights. Normalise both to .../flights/Number/....
                if (build().pathSegments.lastOrNull() != "flights") {
                    addPathSegment("flights")
                }
                addPathSegment("Number")
                addPathSegment(flightNumber)
                addPathSegment(date.toString())
                addQueryParameter("dateLocalRole", "Departure")
                addQueryParameter("withAircraftImage", "true")
                addQueryParameter("withLocation", "true")
            }
            ?.build()

    private fun execute(request: Request): Outcome = try {
        client.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (response.isSuccessful || response.code == 204) {
                Outcome.Ok(body)
            } else {
                Outcome.Http(response.code, body)
            }
        }
    } catch (e: IOException) {
        Outcome.Network(e)
    }

    private fun parseFlights(body: String): ApiResult<List<FlightDto>> {
        if (body.isBlank()) return ApiResult.Success(emptyList())
        return runCatching {
            listAdapter.fromJson(body) ?: emptyList()
        }.fold(
            onSuccess = { ApiResult.Success(it) },
            onFailure = {
                ApiResult.Failure(
                    Parse,
                    detail = "Unexpected flight response.",
                    cause = it,
                )
            },
        )
    }

    private fun mapHttpError(code: Int, body: String): ApiResult.Failure {
        val message = runCatching { errorAdapter.fromJson(body)?.message }.getOrNull()
        val kind = when (code) {
            401 -> Unauthorized
            403 -> Forbidden
            404 -> NotFound
            429 -> RateLimited
            in 500..599 -> Server
            else -> Unknown
        }
        return ApiResult.Failure(kind, code, message)
    }

    private fun Int.isRetryable(): Boolean = this == 429 || this in 500..599

    private sealed interface Outcome {
        data class Ok(val body: String) : Outcome
        data class Http(val code: Int, val body: String) : Outcome
        data class Network(val error: IOException) : Outcome
    }

    companion object {
        private const val MAX_ATTEMPTS = 3
        private val RETRY_DELAYS_MS = longArrayOf(700L, 1_600L)

        val defaultMoshi: Moshi = Moshi.Builder()
            .add(KotlinJsonAdapterFactory())
            .build()

        fun defaultClient(cacheDir: File): OkHttpClient = OkHttpClient.Builder()
            .cache(Cache(File(cacheDir, "flight-http"), 8L * 1024 * 1024))
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .build()
    }
}

/** AeroDataBox accepts a compact flight number; "SQ 318" and "SQ-318" both work. */
fun normalizeFlightNumber(raw: String): String {
    val cleaned = raw.trim().uppercase().replace(" ", "").replace("-", "")
    return cleaned.filter { it.isLetterOrDigit() }
}

/** Picks the most complete entry when the API returns stubs for one number. */
fun List<FlightDto>.bestFlight(): FlightDto? =
    filter { it.departure?.airport != null && it.arrival?.airport != null }
        .maxByOrNull { it.completeness() }
        ?: maxByOrNull { it.completeness() }

private fun FlightDto.completeness(): Int {
    var score = 0
    if (number.isNotBlank()) score += 2
    if (departure?.airport?.iata != null) score += 4
    if (arrival?.airport?.iata != null) score += 4
    if (departure?.airport?.location != null) score += 3
    if (arrival?.airport?.location != null) score += 3
    if (departure?.scheduledTime?.utc != null || departure?.scheduledTime?.local != null) score += 3
    if (arrival?.scheduledTime?.utc != null || arrival?.scheduledTime?.local != null) score += 3
    if (airline?.name != null) score += 1
    return score
}
