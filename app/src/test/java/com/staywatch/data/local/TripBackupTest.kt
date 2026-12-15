package com.staywatch.data.local

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class TripBackupTest {
    private val stay = TripStay(
        id = 42, tripId = 12, place = "Goa", fromDate = "2030-01-01", toDate = "2030-01-03",
        isBooked = true, bookingUrl = "https://example.com/booking", mapUrl = "https://maps.google.com",
        notes = "Near beach", confirmationNumber = "123", checkInTime = "14:30",
        reminderEnabled = true, reminderDays = 3
    )

    @Test
    fun roundTripPreservesDetailsWithoutDatabaseIds() {
        val expense = FuelExpense(tripId = 12, stayId = 42, date = "2030-01-02", amountPaise = 150050, needsReview = false, fingerprint = "private")
        val placeExpense = PlaceExpense(stayId = 42, date = "2029-12-01", amountPaise = 30000, category = "Food", description = "Lunch")
        val checklist = ChecklistItem(tripId = 12, title = "Documents", isChecked = true)
        val data = TripBackup.decode(TripBackup.encode(listOf(TripExport("Holiday", listOf(stay), listOf(expense), listOf(placeExpense), listOf(checklist)))))
        assertEquals("Holiday", data.single().name)
        assertEquals(stay.copy(id = -1, tripId = 0), data.single().stays.single())
        assertEquals(expense.copy(tripId = null, stayId = -1, fingerprint = null), data.single().fuelExpenses.single())
        assertEquals(placeExpense.copy(stayId = -1), data.single().placeExpenses.single())
        assertEquals(checklist.copy(tripId = 0), data.single().checklist.single())
    }

    @Test
    fun readsOlderBackupsWithoutFuelExpenses() {
        val json = TripBackup.encode(listOf(TripExport("Holiday", listOf(stay))))
            .replace("\"version\":4", "\"version\":1")
            .replace(",\"fuelExpenses\":[]", "")
            .replace(",\"placeExpenses\":[]", "")
            .replace(",\"checklist\":[]", "")
        assertEquals(emptyList<FuelExpense>(), TripBackup.decode(json).single().fuelExpenses)
        assertEquals(starterChecklist, TripBackup.decode(json).single().checklist.map { it.title })
    }

    @Test
    fun rejectsInvalidAndUnsupportedBackups() {
        val json = TripBackup.encode(listOf(TripExport("Holiday", listOf(stay))))
        assertThrows(IllegalArgumentException::class.java) {
            TripBackup.decode(json.replace("\"version\":4", "\"version\":5"))
        }
        assertThrows(IllegalArgumentException::class.java) {
            TripBackup.decode(json.replace("14:30", "25:90"))
        }
        assertThrows(IllegalArgumentException::class.java) {
            TripBackup.decode(json.replace("2030-01-03", "2029-01-03"))
        }
    }

    @Test
    fun oldFuelBackupsMatchOnlyAnUnambiguousPlace() {
        val expense = FuelExpense(tripId = 12, date = "2030-01-02", amountPaise = 150050, needsReview = false, fingerprint = null)
        val one = TripBackup.encode(listOf(TripExport("Holiday", listOf(stay), listOf(expense))))
            .replace("\"version\":4", "\"version\":2")
            .replace(",\"checklist\":[]", "")
        assertEquals(-1L, TripBackup.decode(one).single().fuelExpenses.single().stayId)
        val second = stay.copy(id = 43, place = "Pune")
        val overlapping = TripBackup.encode(listOf(TripExport("Holiday", listOf(stay, second), listOf(expense))))
            .replace("\"version\":4", "\"version\":2")
            .replace(",\"checklist\":[]", "")
        assertEquals(null, TripBackup.decode(overlapping).single().fuelExpenses.single().stayId)
    }

    @Test
    fun rejectsExpensesWithInvalidPlaceOrAmount() {
        val expense = PlaceExpense(stayId = 42, date = "2030-01-01", amountPaise = 5000, category = "Food", description = "")
        val json = TripBackup.encode(listOf(TripExport("Holiday", listOf(stay), placeExpenses = listOf(expense))))
        assertThrows(IllegalArgumentException::class.java) { TripBackup.decode(json.replace("\"placeIndex\":0", "\"placeIndex\":1")) }
        assertThrows(IllegalArgumentException::class.java) { TripBackup.decode(json.replace("\"amountPaise\":5000", "\"amountPaise\":0")) }
    }

    @Test
    fun rejectsDuplicateFieldsAndTrailingDocuments() {
        val json = TripBackup.encode(listOf(TripExport("Holiday", listOf(stay))))
        assertThrows(IllegalArgumentException::class.java) {
            TripBackup.decode(json.replace("\"name\":\"Holiday\"", "\"name\":\"Holiday\",\"name\":\"Other\""))
        }
        assertThrows(java.io.IOException::class.java) { TripBackup.decode("$json {}") }
    }

    @Test
    fun legacyMatchingHandlesLargeOverlappingAndUnsortedInput() {
        val places = (0 until 500).map { index ->
            val day = index % 20 + 1
            stay.copy(id = index + 1L, fromDate = "2030-01-%02d".format(day),
                toDate = "2030-01-%02d".format(day))
        }
        val fuel = (0 until 1000).map { index ->
            FuelExpense(tripId = 12, date = "2030-01-%02d".format(25 - index % 25),
                amountPaise = 150050, needsReview = false, fingerprint = null)
        }
        val json = TripBackup.encode(listOf(TripExport("Holiday", places.reversed(), fuel)))
            .replace("\"version\":4", "\"version\":2")
            .replace(",\"checklist\":[]", "")
        val restored = TripBackup.decode(json).single()
        restored.fuelExpenses.forEach { expense ->
            val expected = restored.stays.filter { expense.date >= it.fromDate && expense.date <= it.toDate }.singleOrNull()?.id
            assertEquals(expected, expense.stayId)
        }
    }

    @Test
    fun legacyMatchingIncludesBoundariesAndHandlesUnsortedDates() {
        val places = listOf(
            stay.copy(id = 1, fromDate = "2030-01-05", toDate = "2030-01-06"),
            stay.copy(id = 2, fromDate = "2030-01-01", toDate = "2030-01-03"),
            stay.copy(id = 3, fromDate = "2030-01-03", toDate = "2030-01-05")
        )
        val dates = listOf("2030-01-06", "2030-01-03", "2030-01-01", "2030-01-05", "2030-01-04", "2030-01-07")
        val fuel = dates.map { FuelExpense(tripId = 12, date = it, amountPaise = 150050, needsReview = false, fingerprint = null) }
        val json = TripBackup.encode(listOf(TripExport("Holiday", places, fuel)))
            .replace("\"version\":4", "\"version\":2")
            .replace(",\"checklist\":[]", "")
        assertEquals(listOf(-1L, null, -2L, null, -3L, null),
            TripBackup.decode(json).single().fuelExpenses.map { it.stayId })
    }

    @Test
    fun checklistBackupKeepsEmptyListsAndRejectsMissingOrInvalidItems() {
        val empty = TripBackup.encode(listOf(TripExport("Holiday", listOf(stay))))
        assertEquals(emptyList<ChecklistItem>(), TripBackup.decode(empty).single().checklist)
        assertThrows(IllegalArgumentException::class.java) {
            TripBackup.decode(empty.replace(",\"checklist\":[]", ""))
        }
        val withItem = TripBackup.encode(listOf(TripExport("Holiday", listOf(stay),
            checklist = listOf(ChecklistItem(tripId = 12, title = "Helmet")))))
        assertThrows(IllegalArgumentException::class.java) {
            TripBackup.decode(withItem.replace("\"Helmet\"", "\" \""))
        }
        assertThrows(IllegalArgumentException::class.java) {
            TripBackup.decode(withItem.replace("\"version\":4", "\"version\":3"))
        }
    }

    @Test
    fun versionThreeBackupsReceiveStarterChecklist() {
        val json = TripBackup.encode(listOf(TripExport("Holiday", listOf(stay))))
            .replace("\"version\":4", "\"version\":3")
            .replace(",\"checklist\":[]", "")
        assertEquals(starterChecklist, TripBackup.decode(json).single().checklist.map { it.title })
    }
}
