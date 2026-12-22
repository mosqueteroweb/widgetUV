package com.hermes.widgetuv.worker

import android.content.Context
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.hermes.widgetuv.data.LanguageManager
import com.hermes.widgetuv.data.repository.UvRepository
import com.hermes.widgetuv.widget.UvGlanceWidget
import com.hermes.widgetuv.widget.UvGlanceWidget2x1
import com.hermes.widgetuv.widget.UvGlanceWidget2x2
import com.hermes.widgetuv.widget.WidgetKeys
import kotlinx.coroutines.CancellationException

suspend fun updateAllGlanceWidgets(context: Context) {
    val appContext = context.applicationContext ?: context
    val isEnglish = LanguageManager.isEnglish(appContext)
    val nowStr = System.currentTimeMillis().toString()

    val manager = GlanceAppWidgetManager(appContext)
    listOf(UvGlanceWidget(), UvGlanceWidget2x1(), UvGlanceWidget2x2()).forEach { widget ->
        try {
            manager.getGlanceIds(widget.javaClass).forEach { id ->
                updateAppWidgetState(appContext, id) { prefs ->
                    prefs[WidgetKeys.IS_ENGLISH] = isEnglish
                    prefs[WidgetKeys.REFRESH_TRIGGER] = nowStr
                }
                widget.update(appContext, id)
            }
        } catch (e: Exception) {
            // One size failing must not leave the others without their update.
        }
    }
}

/** Downloads the forecast at 7:00 and 14:00. */
class UvSyncWorker(
    private val context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val downloaded = try {
            UvRepository(context).syncInBackground()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            false
        }
        if (!downloaded && runAttemptCount < MAX_RETRIES) return Result.retry()
        updateAllGlanceWidgets(context)
        // Re-schedule next daily occurrences
        UvScheduleManager.scheduleDailySyncs(context)
        return if (downloaded) Result.success() else Result.failure()
    }

    private companion object {
        /** With the 5 minutes of the first wait doubling each time, the last try is 75 minutes later. */
        const val MAX_RETRIES = 4
    }
}

/**
 * Lightweight Local Widget Refresh (Updates hourly from cached curve without GPS or Network)
 */
class UvHourlyLocalRefreshWorker(
    private val context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        return try {
            updateAllGlanceWidgets(context)
            Result.success()
        } catch (e: Exception) {
            Result.failure()
        }
    }
}
