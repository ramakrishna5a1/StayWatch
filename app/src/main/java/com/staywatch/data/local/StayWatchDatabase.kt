package com.staywatch.data.local

import android.content.Context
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
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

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
                            INSTANCE?.let { database ->
                                CoroutineScope(Dispatchers.IO).launch {
                                    populateDatabase(database)
                                }
                            }
                        }
                    })
                    .build()
                INSTANCE = instance
                instance
            }
        }

        private suspend fun populateDatabase(database: StayWatchDatabase) {
            val hotelDao = database.hotelDao()
            val priceHistoryDao = database.priceHistoryDao()
            val settingsDao = database.monitoringSettingsDao()

            // Prepopulate sample hotel as requested:
            // "The Hosteller Lonavala City Centre", Location: "Lonavala", Check-in: "2026-06-01", Check-out: "2026-06-03", Guests: 1, Room: "Mixed Dormitory", Target price: 700.0, Current price: 850.0, Currency: "INR", Available: true
            val currentTime = System.currentTimeMillis()
            val sampleHotel = TrackedHotelEntity(
                id = 1L,
                bookingUrl = "https://www.thehosteller.com/hostels/the-hosteller-lonavala-city-centre",
                hotelName = "The Hosteller Lonavala City Centre",
                location = "Lonavala",
                checkInDate = "2026-06-01",
                checkOutDate = "2026-06-03",
                guests = 1,
                roomPreference = "Mixed Dormitory",
                targetPrice = 700.0,
                currentPrice = 850.0,
                currency = "INR",
                isAvailable = true,
                lastCheckedTime = currentTime,
                monitoringFrequencyMinutes = 60
            )

            val hotelId = hotelDao.insertHotel(sampleHotel)

            // Initial price history entry
            priceHistoryDao.insertHistory(
                PriceHistoryEntity(
                    hotelId = hotelId,
                    price = 850.0,
                    isAvailable = true,
                    timestamp = currentTime
                )
            )

            // Default monitoring settings
            settingsDao.upsertSettings(
                MonitoringSettingsEntity(
                    id = 1,
                    notificationEnabled = true,
                    currency = "INR",
                    defaultFrequencyMinutes = 60,
                    priceDropThresholdPercent = 10.0,
                    darkMode = false
                )
            )
        }
    }
}
