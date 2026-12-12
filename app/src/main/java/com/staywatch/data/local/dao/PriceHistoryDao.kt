package com.staywatch.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.staywatch.data.local.entity.PriceHistoryEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface PriceHistoryDao {
    @Insert
    suspend fun insertHistory(history: PriceHistoryEntity)

    @Query("SELECT * FROM price_history WHERE hotelId = :hotelId AND isVerified = 1 ORDER BY timestamp ASC")
    fun observeHistoryForHotel(hotelId: Long): Flow<List<PriceHistoryEntity>>

    @Query("SELECT * FROM price_history WHERE hotelId = :hotelId AND isVerified = 1 ORDER BY timestamp ASC")
    suspend fun getHistoryForHotel(hotelId: Long): List<PriceHistoryEntity>
}
