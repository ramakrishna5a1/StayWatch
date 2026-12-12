package com.staywatch.data.local.entity

import androidx.room.Entity
import androidx.room.ColumnInfo
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "price_history",
    foreignKeys = [
        ForeignKey(
            entity = TrackedHotelEntity::class,
            parentColumns = ["id"],
            childColumns = ["hotelId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("hotelId")]
)
data class PriceHistoryEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val hotelId: Long,
    val price: Double,
    val isAvailable: Boolean,
    val timestamp: Long,
    @ColumnInfo(defaultValue = "0") val isVerified: Boolean = false
)
