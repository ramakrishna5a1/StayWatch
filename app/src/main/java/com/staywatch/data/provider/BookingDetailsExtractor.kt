package com.staywatch.data.provider

import com.squareup.moshi.JsonDataException
import com.squareup.moshi.Moshi
import okhttp3.HttpUrl
import org.jsoup.Jsoup
import java.io.IOException
import java.text.ParsePosition
import java.text.SimpleDateFormat
import java.util.Locale

data class BookingDetails(
    val hotelName: String? = null,
    val location: String? = null,
    val checkIn: String? = null,
    val checkOut: String? = null,
    val guests: String? = null,
    val roomPreference: String? = null
) {
    fun withFallback(other: BookingDetails) = BookingDetails(
        hotelName = hotelName ?: other.hotelName,
        location = location ?: other.location,
        checkIn = checkIn ?: other.checkIn,
        checkOut = checkOut ?: other.checkOut,
        guests = guests ?: other.guests,
        roomPreference = roomPreference ?: other.roomPreference
    )
}

object BookingDetailsExtractor {
    private val json = Moshi.Builder().build().adapter(Any::class.java)
    private val lodgingTypes = setOf("hotel", "hostel", "motel", "resort", "lodgingbusiness", "bedandbreakfast")
    val roomOptions = listOf(
        "Mixed Dormitory", "Female Dormitory", "Private Room",
        "Single Room", "Double Room", "Twin Room", "Deluxe Room", "Suite"
    )

    fun fromUrl(url: HttpUrl): BookingDetails {
        fun parameter(vararg names: String): String? {
            val values = url.queryParameterNames
                .filter { name -> names.any { it.equals(name, ignoreCase = true) } }
                .flatMap { url.queryParameterValues(it) }
                .filterNotNull()
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .distinct()
            return values.singleOrNull()
        }

        fun validDate(value: String?): String? {
            if (value == null) return null
            val pattern = when {
                Regex("\\d{4}-\\d{2}-\\d{2}").matches(value) -> "yyyy-MM-dd"
                Regex("\\d{8}").matches(value) -> "yyyyMMdd"
                else -> return null
            }
            val format = SimpleDateFormat(pattern, Locale.ROOT).apply { isLenient = false }
            val position = ParsePosition(0)
            val date = format.parse(value, position)?.takeIf { position.index == value.length } ?: return null
            return SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).format(date)
        }

        val total = parameter("guests", "guest_count", "totalguests")?.toIntOrNull()
        val adults = parameter("group_adults", "adults", "adultcount", "num_adults")?.toIntOrNull()
        val childrenNames = arrayOf("group_children", "children", "childcount", "num_children")
        val hasChildrenParameter = url.queryParameterNames.any { name ->
            childrenNames.any { it.equals(name, ignoreCase = true) }
        }
        val childrenValue = parameter(*childrenNames)
        val children = childrenValue?.toIntOrNull()
        val count = when {
            total != null -> total.toLong()
            adults != null && adults >= 1 && !hasChildrenParameter -> adults.toLong()
            adults != null && adults >= 1 && children != null && children >= 0 -> adults.toLong() + children
            else -> null
        }?.takeIf { it in 1..100 }
        val room = parameter("room_type", "roomtype")
            ?.let { value -> roomOptions.firstOrNull { it.equals(value, ignoreCase = true) } }

        return BookingDetails(
            checkIn = validDate(parameter("checkin", "check_in", "checkin_date", "checkindate")),
            checkOut = validDate(parameter("checkout", "check_out", "checkout_date", "checkoutdate")),
            guests = count?.toString(),
            roomPreference = room
        )
    }

    fun fromHtml(html: String): BookingDetails {
        val candidates = mutableListOf<Map<*, *>>()
        fun collect(value: Any?) {
            when (value) {
                is List<*> -> value.forEach(::collect)
                is Map<*, *> -> {
                    val types = when (val type = value["@type"]) {
                        is String -> listOf(type)
                        is List<*> -> type.filterIsInstance<String>()
                        else -> emptyList()
                    }
                    if (types.any { it.substringAfterLast('/').lowercase(Locale.ROOT) in lodgingTypes }) {
                        candidates.add(value)
                    }
                    collect(value["@graph"])
                }
            }
        }
        for (script in Jsoup.parse(html).select("script[type=application/ld+json]")) {
            val data = try {
                json.fromJson(script.data())
            } catch (_: IOException) {
                null
            } catch (_: JsonDataException) {
                null
            }
            collect(data)
        }
        val hotel = candidates.singleOrNull() ?: return BookingDetails()
        fun text(value: Any?): String? = (value as? String)?.trim()
            ?.takeIf { it.isNotEmpty() && it.length <= 200 }
        val name = text(hotel["name"])
        val address = hotel["address"]
        val location = when (address) {
            is String -> text(address)
            is Map<*, *> -> listOfNotNull(
                text(address["addressLocality"]),
                text(address["addressRegion"])
            ).distinct().joinToString(", ").takeIf { it.isNotEmpty() && it.length <= 200 }
            else -> null
        }
        return BookingDetails(hotelName = name, location = location)
    }
}
