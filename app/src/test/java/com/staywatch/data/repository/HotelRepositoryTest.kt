package com.staywatch.data.repository

import com.staywatch.data.local.dao.HotelDao
import com.staywatch.data.local.dao.PriceAlertDao
import com.staywatch.data.local.dao.PriceHistoryDao
import com.staywatch.data.local.entity.TrackedHotelEntity
import java.lang.reflect.Proxy
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class HotelRepositoryTest {
    @Test
    fun savingHotelDoesNotCreateSimulatedPriceHistory() = runBlocking {
        fun <T> fake(type: Class<T>, call: (String) -> Any?): T = type.cast(
            Proxy.newProxyInstance(type.classLoader, arrayOf(type)) { _, method, _ -> call(method.name) }
        )!!
        val hotelDao = fake(HotelDao::class.java) { method ->
            when (method) {
                "observeAllHotels" -> flowOf(emptyList<TrackedHotelEntity>())
                "insertHotel" -> 42L
                else -> error("Unexpected hotel operation: $method")
            }
        }
        val historyDao = fake(PriceHistoryDao::class.java) { error("Unexpected history write") }
        val alertDao = fake(PriceAlertDao::class.java) { error("Unexpected alert write") }
        val repository = HotelRepository(hotelDao, historyDao, alertDao)
        val hotel = TrackedHotelEntity(
            bookingUrl = "https://example.com/hotel",
            hotelName = "Hotel",
            location = "City",
            checkInDate = "2030-01-01",
            checkOutDate = "2030-01-02",
            guests = 1,
            roomPreference = "Private Room",
            targetPrice = 100.0,
            currentPrice = 0.0,
            currency = "INR",
            isAvailable = false,
            lastCheckedTime = 0,
            monitoringFrequencyMinutes = 60
        )
        assertEquals(42L, repository.addHotel(hotel))
    }
}
