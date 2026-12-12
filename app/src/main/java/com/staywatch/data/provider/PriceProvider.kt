package com.staywatch.data.provider

data class PriceResult(
    val price: Double,
    val isAvailable: Boolean,
    val timestamp: Long
)

interface PriceProvider {
    suspend fun fetchPrice(hotelUrl: String): PriceResult
}
