package com.hermes.widgetuv.worker

import android.content.Context
import androidx.work.*
import java.time.Duration
import java.time.LocalDateTime
import java.time.LocalTime
import java.util.concurrent.TimeUnit

object UvScheduleManager {
    private const val WORK_7AM = "uv_sync_7am"
    private const val WORK_2PM = "uv_sync_2pm"
    private const val WORK_HOURLY = "uv_hourly_local_refresh"

    fun setupAllSchedules(context: Context) {
        scheduleDailySyncs(context)
        scheduleHourlyLocalRefresh(context)
    }

    fun scheduleDailySyncs(context: Context) {
        val workManager = WorkManager.getInstance(context)

        listOf(WORK_7AM to 7, WORK_2PM to 14).forEach { (name, hour) ->
            val request = OneTimeWorkRequestBuilder<UvSyncWorker>()
                .setInitialDelay(calculateDelayToNext(hour, 0).toMillis(), TimeUnit.MILLISECONDS)
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 5, TimeUnit.MINUTES)
                .setConstraints(
                    Constraints.Builder()
                        .setRequiredNetworkType(NetworkType.CONNECTED)
                        .build()
                )
                .build()
            workManager.enqueueUniqueWork(name, ExistingWorkPolicy.REPLACE, request)
        }
    }

    private fun scheduleHourlyLocalRefresh(context: Context) {
        val workManager = WorkManager.getInstance(context)
        // Local widget updates every hour (no network constraint, no GPS)
        val request = PeriodicWorkRequestBuilder<UvHourlyLocalRefreshWorker>(1, TimeUnit.HOURS)
            .build()
        workManager.enqueueUniquePeriodicWork(
            WORK_HOURLY,
            ExistingPeriodicWorkPolicy.KEEP,
            request
        )
    }

    internal fun calculateDelayToNext(
        targetHour: Int,
        targetMinute: Int,
        from: LocalDateTime = LocalDateTime.now()
    ): Duration {
        var target = from.with(LocalTime.of(targetHour, targetMinute, 0))
        if (from.isAfter(target)) {
            target = target.plusDays(1)
        }
        return Duration.between(from, target)
    }

    fun cancelAll(context: Context) {
        val workManager = WorkManager.getInstance(context)
        workManager.cancelUniqueWork(WORK_7AM)
        workManager.cancelUniqueWork(WORK_2PM)
        workManager.cancelUniqueWork(WORK_HOURLY)
    }
}
