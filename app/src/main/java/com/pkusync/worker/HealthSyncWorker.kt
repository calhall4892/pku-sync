package com.pkusync.worker

import android.content.Context
import androidx.glance.appwidget.updateAll
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.pkusync.data.HealthConnectRepository
import com.pkusync.data.NutritionSyncRepository
import com.pkusync.data.SettingsRepository
import com.pkusync.widget.PkuGlanceWidget
import java.util.concurrent.TimeUnit

class HealthSyncWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        return try {
            val hcRepo = HealthConnectRepository(applicationContext)
            val settingsRepo = SettingsRepository(applicationContext)
            val syncRepo = NutritionSyncRepository(hcRepo, settingsRepo)
            syncRepo.syncAll()
            PkuGlanceWidget().updateAll(applicationContext)
            Result.success()
        } catch (_: Exception) {
            Result.retry()
        }
    }

    companion object {
        private const val UNIQUE_WORK_NAME = "pku_sync_periodic_health_worker"

        fun schedulePeriodicSync(context: Context) {
            val request = PeriodicWorkRequestBuilder<HealthSyncWorker>(
                15,
                TimeUnit.MINUTES
            ).build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                UNIQUE_WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
        }
    }
}
