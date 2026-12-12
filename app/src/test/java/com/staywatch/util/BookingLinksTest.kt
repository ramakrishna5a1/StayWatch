package com.staywatch.util

import com.staywatch.data.local.entity.TrackedHotelEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BookingLinksTest {
    @Test
    fun acceptsAnySingleSourceAndRejectsEmptyOrInvalidLinks() {
        assertEquals("Enter at least one booking URL.", BookingLinks().validationError())
        val links = listOf(
            BookingLinks(primary = "https://example.com/hotel"),
            BookingLinks(bookingCom = "https://booking.com/hotel"),
            BookingLinks(oyo = "https://oyo.com/hotel"),
            BookingLinks(makeMyTrip = "https://makemytrip.com/hotel"),
            BookingLinks(agoda = "https://agoda.com/hotel"),
            BookingLinks(goibibo = "https://goibibo.com/hotel")
        )
        links.forEach { assertNull(it.validationError()) }
        assertEquals(
            "Agoda: Enter a valid http or https booking URL.",
            BookingLinks(oyo = "https://oyo.com", agoda = "ftp://agoda.com").validationError()
        )
    }

    @Test
    fun trimsLinksAndUsesNextSourceAfterRemoval() {
        val links = BookingLinks(oyo = " https://oyo.com/hotel ", agoda = " https://agoda.com/hotel ").trimmed()
        assertEquals("https://oyo.com/hotel", links.firstUrl())
        assertEquals("https://agoda.com/hotel", links.copy(oyo = "").firstUrl())
    }

    @Test
    fun preservesSavedLinksWhenReadingHotel() {
        val hotel = TrackedHotelEntity(
            bookingUrl = "https://example.com/old",
            otherUrl = "https://example.com/old",
            bookingComUrl = "https://booking.com/hotel",
            oyoUrl = "https://oyo.com/hotel",
            hotelName = "Hotel",
            location = "City",
            checkInDate = "2030-01-01",
            checkOutDate = "2030-01-02",
            guests = 1,
            roomPreference = "Private Room",
            targetPrice = 100.0,
            currentPrice = 120.0,
            currency = "INR",
            isAvailable = true,
            lastCheckedTime = 0,
            monitoringFrequencyMinutes = 60
        )
        assertEquals(
            BookingLinks(
                primary = "https://example.com/old",
                bookingCom = "https://booking.com/hotel",
                oyo = "https://oyo.com/hotel"
            ),
            hotel.bookingLinks()
        )
    }
}
