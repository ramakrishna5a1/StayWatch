package com.staywatch.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.staywatch.data.local.StayWatchDatabase
import com.staywatch.data.local.entity.PriceAlertEntity
import com.staywatch.data.provider.MockPriceProvider
import com.staywatch.data.repository.HotelRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class AlertsViewModel(application: Application) : AndroidViewModel(application) {
    private val database = StayWatchDatabase.getDatabase(application)
    private val hotelRepository = HotelRepository(
        hotelDao = database.hotelDao(),
        priceHistoryDao = database.priceHistoryDao(),
        priceAlertDao = database.priceAlertDao(),
        monitoringSettingsDao = database.monitoringSettingsDao(),
        priceProvider = MockPriceProvider()
    )

    val alerts: StateFlow<List<PriceAlertEntity>> = hotelRepository.getAllAlerts()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    fun markAsRead(alertId: Long) {
        viewModelScope.launch {
            hotelRepository.markAlertAsRead(alertId)
        }
    }

    fun markAllAsRead() {
        viewModelScope.launch {
            hotelRepository.markAllAlertsAsRead()
        }
    }
}
