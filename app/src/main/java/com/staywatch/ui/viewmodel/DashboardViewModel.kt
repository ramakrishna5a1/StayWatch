package com.staywatch.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.staywatch.data.local.StayWatchDatabase
import com.staywatch.data.local.entity.PriceAlertEntity
import com.staywatch.data.local.entity.TrackedHotelEntity
import com.staywatch.data.provider.MockPriceProvider
import com.staywatch.data.repository.HotelRepository
import com.staywatch.data.repository.SettingsRepository
import com.staywatch.worker.PriceCheckScheduler
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class DashboardViewModel(application: Application) : AndroidViewModel(application) {
    private val database = StayWatchDatabase.getDatabase(application)
    private val hotelRepository = HotelRepository(
        hotelDao = database.hotelDao(),
        priceHistoryDao = database.priceHistoryDao(),
        priceAlertDao = database.priceAlertDao(),
        monitoringSettingsDao = database.monitoringSettingsDao(),
        priceProvider = MockPriceProvider()
    )
    private val settingsRepository = SettingsRepository(database.monitoringSettingsDao())

    val hotels: StateFlow<List<TrackedHotelEntity>> = hotelRepository.allHotels
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val alerts: StateFlow<List<PriceAlertEntity>> = hotelRepository.getAllAlerts()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    fun deleteHotel(hotelId: Long) {
        viewModelScope.launch {
            hotelRepository.deleteHotel(hotelId)
            PriceCheckScheduler.cancelHotel(getApplication(), hotelId)
        }
    }

    fun refreshHotel(hotelId: Long) {
        viewModelScope.launch {
            _isRefreshing.value = true
            try {
                hotelRepository.checkPrice(hotelId)
            } finally {
                _isRefreshing.value = false
            }
        }
    }

    fun refreshAll() {
        viewModelScope.launch {
            _isRefreshing.value = true
            try {
                val currentList = hotels.value
                for (hotel in currentList) {
                    hotelRepository.checkPrice(hotel.id)
                }
            } finally {
                _isRefreshing.value = false
            }
        }
    }
}
