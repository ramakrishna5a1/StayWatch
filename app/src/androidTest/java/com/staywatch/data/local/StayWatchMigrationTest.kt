package com.staywatch.data.local

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class StayWatchMigrationTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val name = "migration-test"

    @After
    fun cleanup() {
        context.deleteDatabase(name)
    }

    @Test
    fun migrationPreservesHotelLinksAndRelatedData() {
        context.deleteDatabase(name)
        context.openOrCreateDatabase(name, Context.MODE_PRIVATE, null).use { db ->
            db.execSQL("""CREATE TABLE tracked_hotels (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, bookingUrl TEXT NOT NULL, hotelName TEXT NOT NULL, location TEXT NOT NULL, checkInDate TEXT NOT NULL, checkOutDate TEXT NOT NULL, guests INTEGER NOT NULL, roomPreference TEXT NOT NULL, targetPrice REAL NOT NULL, currentPrice REAL NOT NULL, currency TEXT NOT NULL, isAvailable INTEGER NOT NULL, lastCheckedTime INTEGER NOT NULL, monitoringFrequencyMinutes INTEGER NOT NULL)""")
            db.execSQL("""CREATE TABLE price_history (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, hotelId INTEGER NOT NULL, price REAL NOT NULL, isAvailable INTEGER NOT NULL, timestamp INTEGER NOT NULL, FOREIGN KEY(hotelId) REFERENCES tracked_hotels(id) ON UPDATE NO ACTION ON DELETE CASCADE)""")
            db.execSQL("CREATE INDEX index_price_history_hotelId ON price_history (hotelId)")
            db.execSQL("""CREATE TABLE price_alerts (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, hotelId INTEGER NOT NULL, message TEXT NOT NULL, timestamp INTEGER NOT NULL, isRead INTEGER NOT NULL, FOREIGN KEY(hotelId) REFERENCES tracked_hotels(id) ON UPDATE NO ACTION ON DELETE CASCADE)""")
            db.execSQL("CREATE INDEX index_price_alerts_hotelId ON price_alerts (hotelId)")
            db.execSQL("""CREATE TABLE monitoring_settings (id INTEGER NOT NULL PRIMARY KEY, notificationEnabled INTEGER NOT NULL, currency TEXT NOT NULL, defaultFrequencyMinutes INTEGER NOT NULL, priceDropThresholdPercent REAL NOT NULL, darkMode INTEGER NOT NULL)""")
            db.execSQL("""INSERT INTO tracked_hotels VALUES (42, 'https://example.com/old', 'Hotel', 'City', '2030-01-01', '2030-01-02', 2, 'Private Room', 100, 120, 'INR', 1, 123, 60)""")
            db.execSQL("INSERT INTO price_history VALUES (7, 42, 120, 1, 123)")
            db.execSQL("INSERT INTO price_alerts VALUES (8, 42, 'Alert', 123, 0)")
            db.execSQL("INSERT INTO monitoring_settings VALUES (1, 1, 'INR', 60, 10, 0)")
            db.version = 1
        }

        val database = Room.databaseBuilder(context, StayWatchDatabase::class.java, name)
            .addMigrations(StayWatchDatabase.MIGRATION_1_2, StayWatchDatabase.MIGRATION_2_3)
            .allowMainThreadQueries()
            .build()
        try {
            val db = database.openHelper.writableDatabase
            db.query("SELECT bookingUrl, otherUrl, hotelName, bookingComUrl, oyoUrl, makeMyTripUrl, agodaUrl, goibiboUrl FROM tracked_hotels WHERE id = 42").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("https://example.com/old", cursor.getString(0))
                assertEquals(cursor.getString(0), cursor.getString(1))
                assertEquals("Hotel", cursor.getString(2))
                for (i in 3..7) assertEquals("", cursor.getString(i))
            }
            listOf("price_history", "price_alerts", "monitoring_settings").forEach { table ->
                db.query("SELECT COUNT(*) FROM $table").use { cursor ->
                    assertTrue(cursor.moveToFirst())
                    assertEquals(1, cursor.getInt(0))
                }
            }
            listOf(
                "SELECT isVerifiedPrice FROM tracked_hotels WHERE id = 42",
                "SELECT isVerified FROM price_history WHERE id = 7",
                "SELECT isVerified FROM price_alerts WHERE id = 8"
            ).forEach { query ->
                db.query(query).use { cursor ->
                    assertTrue(cursor.moveToFirst())
                    assertEquals(0, cursor.getInt(0))
                }
            }
            assertTrue(runBlocking { database.priceHistoryDao().getHistoryForHotel(42) }.isEmpty())
            assertTrue(runBlocking { database.priceAlertDao().getAlertsForHotelSync(42) }.isEmpty())
            db.execSQL("INSERT INTO price_history (hotelId, price, isAvailable, timestamp, isVerified) VALUES (42, 99, 1, 124, 1)")
            db.execSQL("INSERT INTO price_alerts (hotelId, message, timestamp, isRead, isVerified) VALUES (42, 'Verified', 124, 0, 1)")
            assertEquals(1, runBlocking { database.priceHistoryDao().getHistoryForHotel(42) }.size)
            assertEquals("Verified", runBlocking { database.priceAlertDao().getAlertsForHotelSync(42) }.single().message)
        } finally {
            database.close()
        }
    }
}
