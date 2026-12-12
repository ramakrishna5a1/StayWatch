package com.staywatch.util

import com.staywatch.data.local.entity.TrackedHotelEntity

data class BookingLinks(
    val primary: String = "",
    val bookingCom: String = "",
    val oyo: String = "",
    val makeMyTrip: String = "",
    val agoda: String = "",
    val goibibo: String = ""
) {
    fun validationError(): String? {
        val links = listOf("Other" to primary) + additionalLinks()
        if (links.all { it.second.isBlank() }) return "Enter at least one booking URL."
        for ((source, url) in links) {
            if (url.isNotBlank()) {
                HotelInputValidator.validateBookingUrl(url)?.let { return "$source: $it" }
            }
        }
        return null
    }

    fun firstUrl(): String = (listOf(primary) + additionalLinks().map { it.second })
        .first { it.isNotBlank() }.trim()

    fun additionalLinks(): List<Pair<String, String>> = listOf(
        "Booking.com" to bookingCom,
        "OYO" to oyo,
        "MakeMyTrip" to makeMyTrip,
        "Agoda" to agoda,
        "Goibibo" to goibibo
    )

    fun trimmed(): BookingLinks = BookingLinks(
        primary.trim(), bookingCom.trim(), oyo.trim(), makeMyTrip.trim(), agoda.trim(), goibibo.trim()
    )
}

fun TrackedHotelEntity.bookingLinks(): BookingLinks = BookingLinks(
    primary = otherUrl,
    bookingCom = bookingComUrl,
    oyo = oyoUrl,
    makeMyTrip = makeMyTripUrl,
    agoda = agodaUrl,
    goibibo = goibiboUrl
)
