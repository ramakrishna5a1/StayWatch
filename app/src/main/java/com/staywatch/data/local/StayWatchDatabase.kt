package com.staywatch.data.local

import android.content.Context
import android.content.ContentValues
import android.database.sqlite.SQLiteDatabase
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import com.staywatch.data.local.dao.HotelDao
import com.staywatch.data.local.dao.MonitoringSettingsDao
import com.staywatch.data.local.dao.PriceAlertDao
import com.staywatch.data.local.dao.PriceHistoryDao
import com.staywatch.data.local.entity.MonitoringSettingsEntity
import com.staywatch.data.local.entity.PriceAlertEntity
import com.staywatch.data.local.entity.PriceHistoryEntity
import com.staywatch.data.local.entity.TrackedHotelEntity
import com.staywatch.util.defaultStayDates

@Database(
    entities = [
        TrackedHotelEntity::class,
        PriceHistoryEntity::class,
        PriceAlertEntity::class,
        MonitoringSettingsEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class StayWatchDatabase : RoomDatabase() {

    abstract fun hotelDao(): HotelDao
    abstract fun priceHistoryDao(): PriceHistoryDao
    abstract fun priceAlertDao(): PriceAlertDao
    abstract fun monitoringSettingsDao(): MonitoringSettingsDao

    companion object {
        @Volatile
        private var INSTANCE: StayWatchDatabase? = null

        fun getDatabase(context: Context): StayWatchDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    StayWatchDatabase::class.java,
                    "staywatch_database"
                )
                    .addCallback(object : Callback() {
                        override fun onCreate(db: SupportSQLiteDatabase) {
                            super.onCreate(db)
                            populateDatabase(db)
                        }
                    })
                    .build()
                INSTANCE = instance
                instance
            }
        }

        private fun populateDatabase(db: SupportSQLiteDatabase) {
            val currentTime = System.currentTimeMillis()
            val dates = defaultStayDates()
            val hotelValues = ContentValues().apply {
                put("id", 1L)
                put("bookingUrl", "https://www.thehosteller.com/hostels/the-hosteller-lonavala-city-centre")
                put("hotelName", "The Hosteller Lonavala City Centre")
                put("location", "Lonavala")
                put("checkInDate", dates.checkIn)
                put("checkOutDate", dates.checkOut)
                put("guests", 1)
                put("roomPreference", "Mixed Dormitory")
                put("targetPrice", 700.0)
                put("currentPrice", 850.0)
                put("currency", "INR")
                put("isAvailable", true)
                put("lastCheckedTime", currentTime)
                put("monitoringFrequencyMinutes", 60)
            }
            val hotelId = db.insert("tracked_hotels", SQLiteDatabase.CONFLICT_IGNORE, hotelValues)

            val historyValues = ContentValues().apply {
                put("hotelId", hotelId)
                put("price", 850.0)
                put("isAvailable", true)
                put("timestamp", currentTime)
            }
            db.insert("price_history", SQLiteDatabase.CONFLICT_IGNORE, historyValues)

            val settingsValues = ContentValues().apply {
                put("id", 1)
                put("notificationEnabled", true)
                put("currency", "INR")
                put("defaultFrequencyMinutes", 60)
                put("priceDropThresholdPercent", 10.0)
                put("darkMode", false)
            }
            db.insert("monitoring_settings", SQLiteDatabase.CONFLICT_IGNORE, settingsValues)
        }
    }
}
