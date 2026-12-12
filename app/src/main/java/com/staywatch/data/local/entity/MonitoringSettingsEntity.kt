package com.staywatch.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "monitoring_settings")
data class MonitoringSettingsEntity(
    @PrimaryKey
    val id: Int = 1,
    val notificationEnabled: Boolean,
    val currency: String,
    val defaultFrequencyMinutes: Int,
    val priceDropThresholdPercent: Double,
    val darkMode: Boolean
)
