package com.staywatch.worker

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.staywatch.data.local.StayWatchDatabase
import com.staywatch.data.provider.MockPriceProvider
import com.staywatch.data.repository.HotelRepository
import com.staywatch.util.NotificationHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class PriceCheckWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        try {
            val database = StayWatchDatabase.getDatabase(applicationContext)
            val hotelDao = database.hotelDao()
            val priceHistoryDao = database.priceHistoryDao()
            val priceAlertDao = database.priceAlertDao()
            val monitoringSettingsDao = database.monitoringSettingsDao()

            val settings = monitoringSettingsDao.getSettings()
            val notificationsEnabled = settings?.notificationEnabled ?: true

            val hotelRepository = HotelRepository(
                hotelDao = hotelDao,
                priceHistoryDao = priceHistoryDao,
                priceAlertDao = priceAlertDao,
                monitoringSettingsDao = monitoringSettingsDao,
                priceProvider = MockPriceProvider()
            )

            val hotels = hotelDao.getAllHotels()
            val startTime = System.currentTimeMillis()

            for (hotel in hotels) {
                val checkResult = hotelRepository.checkPrice(hotel.id)
                if (checkResult.isSuccess) {
                    val alerts = priceAlertDao.getAlertsForHotelSync(hotel.id)
                    val recentAlerts = alerts.filter { !it.isRead && it.timestamp >= startTime }
                    for (alert in recentAlerts) {
                        if (notificationsEnabled) {
                            NotificationHelper.showPriceAlertNotification(
                                context = applicationContext,
                                hotelId = hotel.id,
                                hotelName = hotel.hotelName,
                                message = alert.message,
                                alertId = alert.id
                            )
                        }
                    }
                }
            }

            Result.success()
        } catch (e: Exception) {
            e.printStackTrace()
            Result.retry()
        }
    }
}
