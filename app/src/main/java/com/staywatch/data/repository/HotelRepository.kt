package com.staywatch.data.repository

import com.staywatch.data.local.dao.HotelDao
import com.staywatch.data.local.dao.MonitoringSettingsDao
import com.staywatch.data.local.dao.PriceAlertDao
import com.staywatch.data.local.dao.PriceHistoryDao
import com.staywatch.data.local.entity.PriceAlertEntity
import com.staywatch.data.local.entity.PriceHistoryEntity
import com.staywatch.data.local.entity.TrackedHotelEntity
import com.staywatch.data.provider.PriceProvider
import com.staywatch.data.provider.PriceResult
import kotlinx.coroutines.flow.Flow
import java.util.Locale

class HotelRepository(
    private val hotelDao: HotelDao,
    private val priceHistoryDao: PriceHistoryDao,
    private val priceAlertDao: PriceAlertDao,
    private val monitoringSettingsDao: MonitoringSettingsDao,
    private val priceProvider: PriceProvider
) {
    val allHotels: Flow<List<TrackedHotelEntity>> = hotelDao.observeAllHotels()

    fun getHotelById(hotelId: Long): Flow<TrackedHotelEntity?> {
        return hotelDao.observeHotelById(hotelId)
    }

    suspend fun getHotelSync(hotelId: Long): TrackedHotelEntity? {
        return hotelDao.getHotelById(hotelId)
    }

    suspend fun addHotel(hotel: TrackedHotelEntity): Long {
        val id = hotelDao.insertHotel(hotel)
        priceHistoryDao.insertHistory(
            PriceHistoryEntity(
                hotelId = id,
                price = hotel.currentPrice,
                isAvailable = hotel.isAvailable,
                timestamp = hotel.lastCheckedTime
            )
        )
        return id
    }

    suspend fun updateHotel(hotel: TrackedHotelEntity) {
        hotelDao.updateHotel(hotel)
    }

    suspend fun deleteHotel(hotelId: Long) {
        hotelDao.deleteHotelById(hotelId)
    }

    fun getPriceHistory(hotelId: Long): Flow<List<PriceHistoryEntity>> {
        return priceHistoryDao.observeHistoryForHotel(hotelId)
    }

    fun getAllAlerts(): Flow<List<PriceAlertEntity>> {
        return priceAlertDao.observeAllAlerts()
    }

    fun getAlertsForHotel(hotelId: Long): Flow<List<PriceAlertEntity>> {
        return priceAlertDao.observeAlertsForHotel(hotelId)
    }

    suspend fun markAlertAsRead(alertId: Long) {
        priceAlertDao.markAsRead(alertId)
    }

    suspend fun markAllAlertsAsRead() {
        priceAlertDao.markAllAsRead()
    }

    suspend fun checkPrice(hotelId: Long): Result<PriceResult> {
        return try {
            val hotel = hotelDao.getHotelById(hotelId)
                ?: return Result.failure(IllegalArgumentException("Hotel not found with id $hotelId"))

            val priceResult = priceProvider.fetchPrice(hotel.bookingUrl)
            val currentTime = System.currentTimeMillis()

            // Update hotel in database
            hotelDao.updatePriceAndAvailability(
                hotelId = hotelId,
                newPrice = priceResult.price,
                isAvailable = priceResult.isAvailable,
                lastCheckedTime = currentTime
            )

            // Insert price history
            priceHistoryDao.insertHistory(
                PriceHistoryEntity(
                    hotelId = hotelId,
                    price = priceResult.price,
                    isAvailable = priceResult.isAvailable,
                    timestamp = currentTime
                )
            )

            // Check if alert should be generated (e.g. price <= targetPrice or dropped significantly)
            val settings = monitoringSettingsDao.getSettings()
            val thresholdPercent = settings?.priceDropThresholdPercent ?: 10.0

            val priceDroppedBelowTarget = priceResult.isAvailable && priceResult.price <= hotel.targetPrice
            val previousPrice = hotel.currentPrice
            val dropPercent = if (previousPrice > 0) ((previousPrice - priceResult.price) / previousPrice) * 100 else 0.0
            val significantDrop = priceResult.isAvailable && dropPercent >= thresholdPercent
            val roomBecameAvailable = !hotel.isAvailable && priceResult.isAvailable

            if (priceDroppedBelowTarget || significantDrop || roomBecameAvailable) {
                val message = when {
                    priceDroppedBelowTarget -> "Great news! ${hotel.hotelName} price dropped to ${priceResult.price} ${hotel.currency}, which is at or below your target (${hotel.targetPrice})!"
                    roomBecameAvailable -> "Good news! ${hotel.hotelName} is now available at ${priceResult.price} ${hotel.currency}."
                    else -> "Price drop alert! ${hotel.hotelName} dropped by ${String.format(Locale.getDefault(), "%.1f", dropPercent)}% to ${priceResult.price} ${hotel.currency}."
                }

                priceAlertDao.insertAlert(
                    PriceAlertEntity(
                        hotelId = hotelId,
                        message = message,
                        timestamp = currentTime,
                        isRead = false
                    )
                )
            }

            Result.success(priceResult)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
