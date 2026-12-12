package com.staywatch.worker

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import java.util.concurrent.TimeUnit

object PriceCheckScheduler {
    fun cancelLegacySchedule(context: Context) {
        WorkManager.getInstance(context).cancelUniqueWork(LEGACY_WORK_NAME)
    }

    fun scheduleHotel(context: Context, hotelId: Long, frequencyMinutes: Int) {
        val request = PeriodicWorkRequestBuilder<PriceCheckWorker>(
            maxOf(frequencyMinutes, MIN_PERIODIC_INTERVAL_MINUTES).toLong(),
            TimeUnit.MINUTES
        )
            .setInputData(workDataOf(PriceCheckWorker.HOTEL_ID_KEY to hotelId))
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build()
            )
            .build()

        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            workName(hotelId),
            ExistingPeriodicWorkPolicy.UPDATE,
            request
        )
    }

    fun cancelHotel(context: Context, hotelId: Long) {
        WorkManager.getInstance(context).cancelUniqueWork(workName(hotelId))
    }

    private fun workName(hotelId: Long) = "$WORK_NAME_PREFIX$hotelId"

    private const val WORK_NAME_PREFIX = "StayWatchPriceCheckHotel-"
    private const val MIN_PERIODIC_INTERVAL_MINUTES = 15
    private const val LEGACY_WORK_NAME = "StayWatchPriceCheckPeriodicWork"
}
