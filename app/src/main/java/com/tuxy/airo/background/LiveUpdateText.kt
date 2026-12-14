package com.tuxy.airo.background

/** Pure formatting used by the Android 16+ live update notification. */
object LiveUpdateText {
    fun title(callSign: String, originIata: String, destinationIata: String): String =
        "$callSign: $originIata to $destinationIata"

    fun body(landingTime: String, remaining: String): String =
        "Lands $landingTime: $remaining remaining"

    fun chipText(remainingMinutes: Long, landingLabel: String): String = when {
        remainingMinutes <= 0 -> landingLabel
        remainingMinutes < 60 -> "${remainingMinutes}m"
        else -> "${remainingMinutes / 60}h ${remainingMinutes % 60}m"
    }
}
