package com.tuxy.airo.background

import android.content.Context
import android.util.Log
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.tuxy.airo.data.prefs.SettingsRepository
import com.tuxy.airo.domain.FlightRepository
import java.time.Instant
import java.util.concurrent.TimeUnit

/**
 * Owns the single background refresh chain.
 *
 * One unique, self-rescheduling one-time request is used instead of a periodic
 * request. WorkManager persists it across reboots and process death, the
 * network/battery constraints handle Doze, and the delay is recalculated after
 * every data change. When no flight is upcoming the chain is cancelled, so an
 * idle Airo performs zero background network work.
 */
class RefreshScheduler(
    private val context: Context,
    private val repository: FlightRepository,
    private val settings: SettingsRepository,
) {
    private val workManager: WorkManager get() = WorkManager.getInstance(context)

    suspend fun reschedule() {
        val currentSettings = settings.current()
        val flights = repository.getAllFlights()
        val plan = RefreshPolicy.plan(
            flights = flights,
            mode = currentSettings.refreshMode,
            fixedIntervalHours = currentSettings.fixedIntervalHours,
        )
        val delay = plan.delay
        if (delay == null) {
            workManager.cancelUniqueWork(WORK_NAME)
            settings.markScheduled(null)
            settings.setWorkerStatus("paused")
            return
        }

        val request = buildRequest(delay.toMillis())

        workManager.enqueueUniqueWork(WORK_NAME, ExistingWorkPolicy.REPLACE, request)
        settings.markScheduled(Instant.now().plus(delay))
        settings.setWorkerStatus(plan.reason.name)
        Log.d(TAG, "Scheduled refresh in ${delay.toMinutes()} min (${plan.reason})")
    }

    /**
     * Schedules the next link *from inside* the worker. REPLACE would cancel
     * the currently running request, so the worker appends to the existing
     * unique chain instead.
     */
    suspend fun rescheduleFromWorker() {
        val currentSettings = settings.current()
        val flights = repository.getAllFlights()
        val plan = RefreshPolicy.plan(
            flights = flights,
            mode = currentSettings.refreshMode,
            fixedIntervalHours = currentSettings.fixedIntervalHours,
        )
        val delay = plan.delay
        if (delay == null) {
            settings.markScheduled(null)
            settings.setWorkerStatus("paused")
            return
        }
        val request = buildRequest(delay.toMillis())
        workManager.enqueueUniqueWork(WORK_NAME, ExistingWorkPolicy.APPEND_OR_REPLACE, request)
        settings.markScheduled(Instant.now().plus(delay))
        settings.setWorkerStatus(plan.reason.name)
    }

    /** Refresh now, e.g. after adding a flight or a manual pull-to-refresh. */
    fun refreshNow(delaySeconds: Long = 0L) {
        val request = OneTimeWorkRequestBuilder<FlightRefreshWorker>()
            .setInitialDelay(delaySeconds.coerceAtLeast(0L), TimeUnit.SECONDS)
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .setRequiresBatteryNotLow(true)
                    .build(),
            )
            .setInputData(workDataOf(FlightRefreshWorker.KEY_FORCE to true))
            .addTag(TAG)
            .build()
        workManager.enqueueUniqueWork(NOW_WORK_NAME, ExistingWorkPolicy.REPLACE, request)
    }

    private fun buildRequest(delayMillis: Long) =
        OneTimeWorkRequestBuilder<FlightRefreshWorker>()
            .setInitialDelay(delayMillis.coerceAtLeast(0L), TimeUnit.MILLISECONDS)
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .setRequiresBatteryNotLow(true)
                    .setRequiresStorageNotLow(true)
                    .build(),
            )
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.MINUTES)
            .setInputData(workDataOf(FlightRefreshWorker.KEY_FORCE to false))
            .addTag(TAG)
            .build()

    fun cancelAll() {
        workManager.cancelUniqueWork(WORK_NAME)
        workManager.cancelUniqueWork(NOW_WORK_NAME)
    }

    companion object {
        const val TAG = "flight-refresh"
        private const val WORK_NAME = "airo-refresh-chain"
        private const val NOW_WORK_NAME = "airo-refresh-now"
    }
}
