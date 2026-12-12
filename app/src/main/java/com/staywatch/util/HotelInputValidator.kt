package com.staywatch.util

import java.net.URI
import java.net.URISyntaxException
import java.text.ParsePosition
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Calendar
import java.util.Locale

object HotelInputValidator {
    fun validate(
        bookingUrl: String,
        hotelName: String,
        location: String,
        checkInDate: String,
        checkOutDate: String,
        guests: String,
        targetPrice: String,
        monitoringFrequency: String
    ): String? {
        val urlError = validateBookingUrl(bookingUrl)
        if (urlError != null) return urlError

        return validateStayDetails(
            hotelName = hotelName,
            location = location,
            checkInDate = checkInDate,
            checkOutDate = checkOutDate,
            guests = guests,
            targetPrice = targetPrice,
            monitoringFrequency = monitoringFrequency
        )
    }

    fun validateStayDetails(
        hotelName: String,
        location: String,
        checkInDate: String,
        checkOutDate: String,
        guests: String,
        targetPrice: String,
        monitoringFrequency: String
    ): String? {
        if (hotelName.isBlank() || location.isBlank()) {
            return "Enter a hotel name and location."
        }

        val checkIn = parseDate(checkInDate)
            ?: return "Enter a valid check-in date in YYYY-MM-DD format."
        val checkOut = parseDate(checkOutDate)
            ?: return "Enter a valid check-out date in YYYY-MM-DD format."
        val today = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.time
        if (checkIn.before(today)) {
            return "Check-in date cannot be in the past."
        }
        if (!checkOut.after(checkIn)) {
            return "Check-out must be after check-in."
        }

        val guestCount = guests.toIntOrNull()
            ?: return "Enter a valid number of guests."
        if (guestCount < 1) {
            return "Guests must be at least 1."
        }

        val price = targetPrice.toDoubleOrNull()
            ?: return "Enter a valid target price."
        if (!price.isFinite() || price <= 0.0) {
            return "Target price must be greater than zero."
        }

        val frequency = monitoringFrequency.toIntOrNull()
            ?: return "Enter a valid monitoring frequency."
        if (frequency < MIN_MONITORING_FREQUENCY_MINUTES) {
            return "Monitoring frequency must be at least $MIN_MONITORING_FREQUENCY_MINUTES minutes."
        }
        return null
    }

    private fun validateBookingUrl(bookingUrl: String): String? {
        val uri = try {
            URI(bookingUrl.trim())
        } catch (_: URISyntaxException) {
            return "Enter a valid http or https booking URL."
        }
        if (uri.scheme?.lowercase(Locale.ROOT) !in setOf("http", "https") || uri.host.isNullOrBlank()) {
            return "Enter a valid http or https booking URL."
        }
        return null
    }

    private fun parseDate(value: String): Date? {
        if (!DATE_FORMAT_PATTERN.matches(value)) return null
        val format = SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).apply { isLenient = false }
        val position = ParsePosition(0)
        return format.parse(value, position)?.takeIf { position.index == value.length }
    }

    private val DATE_FORMAT_PATTERN = Regex("\\d{4}-\\d{2}-\\d{2}")

    const val MIN_MONITORING_FREQUENCY_MINUTES = 15
}
