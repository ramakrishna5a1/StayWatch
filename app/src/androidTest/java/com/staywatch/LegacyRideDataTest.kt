package com.staywatch

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LegacyRideDataTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val rideDatabase = "test_legacy_rides"
    private val hotelDatabase = "test_hotel_data"

    @After
    fun cleanup() {
        context.deleteDatabase(rideDatabase)
        context.deleteDatabase(hotelDatabase)
    }

    @Test
    fun deletesOnlyRideDataAndCanBeRepeated() {
        context.openOrCreateDatabase(rideDatabase, Context.MODE_PRIVATE, null).use {
            it.execSQL("CREATE TABLE ride_points (latitude REAL)")
            it.execSQL("INSERT INTO ride_points VALUES (1.0)")
        }
        context.openOrCreateDatabase(hotelDatabase, Context.MODE_PRIVATE, null).use {
            it.execSQL("CREATE TABLE hotels (name TEXT)")
        }

        assertTrue(deleteLegacyRideData(context, rideDatabase))
        assertFalse(context.getDatabasePath(rideDatabase).exists())
        assertTrue(context.getDatabasePath(hotelDatabase).exists())
        assertTrue(deleteLegacyRideData(context, rideDatabase))
    }
}
