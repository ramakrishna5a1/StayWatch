package com.staywatch.data.local

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import android.database.SQLException
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TripDatabaseTest {
    @Test
    fun checklistIsPerTripAndSurvivesBackupAndRestore() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(), TripDatabase::class.java
        ).build()
        try {
            val dao = db.tripDao()
            val first = db.createTrip("First")
            val second = db.createTrip("Second")
            val original = dao.observeChecklist(first).first()
            assertEquals(starterChecklist, original.map { it.title })
            dao.updateChecklistItem(original.first().copy(title = "Passport", isChecked = true))
            dao.insertChecklistItem(ChecklistItem(tripId = first, title = "Camera"))
            assertEquals(false, dao.observeChecklist(second).first().first().isChecked)
            dao.observeChecklist(second).first().forEach { dao.deleteChecklistItem(it.id, second) }
            db.replaceTrips(TripBackup.decode(TripBackup.encode(db.exportTrips())))
            val restored = dao.getTrips().first { it.name == "First" }
            val restoredSecond = dao.getTrips().first { it.name == "Second" }
            assertTrue(dao.observeChecklist(restoredSecond.id).first().isEmpty())
            val checklist = dao.observeChecklist(restored.id).first()
            assertEquals("Passport", checklist.first().title)
            assertTrue(checklist.first().isChecked)
            assertEquals("Camera", checklist.last().title)
            dao.deleteTrip(restored.id)
            assertTrue(dao.observeChecklist(restored.id).first().isEmpty())
        } finally {
            db.close()
        }
    }

    @Test
    fun tripCostRowsExcludePendingAndOtherTripsWithoutDoubleCounting() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(), TripDatabase::class.java
        ).build()
        try {
            val dao = db.tripDao()
            val first = dao.insertTrip(Trip(name = "First"))
            val second = dao.insertTrip(Trip(name = "Second"))
            val place = dao.insertStay(TripStay(tripId = first, place = "Goa", fromDate = "2030-01-01",
                toDate = "2030-01-03", isBooked = false, bookingUrl = "", mapUrl = "", notes = ""))
            dao.insertPlaceExpense(PlaceExpense(stayId = place, date = "2030-01-02", category = "Food",
                description = "", amountPaise = 10000))
            dao.insertPlaceExpense(PlaceExpense(stayId = place, date = "2030-01-02", category = "Food",
                description = "", amountPaise = 20000))
            dao.insertFuelExpense(FuelExpense(tripId = first, stayId = place, date = "2030-01-02",
                amountPaise = 150000, needsReview = false, fingerprint = "saved"))
            dao.insertFuelExpense(FuelExpense(tripId = first, stayId = null, date = "2030-01-02",
                amountPaise = 160000, needsReview = false, fingerprint = "unassigned"))
            dao.insertFuelExpense(FuelExpense(tripId = first, stayId = place, date = "2030-01-02",
                amountPaise = 170000, needsReview = true, fingerprint = "pending"))
            dao.insertFuelExpense(FuelExpense(tripId = second, stayId = null, date = "2030-01-02",
                amountPaise = 180000, needsReview = false, fingerprint = "other"))
            val rows = dao.observeTripCosts(first).first()
            assertEquals(340000L, rows.sumOf { it.amountPaise })
            assertEquals(30000L, rows.single { it.category == "Food" }.amountPaise)
            assertEquals(150000L, rows.single { it.category == "Fuel" && it.stayId == place }.amountPaise)
            assertEquals(160000L, rows.single { it.stayId == null }.amountPaise)
        } finally {
            db.close()
        }
    }

    @Test
    fun exportKeepsTripsAndExpensesSeparatedAndExcludesPendingFuel() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(), TripDatabase::class.java
        ).build()
        try {
            val dao = db.tripDao()
            val first = dao.insertTrip(Trip(name = "First"))
            val second = dao.insertTrip(Trip(name = "Second"))
            val template = TripStay(tripId = first, place = "Goa", fromDate = "2030-01-01",
                toDate = "2030-01-03", isBooked = false, bookingUrl = "", mapUrl = "", notes = "")
            val firstPlace = dao.insertStay(template)
            val secondPlace = dao.insertStay(template.copy(tripId = second, place = "Pune"))
            dao.insertPlaceExpense(PlaceExpense(stayId = firstPlace, date = "2030-01-02", category = "Food", description = "", amountPaise = 10000))
            dao.insertPlaceExpense(PlaceExpense(stayId = secondPlace, date = "2030-01-02", category = "Stay", description = "", amountPaise = 20000))
            dao.insertFuelExpense(FuelExpense(tripId = first, stayId = firstPlace, date = "2030-01-02", amountPaise = 150000, needsReview = false, fingerprint = "saved"))
            dao.insertFuelExpense(FuelExpense(tripId = second, stayId = secondPlace, date = "2030-01-02", amountPaise = 160000, needsReview = true, fingerprint = "pending"))
            val exported = db.exportTrips().associateBy { it.name }
            assertEquals("Food", exported.getValue("First").placeExpenses.single().category)
            assertEquals("Stay", exported.getValue("Second").placeExpenses.single().category)
            assertEquals(1, exported.getValue("First").fuelExpenses.size)
            assertTrue(exported.getValue("Second").fuelExpenses.isEmpty())
        } finally {
            db.close()
        }
    }

    @Test
    fun placeTotalIncludesOnlySavedUndismissedFuelAndManualExpenses() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(), TripDatabase::class.java
        ).build()
        try {
            val dao = db.tripDao()
            val tripId = dao.insertTrip(Trip(name = "Ride"))
            val placeId = dao.insertStay(TripStay(tripId = tripId, place = "Goa", fromDate = "2030-01-01",
                toDate = "2030-01-03", isBooked = false, bookingUrl = "", mapUrl = "", notes = ""))
            assertEquals(0L, dao.observePlaceTotal(placeId).first())
            val manualId = dao.insertPlaceExpense(PlaceExpense(stayId = placeId, date = "2030-01-02",
                category = "Food", description = "", amountPaise = 25000))
            val fuelId = dao.insertFuelExpense(FuelExpense(tripId = tripId, stayId = placeId, date = "2030-01-02",
                amountPaise = 150000, needsReview = false, fingerprint = "saved"))
            dao.insertFuelExpense(FuelExpense(tripId = tripId, stayId = placeId, date = "2030-01-02",
                amountPaise = 300000, needsReview = true, fingerprint = "pending"))
            assertEquals(175000L, dao.observePlaceTotal(placeId).first())
            dao.deleteFuelExpense(fuelId)
            assertEquals(25000L, dao.observePlaceTotal(placeId).first())
            dao.deletePlaceExpense(manualId)
            assertEquals(0L, dao.observePlaceTotal(placeId).first())
        } finally {
            db.close()
        }
    }

    @Test
    fun placeExpensesAndFuelSurviveBackupAndRestore() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(), TripDatabase::class.java
        ).build()
        try {
            val dao = db.tripDao()
            val tripId = dao.insertTrip(Trip(name = "Ride"))
            val stayId = dao.insertStay(TripStay(tripId = tripId, place = "Goa", fromDate = "2030-01-01",
                toDate = "2030-01-03", isBooked = false, bookingUrl = "", mapUrl = "", notes = ""))
            dao.insertPlaceExpense(PlaceExpense(stayId = stayId, date = "2029-12-01", category = "Stay",
                description = "Advance", amountPaise = 125000))
            dao.insertFuelExpense(FuelExpense(tripId = tripId, stayId = stayId, date = "2030-01-02",
                amountPaise = 150000, needsReview = false, fingerprint = "fuel"))
            db.replaceTrips(TripBackup.decode(TripBackup.encode(db.exportTrips())))
            val restoredTrip = dao.getTrips().single()
            val restoredPlace = dao.getStays(restoredTrip.id).single()
            assertEquals(125000L, dao.getPlaceExpenses(restoredPlace.id).single().amountPaise)
            assertEquals(restoredPlace.id, dao.getFuelExpenses(restoredTrip.id).single().stayId)
            dao.deleteStay(restoredPlace.id)
            assertEquals(1, dao.observeFuelReview().first().size)
            assertTrue(dao.getPlaceExpenses(restoredPlace.id).isEmpty())
        } finally {
            db.close()
        }
    }

    @Test
    fun fuelMatchingAndReviewSurviveTripDeletion() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(), TripDatabase::class.java
        ).build()
        try {
            val dao = db.tripDao()
            val trip = dao.insertTrip(Trip(name = "Ride"))
            dao.insertStay(TripStay(tripId = trip, place = "Goa", fromDate = "2030-01-01",
                toDate = "2030-01-03", isBooked = false, bookingUrl = "", mapUrl = "", notes = ""))
            assertEquals(listOf(trip), dao.matchingTrips("2030-01-02"))
            assertTrue(dao.matchingTrips("2030-01-04").isEmpty())
            val expense = FuelExpense(tripId = trip, date = "2030-01-02", amountPaise = 150000, needsReview = false, fingerprint = "one")
            val expenseId = dao.insertFuelExpense(expense)
            assertEquals(-1L, dao.insertFuelExpense(expense.copy(tripId = null)))
            dao.deleteTrip(trip)
            assertEquals(null, dao.observeFuelReview().first().single().tripId)
            dao.deleteFuelExpense(expenseId)
            assertTrue(dao.observeFuelReview().first().isEmpty())
            assertEquals(-1L, dao.insertFuelExpense(expense.copy(tripId = null)))
        } finally {
            db.close()
        }
    }

    @Test
    fun failedReplacementDoesNotDeleteExistingTrips() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(), TripDatabase::class.java
        ).build()
        try {
            val dao = db.tripDao()
            val id = dao.insertTrip(Trip(name = "Original"))
            dao.insertStay(TripStay(tripId = id, place = "Place", fromDate = "2030-01-01",
                toDate = "2030-01-02", isBooked = false, bookingUrl = "", mapUrl = "", notes = ""))
            db.openHelper.writableDatabase.execSQL("CREATE TRIGGER reject_import BEFORE INSERT ON trips BEGIN SELECT RAISE(ABORT, 'rejected'); END")
            try {
                db.replaceTrips(listOf(TripExport("Replacement", emptyList())))
                fail("Expected import failure")
            } catch (_: SQLException) {
                assertEquals("Original", dao.getTrips().single().name)
                assertEquals("Place", dao.getStays(id).single().place)
            }
        } finally {
            db.close()
        }
    }

    @Test
    fun savesAndSortsEntriesAndDeletesThemWithTheirTrip() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(), TripDatabase::class.java
        ).build()
        try {
            val dao = db.tripDao()
            val tripId = dao.insertTrip(Trip(name = "Holiday"))
            val late = TripStay(tripId = tripId, place = "Goa", fromDate = "2026-12-25",
                toDate = "2026-12-27", isBooked = true, bookingUrl = "https://example.com",
                mapUrl = "https://maps.google.com", notes = "Late check-in")
            val lateId = dao.insertStay(late)
            dao.insertStay(late.copy(place = "Pune", fromDate = "2026-12-23", toDate = "2026-12-24"))
            assertEquals(listOf("Pune", "Goa"), dao.observeStays(tripId).first().map { it.place })
            assertEquals(1, dao.updateStay(late.copy(id = lateId, isBooked = false)))
            assertEquals(false, dao.observeStays(tripId).first().last().isBooked)
            dao.deleteTrip(tripId)
            assertTrue(dao.observeStays(tripId).first().isEmpty())
        } finally {
            db.close()
        }
    }
}
