package com.tuxy.airo.data.ics

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import com.tuxy.airo.BuildConfig
import com.tuxy.airo.core.model.Flight
import com.tuxy.airo.core.time.AiroTime
import com.tuxy.airo.data.prefs.Settings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

/**
 * Standards-compliant iCalendar export. Any FOSS calendar app can subscribe to
 * or import the result; no Google/Apple integration is required.
 */
class IcsExporter(private val context: Context) {

    suspend fun export(uri: Uri, flights: List<Flight>): Result<Int> =
        withContext(Dispatchers.IO) {
            runCatching {
                if (flights.isEmpty()) return@runCatching 0
                context.contentResolver.openOutputStream(uri, "wt")?.use {
                    it.write(build(flights).toByteArray(Charsets.UTF_8))
                } ?: error("Could not open the selected file")
                flights.size
            }
        }

    fun build(flights: List<Flight>, now: Instant = Instant.now()): String {
        val stamp = UTC.format(now.atOffset(ZoneOffset.UTC))
        val lines = mutableListOf(
            "BEGIN:VCALENDAR",
            "VERSION:2.0",
            "PRODID:-//Airo//Airo Flight Manager//EN",
            "CALSCALE:GREGORIAN",
            "METHOD:PUBLISH",
            "X-WR-CALNAME:Airo flights",
        )
        flights.forEach { flight ->
            lines += "BEGIN:VEVENT"
            lines += "UID:airo-${flight.id}-${flight.scheduledDeparture.epochSecond}@tuxy.stream"
            lines += "DTSTAMP:$stamp"
            lines += "DTSTART:${UTC.format(flight.effectiveDeparture.atOffset(ZoneOffset.UTC))}"
            lines += "DTEND:${UTC.format(flight.effectiveArrival.atOffset(ZoneOffset.UTC))}"
            lines += "SUMMARY:${escape("${flight.callSign} ${flight.origin.iata} → ${flight.destination.iata}")}"
            lines += "LOCATION:${escape("${flight.origin.iata} ${flight.origin.displayName}")}"
            val description = buildString {
                append("${flight.origin.displayName} to ${flight.destination.displayName}")
                if (flight.departureTerminal.isNotBlank()) append("\nTerminal ${flight.departureTerminal}")
                if (flight.departureGate.isNotBlank()) append("\nGate ${flight.departureGate}")
                append("\nStatus: ${flight.status.name}")
            }
            lines += "DESCRIPTION:${escape(description)}"
            lines += "STATUS:CONFIRMED"
            lines += "TRANSP:OPAQUE"
            lines += "END:VEVENT"
        }
        lines += "END:VCALENDAR"
        return lines.joinToString("\r\n", postfix = "\r\n")
    }

    fun share(flights: List<Flight>, title: String): Result<Unit> = runCatching {
        require(flights.isNotEmpty())
        val dir = File(context.cacheDir, "shared").apply { mkdirs() }
        val file = File(dir, "airo-${flights.first().callSign}-${Instant.now().epochSecond}.ics")
        file.writeText(build(flights), Charsets.UTF_8)
        val uri = FileProvider.getUriForFile(
            context,
            "${BuildConfig.APPLICATION_ID}.fileprovider",
            file,
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/calendar"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, title)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(intent, title).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    fun shareText(text: String, title: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
            putExtra(Intent.EXTRA_SUBJECT, title)
        }
        context.startActivity(
            Intent.createChooser(intent, title).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }

    fun itineraryText(flight: Flight, settings: Settings): String {
        val depTime = AiroTime.formatTime(
            flight.effectiveDeparture,
            flight.origin.timeZone,
            settings.use24Hour,
        )
        val arrTime = AiroTime.formatTime(
            flight.effectiveArrival,
            flight.destination.timeZone,
            settings.use24Hour,
        )
        return buildString {
            appendLine("${flight.callSign} · ${flight.airline.displayName}")
            appendLine(
                "${flight.origin.iata} ($depTime) → ${flight.destination.iata} ($arrTime)",
            )
            appendLine(AiroTime.formatDateLong(flight.localDeparture.toLocalDate()))
            if (flight.departureTerminal.isNotBlank() || flight.departureGate.isNotBlank()) {
                appendLine(
                    listOfNotNull(
                        flight.departureTerminal.takeIf { it.isNotBlank() }
                            ?.let { "Terminal $it" },
                        flight.departureGate.takeIf { it.isNotBlank() }?.let { "Gate $it" },
                    ).joinToString(" · "),
                )
            }
            append("Status: ${flight.status.name}")
        }
    }

    private fun escape(value: String): String = value
        .replace("\\", "\\\\")
        .replace("\n", "\\n")
        .replace(",", "\\,")
        .replace(";", "\\;")

    private companion object {
        val UTC: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'")
    }
}
