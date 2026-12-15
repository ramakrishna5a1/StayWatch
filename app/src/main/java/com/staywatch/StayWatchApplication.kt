package com.staywatch

import android.app.Application
import android.content.Context
import android.util.Log
import android.widget.Toast
import com.staywatch.data.local.StayWatchDatabase
import com.staywatch.data.local.TripDatabase
import com.staywatch.worker.PriceCheckScheduler
import com.staywatch.worker.TripReminderScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.ExecutionException

internal fun deleteLegacyRideData(context: Context, databaseName: String = "rides_database"): Boolean {
    val databasePath = context.getDatabasePath(databaseName)
    if (listOf("", "-wal", "-shm", "-journal").none { suffix ->
            java.io.File(databasePath.path + suffix).exists()
        }) return true

    context.deleteDatabase(databaseName)
    return listOf("", "-wal", "-shm", "-journal").none { suffix ->
        java.io.File(databasePath.path + suffix).exists()
    }
}

class StayWatchApplication : Application() {
    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        
        // Initialize notification channel
        com.staywatch.util.NotificationHelper.createNotificationChannel(this)

        applicationScope.launch {
            if (!deleteLegacyRideData(applicationContext)) {
                Log.e("StayWatch", "Could not delete old ride data; will retry on next startup.")
                withContext(Dispatchers.Main) {
                    Toast.makeText(
                        applicationContext,
                        "Could not delete old ride data. Restart the app to retry.",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
            PriceCheckScheduler.cancelLegacySchedule(applicationContext)
            val database = StayWatchDatabase.getDatabase(applicationContext)
            database.hotelDao().getAllHotels().forEach { hotel ->
                PriceCheckScheduler.cancelHotel(applicationContext, hotel.id)
            }
        }
        applicationScope.launch {
            try {
                TripDatabase.getDatabase(applicationContext).tripDao().getAllStays().forEach { stay ->
                    TripReminderScheduler.update(applicationContext, stay)
                }
            } catch (error: ExecutionException) {
                Log.e("StayWatch", "Could not schedule trip reminders.", error)
                withContext(Dispatchers.Main) {
                    Toast.makeText(applicationContext, "Could not schedule trip reminders. Restart the app to retry.", Toast.LENGTH_LONG).show()
                }
            } catch (error: android.database.SQLException) {
                Log.e("StayWatch", "Could not load trip reminders.", error)
                withContext(Dispatchers.Main) {
                    Toast.makeText(applicationContext, "Could not load trip reminders.", Toast.LENGTH_LONG).show()
                }
            }
        }
    }
}
