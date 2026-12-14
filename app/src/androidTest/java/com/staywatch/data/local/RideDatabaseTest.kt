package com.staywatch.data.local

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RideDatabaseTest {
    @Test
    fun savesStopsInOrderAndDeletesRouteHistoryWithRide() = runBlocking {
        val database = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(), RideDatabase::class.java
        ).build()
        try {
            val dao = database.rideDao()
            val rideId = dao.addRide(Ride(name = "Long ride", origin = "Pune"))
            dao.addStop(RideStop(rideId = rideId, destination = "Goa", arrivalDate = "2026-12-20", departureDate = "2026-12-22"))
            dao.addStop(RideStop(rideId = rideId, destination = "Mangaluru", arrivalDate = "2026-12-22", departureDate = "2026-12-23"))
            dao.addPoint(RidePoint(rideId = rideId, latitude = 15.0, longitude = 74.0, timestamp = 123))

            assertEquals(listOf("Goa", "Mangaluru"), dao.observeStops(rideId).first().map { it.destination })
            assertEquals(1, dao.observeRecentPoints(rideId).first().size)

            dao.deleteRide(rideId)
            assertEquals(emptyList<RideStop>(), dao.observeStops(rideId).first())
            assertEquals(emptyList<RidePoint>(), dao.observeRecentPoints(rideId).first())
        } finally {
            database.close()
        }
    }
}
