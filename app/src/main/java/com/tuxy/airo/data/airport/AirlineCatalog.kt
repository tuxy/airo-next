package com.tuxy.airo.data.airport

import com.tuxy.airo.core.model.Airline

/** Search helpers over the bundled IATA airline directory. */
object AirlineCatalog {
    val byIata: Map<String, String> = AirlinesData.airlines

    fun find(code: String?): Airline? {
        val key = code?.trim()?.uppercase() ?: return null
        val name = byIata[key] ?: return null
        return Airline(iata = key, name = name)
    }

    fun nameFor(code: String?): String = find(code)?.name.orEmpty()

    /**
     * Suggestions for the add-flight search. A two-letter code is an exact
     * airline prefix; a longer query matches names as well.
     */
    fun search(query: String, limit: Int = 6): List<Airline> {
        val q = query.trim()
        if (q.length < 2) return emptyList()
        val upper = q.uppercase()
        return byIata.entries
            .asSequence()
            .mapNotNull { (code, name) ->
                val score = when {
                    code == upper -> 0
                    name.startsWith(q, ignoreCase = true) -> 1
                    code.startsWith(upper) -> 2
                    name.contains(q, ignoreCase = true) -> 3
                    else -> null
                }
                score?.let { it to Airline(iata = code, name = name) }
            }
            .sortedWith(compareBy({ it.first }, { it.second.iata }))
            .take(limit)
            .map { it.second }
            .toList()
    }
}
