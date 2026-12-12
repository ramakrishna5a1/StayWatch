package com.staywatch.data.provider

import kotlinx.coroutines.delay
import kotlin.random.Random

class MockPriceProvider : PriceProvider {
    override suspend fun fetchPrice(hotelUrl: String): PriceResult {
        delay(600) // Simulate network latency

        // 90% chance available, 10% sold out
        val isAvailable = Random.nextDouble() > 0.1

        // Realistic price fluctuation around typical hotel rates (e.g. 600 - 1200)
        val basePrice = 800.0
        val variation = Random.nextDouble(-0.2, 0.2)
        val price = ((basePrice * (1.0 + variation)) * 100).toInt() / 100.0

        return PriceResult(
            price = if (isAvailable) price else 0.0,
            isAvailable = isAvailable,
            timestamp = System.currentTimeMillis()
        )
    }
}
