package com.staywatch.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.staywatch.data.local.StayWatchDatabase
import com.staywatch.data.local.entity.TrackedHotelEntity
import com.staywatch.data.provider.BookingPageLoader
import com.staywatch.data.repository.HotelRepository
import com.staywatch.util.BookingLinks
import com.staywatch.util.HotelInputValidator
import com.staywatch.util.defaultStayDates
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

class AddHotelViewModel(application: Application) : AndroidViewModel(application) {
    private val bookingPageLoader = BookingPageLoader()
    private val database = StayWatchDatabase.getDatabase(application)
    private val hotelRepository = HotelRepository(
        hotelDao = database.hotelDao(),
        priceHistoryDao = database.priceHistoryDao(),
        priceAlertDao = database.priceAlertDao()
    )

    private val defaultDates = defaultStayDates()
    var bookingLinks = MutableStateFlow(BookingLinks())
    val bookingLinkDraft = MutableStateFlow("")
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
    private val _isExtracting = MutableStateFlow(false)
    val isExtracting: StateFlow<Boolean> = _isExtracting.asStateFlow()
    private val _extractStatus = MutableStateFlow<String?>(null)
    val extractStatus: StateFlow<String?> = _extractStatus.asStateFlow()

    fun updateBookingLinks(value: BookingLinks) {
        bookingLinks.value = value
        _extractStatus.value = null
        if (_uiState.value is AddHotelUiState.Error) _uiState.value = AddHotelUiState.Idle
    }
    fun updateBookingLinkDraft(value: String) {
        bookingLinkDraft.value = value
        if (_uiState.value is AddHotelUiState.Error) _uiState.value = AddHotelUiState.Idle
    }
    fun updateHotelName(value: String) { hotelName.value = value }
    fun updateLocation(value: String) { location.value = value }
    fun updateCheckInDate(value: String) { checkInDate.value = value }
    fun updateCheckOutDate(value: String) { checkOutDate.value = value }
    fun updateGuests(value: String) { guests.value = value }
    fun updateRoomPreference(value: String) { roomPreference.value = value }
    fun updateTargetPrice(value: String) { targetPrice.value = value }
    fun updateMonitoringFrequency(value: String) { monitoringFrequency.value = value }

    fun extractBookingDetails(value: String) {
        if (_isExtracting.value) return
        val url = value.trim().toHttpUrlOrNull()
        if (url == null || HotelInputValidator.validateBookingUrl(value) != null) {
            _extractStatus.value = "Enter a valid http or https booking URL."
            return
        }
        if (url.username.isNotEmpty() || url.password.isNotEmpty()) {
            _extractStatus.value = "Remove the username and password from the URL before loading the page."
            return
        }

        val originalLinks = bookingLinks.value
        val originalName = hotelName.value
        val originalLocation = location.value
        val originalCheckIn = checkInDate.value
        val originalCheckOut = checkOutDate.value
        val originalGuests = guests.value
        val originalRoom = roomPreference.value
        _isExtracting.value = true
        _extractStatus.value = null
        viewModelScope.launch {
            try {
                val result = bookingPageLoader.load(url)
                if (bookingLinks.value != originalLinks) {
                    _extractStatus.value = "Booking links changed while loading. Add the link again to retry."
                    return@launch
                }
                val filled = mutableListOf<String>()
                var keptEdits = false
                fun applyDetail(detail: String?, original: String, field: MutableStateFlow<String>, label: String) {
                    if (detail != null) {
                        if (field.value == original) {
                            field.value = detail
                            filled.add(label)
                        } else {
                            keptEdits = true
                        }
                    }
                }
                applyDetail(result.details.hotelName, originalName, hotelName, "hotel name")
                applyDetail(result.details.location, originalLocation, location, "location")
                applyDetail(result.details.checkIn, originalCheckIn, checkInDate, "check-in")
                applyDetail(result.details.checkOut, originalCheckOut, checkOutDate, "check-out")
                applyDetail(result.details.guests, originalGuests, guests, "guests")
                applyDetail(result.details.roomPreference, originalRoom, roomPreference, "room preference")

                _extractStatus.value = listOfNotNull(
                    result.pageError,
                    if (filled.isEmpty()) "Link added. No supported details were filled." else "Link added. Filled: ${filled.joinToString()}.",
                    if (keptEdits) "Fields you edited while loading were kept." else null,
                    "Review all details; target price and monitoring frequency are not imported."
                ).joinToString(" ")
            } finally {
                _isExtracting.value = false
            }
        }
    }

    fun saveHotel(onSuccess: () -> Unit) {
        if (bookingLinkDraft.value.isNotBlank()) {
            _uiState.value = AddHotelUiState.Error("Add the pasted booking link or clear the field before saving.")
            return
        }
        val links = bookingLinks.value.trimmed()
        val validationError = links.validationError() ?: HotelInputValidator.validateStayDetails(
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
        val target = targetPrice.value.toDouble()
        val guestCount = guests.value.toInt()
        val freq = monitoringFrequency.value.toInt()

        viewModelScope.launch {
            _uiState.value = AddHotelUiState.Loading
            try {
                val entity = TrackedHotelEntity(
                    bookingUrl = links.firstUrl(),
                    hotelName = name,
                    location = loc,
                    checkInDate = checkInDate.value,
                    checkOutDate = checkOutDate.value,
                    guests = guestCount,
                    roomPreference = roomPreference.value,
                    targetPrice = target,
                    currentPrice = 0.0,
                    currency = currency.value,
                    isAvailable = false,
                    lastCheckedTime = 0L,
                    monitoringFrequencyMinutes = freq,
                    otherUrl = links.primary,
                    bookingComUrl = links.bookingCom,
                    oyoUrl = links.oyo,
                    makeMyTripUrl = links.makeMyTrip,
                    agodaUrl = links.agoda,
                    goibiboUrl = links.goibibo
                )
                hotelRepository.addHotel(entity)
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
