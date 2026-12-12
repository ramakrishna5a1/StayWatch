package com.staywatch.data.repository

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PriceAlertPolicyTest {
    @Test
    fun unchangedPriceBelowTargetDoesNotCreateAnotherAlert() {
        listOf(10.0, 0.0).forEach { threshold ->
            assertFalse(
                PriceAlertPolicy.shouldCreateAlert(
                    previousPrice = 650.0,
                    previousAvailability = true,
                    newPrice = 650.0,
                    newAvailability = true,
                    targetPrice = 700.0,
                    thresholdPercent = threshold
                )
            )
        }
    }

    @Test
    fun targetCrossingAndAvailabilityTransitionCreateAlerts() {
        assertTrue(
            PriceAlertPolicy.shouldCreateAlert(
                previousPrice = 750.0,
                previousAvailability = true,
                newPrice = 700.0,
                newAvailability = true,
                targetPrice = 700.0,
                thresholdPercent = 10.0
            )
        )
        assertTrue(
            PriceAlertPolicy.shouldCreateAlert(
                previousPrice = 0.0,
                previousAvailability = false,
                newPrice = 650.0,
                newAvailability = true,
                targetPrice = 700.0,
                thresholdPercent = 10.0
            )
        )
    }

    @Test
    fun significantPriceDropCreatesAnAlert() {
        assertTrue(
            PriceAlertPolicy.shouldCreateAlert(
                previousPrice = 800.0,
                previousAvailability = true,
                newPrice = 700.0,
                newAvailability = true,
                targetPrice = 600.0,
                thresholdPercent = 10.0
            )
        )
    }
}
