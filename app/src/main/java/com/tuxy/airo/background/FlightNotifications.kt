package com.tuxy.airo.background

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.IconCompat
import com.tuxy.airo.MainActivity
import com.tuxy.airo.R
import com.tuxy.airo.core.model.Flight
import com.tuxy.airo.core.model.FlightPhase
import com.tuxy.airo.core.model.FlightStatus
import com.tuxy.airo.data.prefs.Settings
import com.tuxy.airo.domain.FlightChange
import com.tuxy.airo.ui.text.ChangeNarrator
import java.time.Duration
import java.time.Instant
import java.time.ZonedDateTime

object FlightNotifications {
    const val CHANNEL_ALERTS = "airo_flight_alerts"
    const val CHANNEL_CHANGES = "airo_flight_changes"
    const val CHANNEL_LIVE = "airo_live_flight_v2"
    private const val CHANNEL_LIVE_LEGACY = "airo_live_flight"

    private const val REMINDER_BASE = 10_000
    private const val CHANGE_BASE = 20_000
    private const val CHANGE_SUMMARY_ID = 1_000_000
    private const val LIVE_BASE = 30_000
    private const val GROUP_CHANGES = "airo_changes"

    fun ensureChannels(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ALERTS,
                context.getString(R.string.notification_channel_alerts),
                NotificationManager.IMPORTANCE_HIGH,
            ).apply {
                description = context.getString(R.string.notification_channel_alerts_desc)
                enableVibration(true)
            },
        )
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_CHANGES,
                context.getString(R.string.notification_channel_changes),
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                description = context.getString(R.string.notification_channel_changes_desc)
            },
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.BAKLAVA) {
            manager.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_LIVE,
                    context.getString(R.string.notification_channel_live),
                    NotificationManager.IMPORTANCE_DEFAULT,
                ).apply {
                    description = context.getString(R.string.notification_channel_live_desc)
                    setShowBadge(false)
                    setSound(null, null)
                    enableVibration(false)
                },
            )
        }
    }

    /**
     * Android 16 Live Update for in-flight flights. This is a promoted ongoing
     * progress notification; it is not posted at all below Android 16.
     */
    fun syncLiveFlights(context: Context, flights: List<Flight>, now: Instant = Instant.now()) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.BAKLAVA) return
        ensureChannels(context)
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.activeNotifications
            .filter {
                it.notification.channelId == CHANNEL_LIVE ||
                    it.notification.channelId == CHANNEL_LIVE_LEGACY
            }
            .forEach { manager.cancel(it.id) }
        if (!NotificationManagerCompat.from(context).canPostPromotedNotifications()) return
        flights.forEach { flight ->
            val phase = flight.phase(now)
            val explicitAirborne = flight.status == FlightStatus.Departed ||
                flight.status == FlightStatus.EnRoute ||
                flight.status == FlightStatus.Approaching ||
                flight.live != null
            if (explicitAirborne &&
                (phase == FlightPhase.EnRoute || phase == FlightPhase.Landing ||
                    phase == FlightPhase.Departed)
            ) {
                if (flight.effectiveArrival.isAfter(now) &&
                    !flight.effectiveDeparture.isAfter(now.plus(Duration.ofMinutes(15)))
                ) {
                    postLive(context, flight, now)
                }
            }
        }
    }

    private fun postLive(
        context: Context,
        flight: Flight,
        now: Instant,
    ) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.BAKLAVA) return
        val total = Duration.between(flight.effectiveDeparture, flight.effectiveArrival)
            .toMillis().coerceAtLeast(1)
        val elapsed = Duration.between(flight.effectiveDeparture, now).toMillis().coerceIn(0, total)
        val percent = ((elapsed * 100) / total).toInt()
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(MainActivity.EXTRA_FLIGHT_ID, flight.id)
        }
        val pending = PendingIntent.getActivity(
            context,
            LIVE_BASE + flight.id.toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val etaMinutes = Duration.between(now, flight.effectiveArrival).toMinutes()
            .coerceAtLeast(0)
        val chipText = LiveUpdateText.chipText(
            etaMinutes,
            context.getString(R.string.live_landing),
        )
        val style = NotificationCompat.ProgressStyle()
            .setProgress(percent)
            .setProgressIndeterminate(false)
            .setStyledByProgress(true)
            .setProgressStartIcon(IconCompat.createWithResource(context, R.drawable.ic_map_origin))
            .setProgressEndIcon(IconCompat.createWithResource(context, R.drawable.ic_map_destination))
        val landing = java.time.format.DateTimeFormatter
            .ofPattern("HH:mm", java.util.Locale.getDefault())
            .format(flight.effectiveArrival.atZone(flight.destination.timeZone))
        val notification = NotificationCompat.Builder(context, CHANNEL_LIVE)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(
                LiveUpdateText.title(flight.callSign, flight.origin.iata, flight.destination.iata),
            )
            .setContentText(LiveUpdateText.body(landing, chipText))
            .setWhen(flight.effectiveArrival.toEpochMilli())
            .setShowWhen(true)
            .setContentIntent(pending)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setShortCriticalText(chipText)
            .setRequestPromotedOngoing(true)
            .setStyle(style)
            .build()
        post(context, LIVE_BASE + flight.id.toInt(), notification)
    }

    fun notifyReminder(context: Context, flightId: Long, title: String, body: String) {
        ensureChannels(context)
        val notification = baseBuilder(context, CHANNEL_ALERTS, title, body, flightId)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setAutoCancel(true)
            .build()
        post(context, REMINDER_BASE + flightId.toInt(), notification)
    }

    fun notifyChanges(
        context: Context,
        changes: List<FlightChange>,
        settings: Settings,
        now: ZonedDateTime = ZonedDateTime.now(),
    ) {
        if (changes.isEmpty() || !settings.changeAlerts) return
        if (settings.quietHoursEnabled && inQuietHours(settings, now)) return
        ensureChannels(context)

        if (changes.size == 1) {
            NotificationManagerCompat.from(context).cancel(CHANGE_SUMMARY_ID)
        }

        changes.forEach { change ->
            val body = ChangeNarrator.narrate(context, change, settings.use24Hour)
            val notification = baseBuilder(
                context,
                CHANNEL_CHANGES,
                context.getString(
                    R.string.notification_updated_title,
                    change.callSign,
                    change.originIata,
                    change.destinationIata,
                ),
                body,
                change.flightId,
            )
                .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                .setGroup(GROUP_CHANGES)
                .setCategory(NotificationCompat.CATEGORY_STATUS)
                .setAutoCancel(true)
                .build()
            post(context, CHANGE_BASE + change.flightId.toInt(), notification)
        }

        if (changes.size > 1) {
            val style = NotificationCompat.InboxStyle()
                .setBigContentTitle(context.getString(R.string.notification_changes_summary_title))
            changes.forEach { change ->
                style.addLine(
                    ChangeNarrator.narrate(context, change, settings.use24Hour),
                )
            }
            val summary = baseBuilder(
                context,
                CHANNEL_CHANGES,
                context.getString(R.string.notification_changes_title),
                context.getString(R.string.notification_changes_summary, changes.size),
            )
                .setGroup(GROUP_CHANGES)
                .setGroupSummary(true)
                .setStyle(style)
                .setAutoCancel(true)
                .build()
            post(context, CHANGE_SUMMARY_ID, summary)
        }
    }

    fun cancelReminder(context: Context, flightId: Long) {
        NotificationManagerCompat.from(context).cancel(REMINDER_BASE + flightId.toInt())
    }

    fun cancelFlight(context: Context, flightId: Long) {
        val manager = NotificationManagerCompat.from(context)
        manager.cancel(LIVE_BASE + flightId.toInt())
        manager.cancel(REMINDER_BASE + flightId.toInt())
        manager.cancel(CHANGE_BASE + flightId.toInt())
    }

    fun cancelAll(context: Context) {
        NotificationManagerCompat.from(context).cancelAll()
    }

    private fun inQuietHours(settings: Settings, now: ZonedDateTime): Boolean {
        val hour = now.hour
        val start = settings.quietStartHour
        val end = settings.quietEndHour
        if (start == end) return false
        return if (start < end) hour in start until end
        else hour >= start || hour < end
    }

    private fun baseBuilder(
        context: Context,
        channel: String,
        title: String,
        content: String,
        flightId: Long? = null,
    ): NotificationCompat.Builder {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            if (flightId != null && flightId > 0) {
                putExtra(MainActivity.EXTRA_FLIGHT_ID, flightId)
            }
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            flightId?.toInt() ?: 0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Builder(context, channel)
            .setContentTitle(title)
            .setContentText(content)
            .setSmallIcon(R.drawable.ic_notification)
            .setColor(ContextCompat.getColor(context, R.color.splash_sun))
            .setContentIntent(pendingIntent)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setOnlyAlertOnce(true)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
    }

    private fun post(context: Context, id: Int, notification: Notification) {
        val granted = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
        if (!granted) return
        runCatching {
            NotificationManagerCompat.from(context).notify(id, notification)
        }
    }
}
