package com.staywatch.data.local.entity

import androidx.room.Entity
import androidx.room.ColumnInfo
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "price_alerts",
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
data class PriceAlertEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val hotelId: Long,
    val message: String,
    val timestamp: Long,
    val isRead: Boolean = false,
    @ColumnInfo(defaultValue = "0") val isVerified: Boolean = false
)
