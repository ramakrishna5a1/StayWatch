package com.staywatch.data.provider

import okhttp3.HttpUrl.Companion.toHttpUrl
import org.junit.Assert.assertEquals
import org.junit.Test

class BookingDetailsExtractorTest {
    @Test
    fun extractsDatesGuestsAndRecognizedRoomFromUrl() {
        val url = "https://example.com/hotel?checkin=2030-05-01&checkOut=20300504&group_adults=2&group_children=1&room_type=Double%20Room".toHttpUrl()
        assertEquals(
            BookingDetails(checkIn = "2030-05-01", checkOut = "2030-05-04", guests = "3", roomPreference = "Double Room"),
            BookingDetailsExtractor.fromUrl(url)
        )
    }

    @Test
    fun ignoresInvalidOrAmbiguousUrlDetails() {
        val url = "https://example.com/?checkin=2030-02-30&checkout=2030-05-02&checkout=2030-05-03&adults=-1&children=2&room_type=2".toHttpUrl()
        assertEquals(BookingDetails(), BookingDetailsExtractor.fromUrl(url))
        val conflictingChildren = "https://example.com/?adults=2&children=1&children=2".toHttpUrl()
        assertEquals(BookingDetails(), BookingDetailsExtractor.fromUrl(conflictingChildren))
    }

    @Test
    fun extractsHotelAndLocationFromStructuredPageData() {
        val html = """
            <script type="application/ld+json">
              {"@graph": [
                {"@type": "WebSite", "name": "Booking site"},
                {"@type": ["https://schema.org/Hotel", "LocalBusiness"], "name": "Example Hotel",
                 "address": {"addressLocality": "Pune", "addressRegion": "Maharashtra"}}
              ]}
            </script>
        """.trimIndent()
        assertEquals(
            BookingDetails(hotelName = "Example Hotel", location = "Pune, Maharashtra"),
            BookingDetailsExtractor.fromHtml(html)
        )
    }

    @Test
    fun ignoresMalformedDataAndAmbiguousHotelListings() {
        val html = """
            <script type="application/ld+json">{bad json}</script>
            <script type="application/ld+json">
              [{"@type":"Hotel","name":"First"},{"@type":"Hotel","name":"Second"}]
            </script>
        """.trimIndent()
        assertEquals(BookingDetails(), BookingDetailsExtractor.fromHtml(html))
        val oversizedName = "x".repeat(201)
        val oversized = """<script type="application/ld+json">{"@type":"Hotel","name":"$oversizedName"}</script>"""
        assertEquals(BookingDetails(), BookingDetailsExtractor.fromHtml(oversized))
    }
}
