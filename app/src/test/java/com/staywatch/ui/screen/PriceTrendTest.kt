package com.staywatch.ui.screen

import com.staywatch.data.local.entity.PriceHistoryEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PriceTrendTest {
    private fun entry(price: Double, available: Boolean = true) = PriceHistoryEntity(
        hotelId = 1,
        price = price,
        isAvailable = available,
        timestamp = 0
    )

    @Test
    fun soldOutLatestCheckDoesNotShowPriceDrop() {
        assertNull(priceTrend(listOf(entry(800.0), entry(0.0, available = false))))
    }

    @Test
    fun comparesAvailablePricesAcrossSoldOutChecks() {
        val history = listOf(entry(800.0), entry(0.0, available = false), entry(700.0))
        assertEquals(PriceTrend.DOWN, priceTrend(history))
        assertNull(priceTrend(listOf(entry(0.0, available = false), entry(700.0))))
    }

    @Test
    fun distinguishesIncreasesAndUnchangedPrices() {
        assertEquals(PriceTrend.UP, priceTrend(listOf(entry(700.0), entry(800.0))))
        assertEquals(PriceTrend.UNCHANGED, priceTrend(listOf(entry(700.0), entry(700.0))))
    }
}
