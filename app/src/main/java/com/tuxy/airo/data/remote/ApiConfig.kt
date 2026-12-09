package com.tuxy.airo.data.remote

enum class ApiProvider {
    Public,
    SelfHosted,
    Direct;

    companion object {
        fun fromRaw(raw: String?): ApiProvider = when (raw) {
            "1" -> SelfHosted
            "2" -> Direct
            else -> Public
        }

        fun toRaw(provider: ApiProvider): String = when (provider) {
            Public -> "0"
            SelfHosted -> "1"
            Direct -> "2"
        }
    }
}

/**
 * Resolved network configuration. [baseUrl] always ends in `/`. It can be
 * blank when a provider needs a URL the user has not entered; callers treat
 * that as a configuration error rather than silently falling back.
 */
data class ApiConfig(
    val provider: ApiProvider = ApiProvider.Public,
    val baseUrl: String = "",
    val apiKey: String? = null,
) {
    val isConfigured: Boolean
        get() = baseUrl.startsWith("https://") || baseUrl.startsWith("http://")

    val isRapidApi: Boolean
        get() = baseUrl.contains("rapidapi.com", ignoreCase = true)

    fun withTrailingSlash(): ApiConfig = copy(
        baseUrl = when {
            baseUrl.isBlank() -> ""
            baseUrl.endsWith("/") -> baseUrl
            else -> "$baseUrl/"
        },
    )
}
