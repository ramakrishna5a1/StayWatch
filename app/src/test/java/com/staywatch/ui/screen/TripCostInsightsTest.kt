package com.staywatch.ui.screen

import com.staywatch.data.local.TripCostRow
import org.junit.Assert.assertEquals
import org.junit.Test

class TripCostInsightsTest {
    @Test
    fun combinesCategoriesAndSeparatelyCountsUnassignedFuel() {
        val result = summarizeTripCosts(listOf(
            TripCostRow(stayId = 1, category = "Food", amountPaise = 10000),
            TripCostRow(stayId = 1, category = "fuel", amountPaise = 20000),
            TripCostRow(stayId = 2, category = "Fuel", amountPaise = 30000),
            TripCostRow(stayId = null, category = "Fuel", amountPaise = 40000)
        ))
        assertEquals(100000L, result.total)
        assertEquals(40000L, result.unassigned)
        assertEquals(mapOf(1L to 30000L, 2L to 30000L), result.byPlace)
        assertEquals(listOf(90000L, 10000L), result.byCategory.map { it.amountPaise })
    }

    @Test
    fun emptyTripHasZeroCosts() {
        val result = summarizeTripCosts(emptyList())
        assertEquals(0L, result.total)
        assertEquals(0L, result.unassigned)
        assertEquals(emptyMap<Long, Long>(), result.byPlace)
        assertEquals(emptyList<CategoryCost>(), result.byCategory)
    }
}
