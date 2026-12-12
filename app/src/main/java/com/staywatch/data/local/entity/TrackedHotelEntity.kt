package com.staywatch.data.local.entity

import androidx.room.Entity
import androidx.room.ColumnInfo
import androidx.room.PrimaryKey

@Entity(tableName = "tracked_hotels")
data class TrackedHotelEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val bookingUrl: String,
    val hotelName: String,
    val location: String,
    val checkInDate: String,
    val checkOutDate: String,
    val guests: Int,
    val roomPreference: String,
    val targetPrice: Double,
    val currentPrice: Double,
    val currency: String,
    val isAvailable: Boolean,
    val lastCheckedTime: Long,
    val monitoringFrequencyMinutes: Int,
    @ColumnInfo(defaultValue = "0") val isVerifiedPrice: Boolean = false,
    @ColumnInfo(defaultValue = "''") val otherUrl: String = "",
    @ColumnInfo(defaultValue = "''") val bookingComUrl: String = "",
    @ColumnInfo(defaultValue = "''") val oyoUrl: String = "",
    @ColumnInfo(defaultValue = "''") val makeMyTripUrl: String = "",
    @ColumnInfo(defaultValue = "''") val agodaUrl: String = "",
    @ColumnInfo(defaultValue = "''") val goibiboUrl: String = ""
)
