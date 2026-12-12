package com.staywatch.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.staywatch.data.local.StayWatchDatabase
import com.staywatch.data.local.entity.TrackedHotelEntity
import com.staywatch.data.provider.MockPriceProvider
import com.staywatch.data.repository.HotelRepository
import com.staywatch.util.HotelInputValidator
import com.staywatch.util.defaultStayDates
import com.staywatch.worker.PriceCheckScheduler
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class AddHotelViewModel(application: Application) : AndroidViewModel(application) {
    private val database = StayWatchDatabase.getDatabase(application)
    private val hotelRepository = HotelRepository(
        hotelDao = database.hotelDao(),
        priceHistoryDao = database.priceHistoryDao(),
        priceAlertDao = database.priceAlertDao(),
        monitoringSettingsDao = database.monitoringSettingsDao(),
        priceProvider = MockPriceProvider()
    )

    private val defaultDates = defaultStayDates()
    var bookingUrl = MutableStateFlow("https://www.thehosteller.com/")
    var hotelName = MutableStateFlow("")
    var location = MutableStateFlow("")
    var checkInDate = MutableStateFlow(defaultDates.checkIn)
    var checkOutDate = MutableStateFlow(defaultDates.checkOut)
    var guests = MutableStateFlow("1")
    var roomPreference = MutableStateFlow("Mixed Dormitory") // "Mixed Dormitory", "Private Room", "Female Dormitory"
    var targetPrice = MutableStateFlow("1000")
    var monitoringFrequency = MutableStateFlow("60") // minutes
    var currency = MutableStateFlow("INR")

    init {
        viewModelScope.launch {
            database.monitoringSettingsDao().getSettings()?.let { settings ->
                monitoringFrequency.value = settings.defaultFrequencyMinutes.toString()
                currency.value = settings.currency
            }
        }
    }

    private val _uiState = MutableStateFlow<AddHotelUiState>(AddHotelUiState.Idle)
    val uiState: StateFlow<AddHotelUiState> = _uiState.asStateFlow()

    fun updateBookingUrl(value: String) { bookingUrl.value = value }
    fun updateHotelName(value: String) { hotelName.value = value }
    fun updateLocation(value: String) { location.value = value }
    fun updateCheckInDate(value: String) { checkInDate.value = value }
    fun updateCheckOutDate(value: String) { checkOutDate.value = value }
    fun updateGuests(value: String) { guests.value = value }
    fun updateRoomPreference(value: String) { roomPreference.value = value }
    fun updateTargetPrice(value: String) { targetPrice.value = value }
    fun updateMonitoringFrequency(value: String) { monitoringFrequency.value = value }

    fun saveHotel(onSuccess: () -> Unit) {
        val validationError = HotelInputValidator.validate(
            bookingUrl = bookingUrl.value,
            hotelName = hotelName.value,
            location = location.value,
            checkInDate = checkInDate.value,
            checkOutDate = checkOutDate.value,
            guests = guests.value,
            targetPrice = targetPrice.value,
            monitoringFrequency = monitoringFrequency.value
        )
        if (validationError != null) {
            _uiState.value = AddHotelUiState.Error(validationError)
            return
        }

        val name = hotelName.value.trim()
        val loc = location.value.trim()
        val url = bookingUrl.value.trim()
        val target = targetPrice.value.toDouble()
        val guestCount = guests.value.toInt()
        val freq = monitoringFrequency.value.toInt()

        viewModelScope.launch {
            _uiState.value = AddHotelUiState.Loading
            try {
                val initialPrice = target * 1.2
                val entity = TrackedHotelEntity(
                    bookingUrl = url,
                    hotelName = name,
                    location = loc,
                    checkInDate = checkInDate.value,
                    checkOutDate = checkOutDate.value,
                    guests = guestCount,
                    roomPreference = roomPreference.value,
                    targetPrice = target,
                    currentPrice = initialPrice,
                    currency = currency.value,
                    isAvailable = true,
                    lastCheckedTime = System.currentTimeMillis(),
                    monitoringFrequencyMinutes = freq
                )
                val hotelId = hotelRepository.addHotel(entity)
                PriceCheckScheduler.scheduleHotel(getApplication(), hotelId, freq)
                _uiState.value = AddHotelUiState.Success
                onSuccess()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.value = AddHotelUiState.Error(e.localizedMessage ?: "Failed to save hotel")
            }
        }
    }
}

sealed interface AddHotelUiState {
    object Idle : AddHotelUiState
    object Loading : AddHotelUiState
    object Success : AddHotelUiState
    data class Error(val message: String) : AddHotelUiState
}
