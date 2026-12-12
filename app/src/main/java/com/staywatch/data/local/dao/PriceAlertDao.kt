package com.staywatch.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import com.staywatch.data.local.entity.PriceAlertEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface PriceAlertDao {
    @Insert
    suspend fun insertAlert(alert: PriceAlertEntity)

    @Query("SELECT * FROM price_alerts WHERE isVerified = 1 ORDER BY timestamp DESC")
    fun observeAllAlerts(): Flow<List<PriceAlertEntity>>

    @Query("SELECT * FROM price_alerts WHERE hotelId = :hotelId AND isVerified = 1 ORDER BY timestamp DESC")
    fun observeAlertsForHotel(hotelId: Long): Flow<List<PriceAlertEntity>>

    @Query("SELECT * FROM price_alerts WHERE hotelId = :hotelId AND isVerified = 1 ORDER BY timestamp DESC")
    suspend fun getAlertsForHotelSync(hotelId: Long): List<PriceAlertEntity>

    @Query("UPDATE price_alerts SET isRead = 1 WHERE id = :alertId")
    suspend fun markAsRead(alertId: Long)

    @Query("UPDATE price_alerts SET isRead = 1 WHERE isVerified = 1")
    suspend fun markAllAsRead()

    @Delete
    suspend fun deleteAlert(alert: PriceAlertEntity)
}
