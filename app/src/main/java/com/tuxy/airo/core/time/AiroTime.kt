package com.tuxy.airo.core.time

import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

/**
 * Locale-aware formatting helpers. Patterns are resolved lazily because the
 * user's 12/24-hour and date-order preferences can change at runtime.
 */
object AiroTime {

    fun formatTime(
        instant: Instant,
        zone: ZoneId,
        use24Hour: Boolean,
        locale: Locale = Locale.getDefault(),
    ): String = formatTime(instant.atZone(zone), use24Hour, locale)

    fun formatTime(
        dateTime: ZonedDateTime,
        use24Hour: Boolean,
        locale: Locale = Locale.getDefault(),
    ): String {
        val pattern = if (use24Hour) "HH:mm" else "h:mm a"
        return DateTimeFormatter.ofPattern(pattern, locale).format(dateTime)
    }

    fun formatDateShort(
        date: LocalDate,
        locale: Locale = Locale.getDefault(),
    ): String = DateTimeFormatter.ofPattern("EEE d MMM", locale).format(date)

    fun formatDateShort(
        dateTime: ZonedDateTime,
        locale: Locale = Locale.getDefault(),
    ): String = formatDateShort(dateTime.toLocalDate(), locale)

    fun formatDateLong(
        date: LocalDate,
        locale: Locale = Locale.getDefault(),
    ): String = DateTimeFormatter.ofPattern("EEEE d MMMM", locale).format(date)

    fun formatDateWithYear(
        date: LocalDate,
        locale: Locale = Locale.getDefault(),
    ): String = DateTimeFormatter.ofPattern("d MMM yyyy", locale).format(date)

    fun formatMonthYear(
        date: LocalDate,
        locale: Locale = Locale.getDefault(),
    ): String = DateTimeFormatter.ofPattern("MMMM yyyy", locale).format(date)

    fun formatDateTime(
        instant: Instant,
        zone: ZoneId,
        use24Hour: Boolean,
        locale: Locale = Locale.getDefault(),
    ): String = "${formatDateShort(instant.atZone(zone), locale)}, " +
        formatTime(instant, zone, use24Hour, locale)

    fun formatSystemMedium(date: LocalDate, locale: Locale = Locale.getDefault()): String =
        date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale))

    /** "7h 35m", "3d 4h", "45m". */
    fun formatDuration(duration: Duration): String {
        val safe = if (duration.isNegative) Duration.ZERO else duration
        val days = safe.toDays()
        val hours = safe.toHours() % 24
        val minutes = safe.toMinutes() % 60
        return when {
            days > 0 -> "${days}d ${hours}h"
            hours > 0 -> "${hours}h ${minutes}m"
            else -> "${minutes}m"
        }
    }

    fun formatDurationClock(duration: Duration): String {
        val safe = if (duration.isNegative) Duration.ZERO else duration
        val hours = safe.toHours()
        val minutes = safe.toMinutes() % 60
        return if (hours > 0) "$hours:${minutes.toString().padStart(2, '0')}" else "$minutes min"
    }

    fun formatCountdown(target: Instant, now: Instant = Instant.now()): String {
        val duration = Duration.between(now, target)
        if (duration.isNegative) return formatAgo(duration.negated())
        val days = duration.toDays()
        val hours = duration.toHours() % 24
        val minutes = duration.toMinutes() % 60
        return when {
            days > 0 -> "${days}d ${hours}h"
            hours > 0 -> "${hours}h ${minutes}m"
            else -> "${minutes}m"
        }
    }

    fun formatAgo(duration: Duration): String {
        val minutes = duration.toMinutes()
        return when {
            minutes < 1 -> "now"
            minutes < 60 -> "${minutes}m ago"
            minutes < 1_440 -> "${minutes / 60}h ago"
            else -> "${minutes / 1_440}d ago"
        }
    }

    fun formatRelative(target: Instant, now: Instant = Instant.now()): String {
        val duration = Duration.between(now, target)
        return if (duration.isNegative) formatAgo(duration.negated())
        else "in ${formatCountdown(target, now)}"
    }

    /** "+08:00", "−03:30", or "" when there is no difference. */
    fun formatOffsetDifference(originOffsetSeconds: Int, destinationOffsetSeconds: Int): String {
        val diff = destinationOffsetSeconds - originOffsetSeconds
        if (diff == 0) return ""
        val sign = if (diff > 0) "+" else "−"
        val totalMinutes = kotlin.math.abs(diff) / 60
        val hours = totalMinutes / 60
        val minutes = totalMinutes % 60
        return if (minutes == 0) "$sign$hours:00"
        else "$sign$hours:${minutes.toString().padStart(2, '0')}"
    }

    fun startOfDay(date: LocalDate, zone: ZoneId): Instant =
        date.atStartOfDay(zone).toInstant()
}
