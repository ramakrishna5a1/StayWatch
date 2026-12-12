package com.staywatch

import android.app.Application
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.staywatch.data.local.StayWatchDatabase
import com.staywatch.worker.PriceCheckWorker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit

class StayWatchApplication : Application() {
    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        
        // Initialize notification channel
        com.staywatch.util.NotificationHelper.createNotificationChannel(this)

        // Schedule periodic WorkManager background price monitoring
        applicationScope.launch {
            val database = StayWatchDatabase.getDatabase(applicationContext)
            val settings = database.monitoringSettingsDao().getSettings()
            val frequencyMinutes = settings?.defaultFrequencyMinutes ?: 240 // Default 4 hours (240 mins)

            val repeatInterval = maxOf(frequencyMinutes.toLong(), 15L)

            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()

            val periodicWorkRequest = PeriodicWorkRequestBuilder<PriceCheckWorker>(
                repeatInterval, TimeUnit.MINUTES
            )
                .setConstraints(constraints)
                .build()

            WorkManager.getInstance(applicationContext).enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                periodicWorkRequest
            )
        }
    }

    companion object {
        const val WORK_NAME = "StayWatchPriceCheckPeriodicWork"

        fun updateWorkFrequency(context: Application, frequencyMinutes: Int) {
            val repeatInterval = maxOf(frequencyMinutes.toLong(), 15L)
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()

            val periodicWorkRequest = PeriodicWorkRequestBuilder<PriceCheckWorker>(
                repeatInterval, TimeUnit.MINUTES
            )
                .setConstraints(constraints)
                .build()

            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.REPLACE,
                periodicWorkRequest
            )
        }
    }
}
