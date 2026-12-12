package com.staywatch.worker

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.staywatch.data.local.StayWatchDatabase
import com.staywatch.data.provider.MockPriceProvider
import com.staywatch.data.repository.HotelRepository
import com.staywatch.util.NotificationHelper
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class PriceCheckWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        try {
            val hotelId = inputData.getLong(HOTEL_ID_KEY, INVALID_HOTEL_ID)
            if (hotelId == INVALID_HOTEL_ID) {
                Log.e(TAG, "Periodic price check is missing a hotel ID")
                return@withContext Result.failure()
            }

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

            val startTime = System.currentTimeMillis()

            val hotel = hotelDao.getHotelById(hotelId) ?: return@withContext Result.success()
            val checkResult = hotelRepository.checkPrice(hotelId)
            if (checkResult.isFailure) {
                Log.e(TAG, "Price check failed for hotel $hotelId", checkResult.exceptionOrNull())
                return@withContext Result.retry()
            }

            val alerts = priceAlertDao.getAlertsForHotelSync(hotelId)
            val recentAlerts = alerts.filter { !it.isRead && it.timestamp >= startTime }
            for (alert in recentAlerts) {
                if (notificationsEnabled) {
                    NotificationHelper.showPriceAlertNotification(
                        context = applicationContext,
                        hotelId = hotelId,
                        hotelName = hotel.hotelName,
                        message = alert.message,
                        alertId = alert.id
                    )
                }
            }

            Result.success()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Periodic price check failed", e)
            Result.retry()
        }
    }

    companion object {
        const val HOTEL_ID_KEY = "hotel_id"
        private const val INVALID_HOTEL_ID = -1L
        private const val TAG = "PriceCheckWorker"
    }
}
