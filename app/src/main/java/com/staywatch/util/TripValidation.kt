package com.staywatch.util

import java.text.ParsePosition
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun validateTripStay(place: String, from: String, to: String, bookingUrl: String, mapUrl: String): String? {
    if (place.isBlank()) return "Enter a visiting place."
    fun parse(value: String): Date? {
        if (!Regex("\\d{4}-\\d{2}-\\d{2}").matches(value)) return null
        val format = SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).apply { isLenient = false }
        val position = ParsePosition(0)
        return format.parse(value, position)?.takeIf { position.index == value.length }
    }
    val start = parse(from) ?: return "Enter a valid from date."
    val end = parse(to) ?: return "Enter a valid to date."
    if (end.before(start)) return "The to date cannot be before the from date."
    if (bookingUrl.isNotBlank() && HotelInputValidator.validateBookingUrl(bookingUrl) != null) {
        return "Enter a valid http or https booking link."
    }
    if (mapUrl.isNotBlank() && HotelInputValidator.validateBookingUrl(mapUrl) != null) {
        return "Enter a valid http or https map link."
    }
    return null
}

fun validateBookingDetails(checkInTime: String, reminderDays: Int): String? {
    if (checkInTime.isNotBlank() && !Regex("([01]\\d|2[0-3]):[0-5]\\d").matches(checkInTime)) {
        return "Enter check-in time as HH:MM (24-hour)."
    }
    if (reminderDays !in 0..365) return "Choose between 0 and 365 days before."
    return null
}
