package com.tuxy.airo.core.model

import java.time.LocalDate
import java.time.temporal.ChronoUnit

enum class CabinClass {
    Economy,
    PremiumEconomy,
    Business,
    First,
    Unknown;

    companion object {
        /** IATA BCBP cabin code. */
        fun fromCode(code: Char): CabinClass = when (code.uppercaseChar()) {
            'A', 'F', 'P' -> First
            'C', 'D', 'I', 'J', 'Z' -> Business
            'E', 'W' -> PremiumEconomy
            'B', 'H', 'K', 'L', 'M', 'N', 'Q', 'S', 'T', 'V', 'X', 'Y' -> Economy
            else -> Unknown
        }
    }
}

enum class BarcodeFormat {
    Aztec,
    Pdf417,
    QrCode,
    DataMatrix,
    Unknown;

    companion object {
        fun fromName(name: String?): BarcodeFormat = when (name?.uppercase()) {
            "AZTEC" -> Aztec
            "PDF_417", "PDF417" -> Pdf417
            "QR_CODE", "QRCODE", "QR" -> QrCode
            "DATA_MATRIX" -> DataMatrix
            else -> Unknown
        }
    }
}

/**
 * A parsed IATA Resolution 792 boarding pass barcode.
 *
 * [raw] is the only thing that must be persisted: every other field can be
 * re-derived, so future parser improvements do not need a database migration.
 */
data class BoardingPass(
    val raw: String,
    val format: BarcodeFormat = BarcodeFormat.Unknown,
    val passengerName: String = "",
    val electronicTicket: Boolean = false,
    val bookingReference: String = "",
    val from: String = "",
    val to: String = "",
    val carrier: String = "",
    val flightNumber: String = "",
    val travelDate: LocalDate? = null,
    val cabin: CabinClass = CabinClass.Unknown,
    val seat: String = "",
    val sequence: String = "",
) {
    val displayName: String
        get() {
            val parts = passengerName.split('/', limit = 2)
            fun title(value: String) = value.trim().lowercase()
                .replaceFirstChar { it.titlecase() }
            return if (parts.size == 2) {
                listOf(title(parts[1]), title(parts[0]))
                    .filter { it.isNotBlank() }
                    .joinToString(" ")
            } else {
                title(passengerName)
            }
        }

    val routeLabel: String
        get() = "${from.ifBlank { "???" }} → ${to.ifBlank { "???" }}"

    val isUsable: Boolean
        get() = raw.isNotBlank() && from.length == 3 && to.length == 3
}

/**
 * Tolerant BCBP parser. Airlines emit slightly different lengths and some
 * scanners prepend whitespace, so every slice is validated rather than assuming
 * a perfect fixed-width record.
 */
object BoardingPassParser {

    private const val MIN_LENGTH = 60

    fun parse(
        rawInput: String,
        format: BarcodeFormat = BarcodeFormat.Unknown,
        today: LocalDate = LocalDate.now(),
    ): BoardingPass? {
        val raw = rawInput.trim()
        if (raw.length < MIN_LENGTH) return null
        if (!raw.startsWith("M")) return null

        val legCount = raw.getOrNull(1)?.digitToIntOrNull() ?: return null
        if (legCount !in 1..9) return null

        return runCatching {
            val passenger = raw.substring(2, 22).trim()
            val eTicket = raw[22].uppercaseChar() == 'E'
            val pnr = raw.substring(23, 30).trim()
            val from = raw.substring(30, 33).trim().uppercase()
            val to = raw.substring(33, 36).trim().uppercase()
            val carrier = raw.substring(36, 38).trim().uppercase()
            val flightNumber = raw.substring(38, 43).trim().trimStart('0')
            val julian = raw.substring(43, 46).trim().toIntOrNull() ?: return null
            val cabin = CabinClass.fromCode(raw[46])
            val seat = raw.substring(47, 51).trim()
            val sequence = raw.substring(51, 56).trim()

            if (from.length != 3 || to.length != 3) return null
            if (carrier.length != 2 || flightNumber.isBlank()) return null
            if (julian !in 1..366) return null

            BoardingPass(
                raw = raw,
                format = format,
                passengerName = passenger,
                electronicTicket = eTicket,
                bookingReference = pnr,
                from = from,
                to = to,
                carrier = carrier,
                flightNumber = flightNumber,
                travelDate = julianToDate(julian, today),
                cabin = cabin,
                seat = seat,
                sequence = sequence,
            )
        }.getOrNull()
    }

    /**
     * BCBP carries a day-of-year without a year. Pick the year (previous,
     * current or next) whose date is closest to today; this handles New Year
     * travel and scans of recent boarding passes.
     */
    fun julianToDate(dayOfYear: Int, today: LocalDate = LocalDate.now()): LocalDate? {
        if (dayOfYear !in 1..366) return null
        val candidates = (-1..1).mapNotNull { yearOffset ->
            runCatching {
                LocalDate.ofYearDay(today.year + yearOffset, dayOfYear)
            }.getOrNull()
        }
        return candidates.minByOrNull { kotlin.math.abs(ChronoUnit.DAYS.between(today, it)) }
    }
}
