package com.staywatch.util

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Test

class HotelInputValidatorTest {
    private val dates = defaultStayDates()

    @Test
    fun acceptsValidBookingDetails() {
        assertEquals(
            null,
            HotelInputValidator.validate(
                bookingUrl = "https://example.com/stay",
                hotelName = "Hotel",
                location = "City",
                checkInDate = dates.checkIn,
                checkOutDate = dates.checkOut,
                guests = "2",
                targetPrice = "700",
                monitoringFrequency = "60"
            )
        )
    }

    @Test
    fun rejectsInvalidUrlAndDates() {
        assertEquals(
            "Enter a valid http or https booking URL.",
            HotelInputValidator.validate(
                bookingUrl = "ftp://example.com/stay",
                hotelName = "Hotel",
                location = "City",
                checkInDate = dates.checkIn,
                checkOutDate = dates.checkOut,
                guests = "1",
                targetPrice = "700",
                monitoringFrequency = "60"
            )
        )
        assertEquals(
            "Enter a valid check-in date in YYYY-MM-DD format.",
            HotelInputValidator.validate(
                bookingUrl = "https://example.com/stay",
                hotelName = "Hotel",
                location = "City",
                checkInDate = "2027-02-30",
                checkOutDate = dates.checkOut,
                guests = "1",
                targetPrice = "700",
                monitoringFrequency = "60"
            )
        )
    }

    @Test
    fun rejectsInvalidTripOrderAndFrequencyBelowWorkManagerMinimum() {
        assertEquals(
            "Check-out must be after check-in.",
            HotelInputValidator.validate(
                bookingUrl = "https://example.com/stay",
                hotelName = "Hotel",
                location = "City",
                checkInDate = dates.checkOut,
                checkOutDate = dates.checkOut,
                guests = "1",
                targetPrice = "700",
                monitoringFrequency = "60"
            )
        )
        assertEquals(
            "Monitoring frequency must be at least 15 minutes.",
            HotelInputValidator.validate(
                bookingUrl = "https://example.com/stay",
                hotelName = "Hotel",
                location = "City",
                checkInDate = dates.checkIn,
                checkOutDate = dates.checkOut,
                guests = "1",
                targetPrice = "700",
                monitoringFrequency = "14"
            )
        )
    }

    @Test
    fun rejectsPastCheckInDate() {
        val pastCheckIn = Calendar.getInstance().apply {
            add(Calendar.DAY_OF_YEAR, -1)
        }.time
        val pastCheckInString = SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).format(pastCheckIn)
        assertEquals(
            "Check-in date cannot be in the past.",
            HotelInputValidator.validate(
                bookingUrl = "https://example.com/stay",
                hotelName = "Hotel",
                location = "City",
                checkInDate = pastCheckInString,
                checkOutDate = dates.checkOut,
                guests = "1",
                targetPrice = "700",
                monitoringFrequency = "60"
            )
        )
    }

    @Test
    fun rejectsNonPositiveGuestsAndTargetPrice() {
        assertEquals(
            "Guests must be at least 1.",
            HotelInputValidator.validate(
                bookingUrl = "https://example.com/stay",
                hotelName = "Hotel",
                location = "City",
                checkInDate = dates.checkIn,
                checkOutDate = dates.checkOut,
                guests = "0",
                targetPrice = "700",
                monitoringFrequency = "60"
            )
        )
        assertEquals(
            "Target price must be greater than zero.",
            HotelInputValidator.validate(
                bookingUrl = "https://example.com/stay",
                hotelName = "Hotel",
                location = "City",
                checkInDate = dates.checkIn,
                checkOutDate = dates.checkOut,
                guests = "1",
                targetPrice = "0",
                monitoringFrequency = "60"
            )
        )
    }
}
