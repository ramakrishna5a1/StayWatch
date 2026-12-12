package com.staywatch.data.repository

import com.staywatch.data.local.dao.HotelDao
import com.staywatch.data.local.dao.PriceAlertDao
import com.staywatch.data.local.dao.PriceHistoryDao
import com.staywatch.data.local.entity.PriceAlertEntity
import com.staywatch.data.local.entity.PriceHistoryEntity
import com.staywatch.data.local.entity.TrackedHotelEntity
import kotlinx.coroutines.flow.Flow

internal object PriceAlertPolicy {
    fun shouldCreateAlert(
        previousPrice: Double,
        previousAvailability: Boolean,
        newPrice: Double,
        newAvailability: Boolean,
        targetPrice: Double,
        thresholdPercent: Double
    ): Boolean {
        val crossedTarget = previousAvailability &&
            newAvailability &&
            previousPrice > targetPrice &&
            newPrice <= targetPrice
        val significantDrop = previousAvailability &&
            newAvailability &&
            previousPrice > 0.0 &&
            newPrice < previousPrice &&
            ((previousPrice - newPrice) / previousPrice) * 100 >= thresholdPercent
        val becameAvailable = !previousAvailability && newAvailability
        return crossedTarget || significantDrop || becameAvailable
    }
}

class HotelRepository(
    private val hotelDao: HotelDao,
    private val priceHistoryDao: PriceHistoryDao,
    private val priceAlertDao: PriceAlertDao
) {
    val allHotels: Flow<List<TrackedHotelEntity>> = hotelDao.observeAllHotels()

    fun getHotelById(hotelId: Long): Flow<TrackedHotelEntity?> {
        return hotelDao.observeHotelById(hotelId)
    }

    suspend fun getHotelSync(hotelId: Long): TrackedHotelEntity? {
        return hotelDao.getHotelById(hotelId)
    }

    suspend fun addHotel(hotel: TrackedHotelEntity): Long {
        return hotelDao.insertHotel(hotel)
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

}
