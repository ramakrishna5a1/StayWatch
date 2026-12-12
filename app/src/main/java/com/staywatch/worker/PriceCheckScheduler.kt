package com.staywatch.worker

import android.content.Context
import androidx.work.WorkManager

object PriceCheckScheduler {
    fun cancelLegacySchedule(context: Context) {
        WorkManager.getInstance(context).cancelUniqueWork(LEGACY_WORK_NAME)
    }

    fun cancelHotel(context: Context, hotelId: Long) {
        WorkManager.getInstance(context).cancelUniqueWork(workName(hotelId))
    }

    private fun workName(hotelId: Long) = "$WORK_NAME_PREFIX$hotelId"

    private const val WORK_NAME_PREFIX = "StayWatchPriceCheckHotel-"
    private const val LEGACY_WORK_NAME = "StayWatchPriceCheckPeriodicWork"
}
