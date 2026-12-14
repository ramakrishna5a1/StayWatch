package com.staywatch.data.provider

import com.sun.net.httpserver.HttpServer
import java.net.InetSocketAddress
import kotlinx.coroutines.runBlocking
import okhttp3.HttpUrl.Companion.toHttpUrl
import org.junit.Assert.assertEquals
import org.junit.Test

class BookingPageLoaderTest {
    @Test
    fun loadsPublicPageAndCombinesItWithUrlDetails() = runBlocking {
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/hotel") { exchange ->
            val html = """<script type="application/ld+json">{"@type":"Hotel","name":"Example","address":{"addressLocality":"Pune"}}</script>"""
            val body = html.toByteArray()
            exchange.sendResponseHeaders(200, body.size.toLong())
            exchange.responseBody.use { it.write(body) }
        }
        server.start()
        try {
            val url = "http://127.0.0.1:${server.address.port}/hotel?checkin=2030-05-01&adults=2".toHttpUrl()
            val result = BookingPageLoader().load(url)
            assertEquals(
                BookingDetails(hotelName = "Example", location = "Pune", checkIn = "2030-05-01", guests = "2"),
                result.details
            )
            assertEquals(null, result.pageError)
        } finally {
            server.stop(0)
        }
    }

    @Test
    fun keepsUrlDetailsAndReportsBlockedPage() = runBlocking {
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/") { exchange ->
            exchange.sendResponseHeaders(403, -1)
            exchange.close()
        }
        server.start()
        try {
            val url = "http://127.0.0.1:${server.address.port}/?checkin=2030-05-01".toHttpUrl()
            val result = BookingPageLoader().load(url)
            assertEquals("2030-05-01", result.details.checkIn)
            assertEquals("Booking page returned HTTP 403.", result.pageError)
        } finally {
            server.stop(0)
        }

        @Test
        fun reportsBrowserVerificationInsteadOfClaimingHotelDetailsWereLoaded() = runBlocking {
            val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
            server.createContext("/") { exchange ->
                val body = """<div id="challenge-container"></div><noscript>Verify that you're not a robot.</noscript>""".toByteArray()
                exchange.sendResponseHeaders(200, body.size.toLong())
                exchange.responseBody.use { it.write(body) }
            }
            server.start()
            try {
                val result = BookingPageLoader().load("http://127.0.0.1:${server.address.port}/?checkin=2030-05-01".toHttpUrl())
                assertEquals("2030-05-01", result.details.checkIn)
                assertEquals(
                    "The site requires browser verification. Open the link in your browser and enter missing details manually.",
                    result.pageError
                )
            } finally {
                server.stop(0)
            }
        }
    }
}
