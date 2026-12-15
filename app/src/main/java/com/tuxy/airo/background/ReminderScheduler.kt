package com.tuxy.airo.background

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.tuxy.airo.R
import com.tuxy.airo.core.model.Flight
import com.tuxy.airo.core.time.AiroTime
import com.tuxy.airo.data.prefs.SettingsRepository
import java.time.Duration
import java.time.Instant
import java.time.ZonedDateTime
import java.util.Locale
import java.util.concurrent.TimeUnit

/**
 * Schedules the user-facing departure reminder.
 *
 * One exact alarm per flight is the only place Airo asks the OS for a wake-up.
 * The background refresh itself never uses exact alarms. If exact scheduling is
 * unavailable, an inexact idle-safe alarm (or, on unusual devices, WorkManager)
 * is used rather than silently dropping the reminder.
 */
class ReminderScheduler(
    private val context: Context,
    private val settings: SettingsRepository,
) {
    private val alarmManager: AlarmManager? =
        context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager

    suspend fun schedule(flight: Flight) {
        if (flight.isFriendOrFamily) scheduleFriendCleanup(flight)
        val prefs = settings.current()
        if (!prefs.alertsEnabled || flight.id == 0L) {
            cancelReminder(flight)
            return
        }

        val departure = flight.effectiveDeparture
        val now = Instant.now()
        if (!departure.isAfter(now)) {
            cancelReminder(flight)
            return
        }

        val trigger = departure.minus(Duration.ofHours(prefs.leadHours.toLong()))
        // If the flight is already inside the lead window, an immediate
        // reminder would repeat after every refresh. The in-app "Next up" card
        // covers that case; only schedule future reminders.
        if (!trigger.isAfter(now)) {
            cancelReminder(flight)
            return
        }

        val title = flight.callSign
        val body = context.getString(
            R.string.notification_reminder_simple,
            prefs.leadHours,
            flight.origin.iata.ifBlank { "???" },
            flight.destination.iata.ifBlank { "???" },
        )

        val pendingIntent = reminderIntent(flight, title, body)
        val manager = alarmManager
        val exact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
            manager?.canScheduleExactAlarms() == true
        val scheduled = if (manager != null) {
            runCatching {
                if (exact) {
                    manager.setExactAndAllowWhileIdle(
                        AlarmManager.RTC_WAKEUP,
                        trigger.toEpochMilli(),
                        pendingIntent,
                    )
                } else {
                    manager.setAndAllowWhileIdle(
                        AlarmManager.RTC_WAKEUP,
                        trigger.toEpochMilli(),
                        pendingIntent,
                    )
                }
                true
            }.getOrDefault(false)
        } else {
            false
        }

        if (!scheduled) {
            scheduleFallbackWorker(flight, trigger, title, body)
        }
    }

    private fun scheduleFriendCleanup(flight: Flight) {
        if (flight.id == 0L) return
        val trigger = flight.effectiveArrival.plus(Duration.ofHours(2))
        val delay = Duration.between(Instant.now(), trigger).toMillis().coerceAtLeast(0L)
        val request = OneTimeWorkRequestBuilder<FriendFlightCleanupWorker>()
            .setInitialDelay(delay, TimeUnit.MILLISECONDS)
            .addTag(TAG)
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            friendCleanupName(flight.id),
            ExistingWorkPolicy.REPLACE,
            request,
        )
    }

    private fun friendCleanupName(id: Long) = "airo-friend-cleanup-$id"

    fun cancelReminder(flight: Flight) {
        if (flight.id == 0L) return
        alarmManager?.cancel(reminderIntent(flight))
        WorkManager.getInstance(context).cancelUniqueWork(workName(flight.id))
        FlightNotifications.cancelReminder(context, flight.id)
    }

    /** Used while a friend-cleanup worker deletes the flight that triggered it. */
    fun cancelFlightFromCleanup(flight: Flight) {
        if (flight.id == 0L) return
        alarmManager?.cancel(reminderIntent(flight))
        WorkManager.getInstance(context).cancelUniqueWork(workName(flight.id))
        FlightNotifications.cancelFlight(context, flight.id)
    }

    fun cancel(flight: Flight) {
        if (flight.id == 0L) return
        alarmManager?.cancel(reminderIntent(flight))
        WorkManager.getInstance(context).cancelUniqueWork(workName(flight.id))
        WorkManager.getInstance(context).cancelUniqueWork(friendCleanupName(flight.id))
        FlightNotifications.cancelFlight(context, flight.id)
    }

    fun cancelAll(flights: List<Flight>) {
        flights.forEach(::cancel)
        WorkManager.getInstance(context).cancelUniqueWork(MAINTENANCE_WORK)
    }

    private fun scheduleFallbackWorker(
        flight: Flight,
        trigger: Instant,
        title: String,
        body: String,
    ) {
        val delay = Duration.between(Instant.now(), trigger).toMillis().coerceAtLeast(0L)
        val data = Data.Builder()
            .putLong(ReminderNotificationWorker.KEY_FLIGHT_ID, flight.id)
            .putString(ReminderNotificationWorker.KEY_TITLE, title)
            .putString(ReminderNotificationWorker.KEY_BODY, body)
            .build()
        val request = OneTimeWorkRequestBuilder<ReminderNotificationWorker>()
            .setInitialDelay(delay, TimeUnit.MILLISECONDS)
            .setInputData(data)
            .addTag(TAG)
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            workName(flight.id),
            ExistingWorkPolicy.REPLACE,
            request,
        )
    }

    private fun reminderIntent(
        flight: Flight,
        title: String? = null,
        body: String? = null,
    ): PendingIntent {
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            action = ReminderReceiver.ACTION_REMINDER
            putExtra(ReminderReceiver.EXTRA_FLIGHT_ID, flight.id)
            if (title != null) putExtra(ReminderReceiver.EXTRA_TITLE, title)
            if (body != null) putExtra(ReminderReceiver.EXTRA_BODY, body)
        }
        return PendingIntent.getBroadcast(
            context,
            flight.id.toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun workName(id: Long) = "airo-reminder-$id"

    private companion object {
        const val TAG = "airo-reminders"
        const val MAINTENANCE_WORK = "airo-maintenance"
    }
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_REMINDER) return
        val flightId = intent.getLongExtra(EXTRA_FLIGHT_ID, 0L).coerceAtLeast(0L)
        val title = intent.getStringExtra(EXTRA_TITLE) ?: return
        val body = intent.getStringExtra(EXTRA_BODY) ?: return
        FlightNotifications.notifyReminder(context, flightId, title, body)
    }

    companion object {
        const val ACTION_REMINDER = "com.tuxy.airo.action.FLIGHT_REMINDER"
        const val EXTRA_FLIGHT_ID = "flight_id"
        const val EXTRA_TITLE = "title"
        const val EXTRA_BODY = "body"
    }
}
