package com.staywatch.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.staywatch.data.local.entity.TrackedHotelEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface HotelDao {
    @Query("SELECT * FROM tracked_hotels")
    fun observeAllHotels(): Flow<List<TrackedHotelEntity>>

    @Query("SELECT * FROM tracked_hotels")
    suspend fun getAllHotels(): List<TrackedHotelEntity>

    @Query("SELECT * FROM tracked_hotels WHERE id = :hotelId")
    suspend fun getHotelById(hotelId: Long): TrackedHotelEntity?

    @Query("SELECT * FROM tracked_hotels WHERE id = :hotelId")
    fun observeHotelById(hotelId: Long): Flow<TrackedHotelEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertHotel(hotel: TrackedHotelEntity): Long

    @Update
    suspend fun updateHotel(hotel: TrackedHotelEntity)

    @Delete
    suspend fun deleteHotel(hotel: TrackedHotelEntity)

    @Query("DELETE FROM tracked_hotels WHERE id = :hotelId")
    suspend fun deleteHotelById(hotelId: Long)

    @Query("UPDATE tracked_hotels SET currentPrice = :newPrice, isAvailable = :isAvailable, lastCheckedTime = :lastCheckedTime WHERE id = :hotelId")
    suspend fun updatePriceAndAvailability(hotelId: Long, newPrice: Double, isAvailable: Boolean, lastCheckedTime: Long)
}
