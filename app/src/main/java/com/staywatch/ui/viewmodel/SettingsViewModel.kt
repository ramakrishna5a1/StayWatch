package com.staywatch.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.staywatch.data.local.StayWatchDatabase
import com.staywatch.data.local.entity.MonitoringSettingsEntity
import com.staywatch.data.repository.SettingsRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(application: Application) : AndroidViewModel(application) {
    private val database = StayWatchDatabase.getDatabase(application)
    private val settingsRepository = SettingsRepository(database.monitoringSettingsDao())

    val settings: StateFlow<MonitoringSettingsEntity?> = settingsRepository.settings
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = null
        )

    fun updateSettings(newSettings: MonitoringSettingsEntity) {
        viewModelScope.launch {
            settingsRepository.updateSettings(newSettings)
            com.staywatch.StayWatchApplication.updateWorkFrequency(getApplication(), newSettings.defaultFrequencyMinutes)
        }
    }
}
