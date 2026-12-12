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
import com.staywatch.data.repository.HotelRepository
import com.staywatch.util.BookingLinks
import com.staywatch.worker.PriceCheckScheduler
import kotlinx.coroutines.CancellationException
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
        priceAlertDao = database.priceAlertDao()
    )

    val hotel: Flow<TrackedHotelEntity?> = hotelRepository.getHotelById(hotelId)
    val priceHistory: Flow<List<PriceHistoryEntity>> = hotelRepository.getPriceHistory(hotelId)
    val alerts: Flow<List<PriceAlertEntity>> = hotelRepository.getAlertsForHotel(hotelId)

    fun updateHotel(
        hotelName: String,
        location: String,
        checkInDate: String,
        checkOutDate: String,
        guests: Int,
        roomPreference: String,
        targetPrice: Double,
        monitoringFrequencyMinutes: Int,
        links: BookingLinks,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        viewModelScope.launch {
            try {
                val current = hotelRepository.getHotelSync(hotelId)
                    ?: throw IllegalStateException("Hotel no longer exists.")
                val updated = current.copy(
                    hotelName = hotelName,
                    location = location,
                    checkInDate = checkInDate,
                    checkOutDate = checkOutDate,
                    guests = guests,
                    roomPreference = roomPreference,
                    targetPrice = targetPrice,
                    monitoringFrequencyMinutes = monitoringFrequencyMinutes,
                    isVerifiedPrice = current.isVerifiedPrice &&
                        current.checkInDate == checkInDate &&
                        current.checkOutDate == checkOutDate &&
                        current.guests == guests &&
                        current.roomPreference == roomPreference &&
                        current.bookingUrl == links.firstUrl() &&
                        current.otherUrl == links.primary &&
                        current.bookingComUrl == links.bookingCom &&
                        current.oyoUrl == links.oyo &&
                        current.makeMyTripUrl == links.makeMyTrip &&
                        current.agodaUrl == links.agoda &&
                        current.goibiboUrl == links.goibibo,
                    bookingUrl = links.firstUrl(),
                    otherUrl = links.primary,
                    bookingComUrl = links.bookingCom,
                    oyoUrl = links.oyo,
                    makeMyTripUrl = links.makeMyTrip,
                    agodaUrl = links.agoda,
                    goibiboUrl = links.goibibo
                )
                hotelRepository.updateHotel(updated)
                onSuccess()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                onError(e.localizedMessage ?: "Unable to save hotel changes.")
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
