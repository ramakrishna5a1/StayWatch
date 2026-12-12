package com.staywatch.data.repository

import com.staywatch.data.local.dao.MonitoringSettingsDao
import com.staywatch.data.local.entity.MonitoringSettingsEntity
import kotlinx.coroutines.flow.Flow

class SettingsRepository(
    private val monitoringSettingsDao: MonitoringSettingsDao
) {
    val settings: Flow<MonitoringSettingsEntity?> = monitoringSettingsDao.observeSettings()

    suspend fun getSettings(): MonitoringSettingsEntity? {
        return monitoringSettingsDao.getSettings()
    }

    suspend fun updateSettings(settings: MonitoringSettingsEntity) {
        monitoringSettingsDao.upsertSettings(settings)
    }
}
