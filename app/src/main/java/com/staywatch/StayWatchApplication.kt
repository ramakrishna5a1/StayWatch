package com.staywatch

import android.app.Application
import com.staywatch.data.local.StayWatchDatabase
import com.staywatch.worker.PriceCheckScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class StayWatchApplication : Application() {
    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        
        // Initialize notification channel
        com.staywatch.util.NotificationHelper.createNotificationChannel(this)

        applicationScope.launch {
            PriceCheckScheduler.cancelLegacySchedule(applicationContext)
            val database = StayWatchDatabase.getDatabase(applicationContext)
            database.hotelDao().getAllHotels().forEach { hotel ->
                PriceCheckScheduler.scheduleHotel(
                    applicationContext,
                    hotel.id,
                    hotel.monitoringFrequencyMinutes
                )
            }
        }
    }
}
