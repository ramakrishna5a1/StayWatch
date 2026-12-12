package com.staywatch.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.staywatch.data.local.entity.MonitoringSettingsEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface MonitoringSettingsDao {
    @Query("SELECT * FROM monitoring_settings WHERE id = 1")
    fun observeSettings(): Flow<MonitoringSettingsEntity?>

    @Query("SELECT * FROM monitoring_settings WHERE id = 1")
    suspend fun getSettings(): MonitoringSettingsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSettings(settings: MonitoringSettingsEntity)
}
