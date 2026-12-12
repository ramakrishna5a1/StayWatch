package com.staywatch.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.staywatch.data.local.StayWatchDatabase
import com.staywatch.data.local.entity.PriceAlertEntity
import com.staywatch.data.local.entity.PriceHistoryEntity
import com.staywatch.data.local.entity.TrackedHotelEntity
import com.staywatch.data.provider.MockPriceProvider
import com.staywatch.data.repository.HotelRepository
import com.staywatch.worker.PriceCheckScheduler
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class DetailsViewModel(application: Application, val hotelId: Long) : AndroidViewModel(application) {
    private val database = StayWatchDatabase.getDatabase(application)
    private val hotelRepository = HotelRepository(
        hotelDao = database.hotelDao(),
        priceHistoryDao = database.priceHistoryDao(),
        priceAlertDao = database.priceAlertDao(),
        monitoringSettingsDao = database.monitoringSettingsDao(),
        priceProvider = MockPriceProvider()
    )

    val hotel: Flow<TrackedHotelEntity?> = hotelRepository.getHotelById(hotelId)
    val priceHistory: Flow<List<PriceHistoryEntity>> = hotelRepository.getPriceHistory(hotelId)
    val alerts: Flow<List<PriceAlertEntity>> = hotelRepository.getAlertsForHotel(hotelId)

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    fun refreshPrice() {
        viewModelScope.launch {
            _isRefreshing.value = true
            try {
                hotelRepository.checkPrice(hotelId)
            } finally {
                _isRefreshing.value = false
            }
        }
    }

    fun updateHotel(
        hotelName: String,
        location: String,
        checkInDate: String,
        checkOutDate: String,
        guests: Int,
        roomPreference: String,
        targetPrice: Double,
        monitoringFrequencyMinutes: Int
    ) {
        viewModelScope.launch {
            val current = hotelRepository.getHotelSync(hotelId)
            if (current != null) {
                val updated = current.copy(
                    hotelName = hotelName,
                    location = location,
                    checkInDate = checkInDate,
                    checkOutDate = checkOutDate,
                    guests = guests,
                    roomPreference = roomPreference,
                    targetPrice = targetPrice,
                    monitoringFrequencyMinutes = monitoringFrequencyMinutes
                )
                hotelRepository.updateHotel(updated)
                PriceCheckScheduler.scheduleHotel(
                    getApplication(),
                    hotelId,
                    monitoringFrequencyMinutes
                )
            }
        }
    }

    fun deleteHotel(onDeleted: () -> Unit) {
        viewModelScope.launch {
            hotelRepository.deleteHotel(hotelId)
            PriceCheckScheduler.cancelHotel(getApplication(), hotelId)
            onDeleted()
        }
    }

    class Factory(
        private val application: Application,
        private val hotelId: Long
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(DetailsViewModel::class.java)) {
                return DetailsViewModel(application, hotelId) as T
            }
            throw IllegalArgumentException("Unknown ViewModel class")
        }
    }
}
