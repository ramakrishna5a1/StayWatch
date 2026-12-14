package com.staywatch.data.provider

import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.Call
import okhttp3.Callback
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume

data class BookingPageResult(val details: BookingDetails, val pageError: String? = null)

class BookingPageLoader(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .callTimeout(15, TimeUnit.SECONDS)
        .build()
) {
    suspend fun load(url: HttpUrl): BookingPageResult {
        val urlDetails = BookingDetailsExtractor.fromUrl(url)
        return suspendCancellableCoroutine { continuation ->
            val request = Request.Builder().url(url).header("Accept", "text/html").build()
            val call = client.newCall(request)
            continuation.invokeOnCancellation { call.cancel() }
            call.enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) {
                    if (continuation.isActive) {
                        continuation.resume(BookingPageResult(urlDetails, "Could not load the booking page."))
                    }
                }

                override fun onResponse(call: Call, response: Response) {
                    val result = try {
                        response.use {
                            when {
                                !it.isSuccessful -> BookingPageResult(urlDetails, "Booking page returned HTTP ${it.code}.")
                                it.body == null -> BookingPageResult(urlDetails, "Booking page was empty.")
                                else -> {
                                    val html = it.body!!.charStream().use { reader ->
                                        val buffer = CharArray(8192)
                                        val content = StringBuilder()
                                        while (content.length < MAX_PAGE_CHARS) {
                                            val count = reader.read(buffer, 0, minOf(buffer.size, MAX_PAGE_CHARS - content.length))
                                            if (count < 0) break
                                            content.append(buffer, 0, count)
                                        }
                                        content.toString()
                                    }
                                    val details = urlDetails.withFallback(BookingDetailsExtractor.fromUrl(it.request.url))
                                    if (html.contains("id=\"challenge-container\"", ignoreCase = true) &&
                                        html.contains("not a robot", ignoreCase = true)
                                    ) {
                                        BookingPageResult(
                                            details,
                                            "The site requires browser verification. Open the link in your browser and enter missing details manually."
                                        )
                                    } else {
                                        BookingPageResult(details.withFallback(BookingDetailsExtractor.fromHtml(html)))
                                    }
                                }
                            }
                        }
                    } catch (_: IOException) {
                        BookingPageResult(urlDetails, "Could not read the booking page.")
                    }
                    if (continuation.isActive) continuation.resume(result)
                }
            })
        }
    }

    private companion object {
        const val MAX_PAGE_CHARS = 2_000_000
    }
}
