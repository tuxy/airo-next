package com.tuxy.airo.background

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.tuxy.airo.AiroApp
import com.tuxy.airo.core.model.FlightStatus
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import java.time.Duration
import java.time.Instant

/**
 * One link in the refresh chain. Failures are isolated per flight inside the
 * repository; this worker only retries when nothing at all could be updated.
 */
class FlightRefreshWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? AiroApp ?: return Result.failure()
        val container = app.container
        val force = inputData.getBoolean(KEY_FORCE, false)

        if (!force) {
            val last = container.settings.lastRefresh.first()
            if (last != null && Duration.between(last, Instant.now()) < MIN_REFRESH_AGE) {
                container.refreshScheduler.rescheduleFromWorker()
                return Result.success()
            }
        }

        var shouldRetry = false
        try {
            val summary = container.repository.refreshAll()
            val settings = container.settings.current()
            if (summary.changes.isNotEmpty()) {
                FlightNotifications.notifyChanges(applicationContext, summary.changes, settings)
            }
            runCatching {
                FlightNotifications.syncLiveFlights(
                    applicationContext,
                    container.repository.observeFlights().first(),
                )
            }
            runCatching { com.tuxy.airo.widget.AiroWidgets.updateAll(applicationContext) }
            shouldRetry = summary.failed > 0 && summary.updated == 0 && summary.total > 0
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            shouldRetry = true
        } finally {
            if (!shouldRetry) {
                runCatching { container.refreshScheduler.rescheduleFromWorker() }
            }
        }

        return if (shouldRetry) Result.retry() else Result.success()
    }

    companion object {
        const val KEY_FORCE = "force"
        private val MIN_REFRESH_AGE: Duration = Duration.ofMinutes(5)
    }
}

/** Deletes friend/family flights two hours after their arrival. */
class FriendFlightCleanupWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val app = applicationContext as? AiroApp ?: return Result.failure()
        return try {
            app.container.repository.cleanupExpiredFriendFlights()
            com.tuxy.airo.widget.AiroWidgets.updateAll(applicationContext)
            Result.success()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            Result.retry()
        }
    }
}

/** Posts a reminder when no alarm service was usable (rare fallback). */
class ReminderNotificationWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val title = inputData.getString(KEY_TITLE) ?: return Result.failure()
        val body = inputData.getString(KEY_BODY) ?: return Result.failure()
        val flightId = inputData.getLong(KEY_FLIGHT_ID, 0L)
        FlightNotifications.notifyReminder(applicationContext, flightId, title, body)
        return Result.success()
    }

    companion object {
        const val KEY_FLIGHT_ID = "flight_id"
        const val KEY_TITLE = "title"
        const val KEY_BODY = "body"
    }
}

/**
 * Rebuilds every exact alarm after a reboot, app update or time-zone change,
 * then re-arms the refresh chain only if it is missing.
 */
class MaintenanceWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val app = applicationContext as? AiroApp ?: return Result.failure()
        val container = app.container
        val settings = container.settings.current()
        val now = Instant.now()
        val allFlights = container.repository.getAllFlights()
        val upcoming = allFlights
            .filter { it.isUpcoming(now) && it.status != FlightStatus.Cancelled }
        val friends = allFlights.filter { it.isFriendOrFamily }

        if (settings.alertsEnabled) {
            upcoming.forEach { container.reminders.schedule(it) }
        } else {
            upcoming.forEach { container.reminders.cancelReminder(it) }
        }
        friends.forEach { container.reminders.schedule(it) }

        runCatching { container.refreshScheduler.reschedule() }

        val last = container.settings.lastRefresh.first()
        if (last == null || Duration.between(last, now) > STALE_AFTER) {
            container.refreshScheduler.refreshNow(delaySeconds = 45)
        }
        return Result.success()
    }

    companion object {
        private val STALE_AFTER: Duration = Duration.ofHours(6)
    }
}
