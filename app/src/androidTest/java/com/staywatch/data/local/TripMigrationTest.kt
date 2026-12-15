package com.staywatch.data.local

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.flow.first
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TripMigrationTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val name = "trip-migration-test"

    @After
    fun cleanup() { context.deleteDatabase(name) }

    @Test
    fun migrationRetainsExistingStays() {
        context.deleteDatabase(name)
        context.openOrCreateDatabase(name, Context.MODE_PRIVATE, null).use { db ->
            db.execSQL("CREATE TABLE trips (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, name TEXT NOT NULL)")
            db.execSQL("""CREATE TABLE trip_stays (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, tripId INTEGER NOT NULL, place TEXT NOT NULL, fromDate TEXT NOT NULL, toDate TEXT NOT NULL, isBooked INTEGER NOT NULL, bookingUrl TEXT NOT NULL, mapUrl TEXT NOT NULL, notes TEXT NOT NULL, FOREIGN KEY(tripId) REFERENCES trips(id) ON UPDATE NO ACTION ON DELETE CASCADE)""")
            db.execSQL("CREATE INDEX index_trip_stays_tripId ON trip_stays (tripId)")
            db.execSQL("INSERT INTO trips VALUES (1, 'Trip')")
            db.execSQL("INSERT INTO trip_stays VALUES (1, 1, 'Goa', '2030-01-01', '2030-01-02', 0, '', '', 'Note')")
            db.version = 1
        }
        val db = Room.databaseBuilder(context, TripDatabase::class.java, name)
            .addMigrations(TripDatabase.MIGRATION_1_2, TripDatabase.MIGRATION_2_3, TripDatabase.MIGRATION_3_4, TripDatabase.MIGRATION_4_5).build()
        try {
            val stay = runBlocking { db.tripDao().getStays(1).single() }
            assertEquals("Goa", stay.place)
            assertEquals("Note", stay.notes)
            assertEquals("", stay.confirmationNumber)
            assertEquals(1, stay.reminderDays)
            assertTrue(stay.reminderEnabled)
            assertEquals(starterChecklist, runBlocking { db.tripDao().observeChecklist(1).first() }.map { it.title })
        } finally {
            db.close()
        }
    }

    @Test
    fun migrationMatchesFuelOnlyWhenPlaceIsUnambiguous() {
        context.deleteDatabase(name)
        context.openOrCreateDatabase(name, Context.MODE_PRIVATE, null).use { db ->
            db.execSQL("CREATE TABLE trips (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, name TEXT NOT NULL)")
            db.execSQL("""CREATE TABLE trip_stays (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, tripId INTEGER NOT NULL, place TEXT NOT NULL, fromDate TEXT NOT NULL, toDate TEXT NOT NULL, isBooked INTEGER NOT NULL, bookingUrl TEXT NOT NULL, mapUrl TEXT NOT NULL, notes TEXT NOT NULL, confirmationNumber TEXT NOT NULL DEFAULT '', checkInTime TEXT NOT NULL DEFAULT '', reminderDays INTEGER NOT NULL DEFAULT 1, reminderEnabled INTEGER NOT NULL DEFAULT 1, FOREIGN KEY(tripId) REFERENCES trips(id) ON UPDATE NO ACTION ON DELETE CASCADE)""")
            db.execSQL("CREATE INDEX index_trip_stays_tripId ON trip_stays (tripId)")
            db.execSQL("""CREATE TABLE fuel_expenses (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, tripId INTEGER, date TEXT NOT NULL, amountPaise INTEGER NOT NULL, needsReview INTEGER NOT NULL, fingerprint TEXT, dismissed INTEGER NOT NULL DEFAULT 0, FOREIGN KEY(tripId) REFERENCES trips(id) ON UPDATE NO ACTION ON DELETE SET NULL)""")
            db.execSQL("CREATE INDEX index_fuel_expenses_tripId ON fuel_expenses (tripId)")
            db.execSQL("CREATE UNIQUE INDEX index_fuel_expenses_fingerprint ON fuel_expenses (fingerprint)")
            db.execSQL("INSERT INTO trips VALUES (1, 'Trip')")
            db.execSQL("INSERT INTO trip_stays VALUES (1, 1, 'Goa', '2030-01-01', '2030-01-03', 0, '', '', '', '', '', 1, 1)")
            db.execSQL("INSERT INTO trip_stays VALUES (2, 1, 'Pune', '2030-01-03', '2030-01-05', 0, '', '', '', '', '', 1, 1)")
            db.execSQL("INSERT INTO fuel_expenses VALUES (1, 1, '2030-01-02', 150000, 0, 'a', 0)")
            db.execSQL("INSERT INTO fuel_expenses VALUES (2, 1, '2030-01-03', 160000, 0, 'b', 0)")
            db.version = 3
        }
        val db = Room.databaseBuilder(context, TripDatabase::class.java, name)
            .addMigrations(TripDatabase.MIGRATION_3_4, TripDatabase.MIGRATION_4_5).build()
        try {
            val expenses = runBlocking { db.tripDao().getFuelExpenses(1) }
            assertEquals(1L, expenses[0].stayId)
            assertEquals(null, expenses[1].stayId)
        } finally {
            db.close()
        }
    }
}
