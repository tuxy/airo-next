package com.tuxy.airo.core.time

import android.content.Context
import android.content.Intent
import android.provider.CalendarContract
import com.tuxy.airo.core.model.Flight

/** Opens the system calendar's insert screen directly, without an .ics share. */
object CalendarSync {
    fun add(context: Context, flight: Flight) {
        val title = "${flight.callSign} · ${flight.origin.iata} → ${flight.destination.iata}"
        val description = buildString {
            append(flight.airline.name.ifBlank { flight.callSign })
            flight.aircraft?.model?.takeIf { it.isNotBlank() }?.let { append(" · ").append(it) }
        }
        val intent = Intent(Intent.ACTION_INSERT).apply {
            data = CalendarContract.Events.CONTENT_URI
            putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, flight.effectiveDeparture.toEpochMilli())
            putExtra(CalendarContract.EXTRA_EVENT_END_TIME, flight.effectiveArrival.toEpochMilli())
            putExtra(CalendarContract.Events.EVENT_TIMEZONE, flight.origin.timeZone.id)
            putExtra(CalendarContract.Events.TITLE, title)
            putExtra(
                CalendarContract.Events.EVENT_LOCATION,
                "${flight.origin.name} (${flight.origin.iata}) → ${flight.destination.name} (${flight.destination.iata})",
            )
            putExtra(CalendarContract.Events.DESCRIPTION, description)
            putExtra(CalendarContract.Events.ALL_DAY, false)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }
}
