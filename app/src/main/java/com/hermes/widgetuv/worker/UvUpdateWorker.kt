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

/**
 * Worker for GPS + Network Full Sync (Triggered at 7:00 AM and 2:00 PM)
 */
class UvSyncWorker(
    private val context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val slot = inputData.getString("SLOT_TAG") ?: "SCHEDULED"
        val repository = UvRepository(context)
        return try {
            repository.syncWithGpsAndApi(slot)
            updateAllGlanceWidgets(context)
            // Re-schedule next daily occurrences
            UvScheduleManager.scheduleDailySyncs(context)
            Result.success()
        } catch (e: Exception) {
            Result.retry()
        }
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
