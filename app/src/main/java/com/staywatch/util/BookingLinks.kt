package com.staywatch.util

import com.staywatch.data.local.entity.TrackedHotelEntity
import java.net.URI
import java.net.URISyntaxException
import java.util.Locale

enum class BookingSource(val label: String) {
    OTHER("Other"), BOOKING("Booking.com"), OYO("OYO"),
    MAKEMYTRIP("MakeMyTrip"), AGODA("Agoda"), GOIBIBO("Goibibo");

    companion object {
        fun fromUrl(url: String): BookingSource {
            val host = try {
                URI(url.trim()).host?.lowercase(Locale.ROOT)
            } catch (_: URISyntaxException) {
                null
            } ?: return OTHER
            fun matches(domain: String) = host == domain || host.endsWith(".$domain")
            return when {
                matches("booking.com") -> BOOKING
                matches("oyo.com") || matches("oyorooms.com") -> OYO
                matches("makemytrip.com") -> MAKEMYTRIP
                matches("agoda.com") -> AGODA
                matches("goibibo.com") -> GOIBIBO
                else -> OTHER
            }
        }
    }
}

data class BookingLinks(
    val primary: String = "",
    val bookingCom: String = "",
    val oyo: String = "",
    val makeMyTrip: String = "",
    val agoda: String = "",
    val goibibo: String = ""
) {
    fun get(source: BookingSource): String = when (source) {
        BookingSource.OTHER -> primary
        BookingSource.BOOKING -> bookingCom
        BookingSource.OYO -> oyo
        BookingSource.MAKEMYTRIP -> makeMyTrip
        BookingSource.AGODA -> agoda
        BookingSource.GOIBIBO -> goibibo
    }

    fun with(source: BookingSource, url: String): BookingLinks = when (source) {
        BookingSource.OTHER -> copy(primary = url)
        BookingSource.BOOKING -> copy(bookingCom = url)
        BookingSource.OYO -> copy(oyo = url)
        BookingSource.MAKEMYTRIP -> copy(makeMyTrip = url)
        BookingSource.AGODA -> copy(agoda = url)
        BookingSource.GOIBIBO -> copy(goibibo = url)
    }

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
