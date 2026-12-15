package com.staywatch.worker

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.example.myapplication.MainActivity
import com.staywatch.data.local.TripDatabase
import com.staywatch.data.local.TripStay
import com.staywatch.util.NotificationHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.concurrent.TimeUnit

object TripReminderScheduler {
    private const val PREFIX = "trip-stay-reminder-"
    private val mutex = Mutex()

    fun reminderTime(stay: TripStay): Long {
        val date = SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).apply { isLenient = false }.parse(stay.fromDate)
            ?: throw IllegalArgumentException("Invalid stay date.")
        return Calendar.getInstance().apply {
            time = date
            set(Calendar.HOUR_OF_DAY, 9)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            add(Calendar.DAY_OF_YEAR, -stay.reminderDays)
        }.timeInMillis
    }

    suspend fun update(context: Context, stay: TripStay) = withContext(Dispatchers.IO) {
        mutex.withLock {
            val manager = WorkManager.getInstance(context)
            val name = "$PREFIX${stay.id}"
            val current = TripDatabase.getDatabase(context).tripDao().getStay(stay.id)
            val time = current?.let { reminderTime(it) }
            val operation = if (current == null || !current.reminderEnabled || current.isBooked ||
                time == null || time <= System.currentTimeMillis()
            ) {
                manager.cancelUniqueWork(name)
            } else {
                val request = OneTimeWorkRequestBuilder<TripReminderWorker>()
                    .setInputData(workDataOf("stayId" to current.id, "fromDate" to current.fromDate, "reminderDays" to current.reminderDays))
                    .setInitialDelay((time - System.currentTimeMillis()).coerceAtLeast(0), TimeUnit.MILLISECONDS)
                    .build()
                manager.enqueueUniqueWork(name, ExistingWorkPolicy.REPLACE, request)
            }
            operation.result.get()
        }
        Unit
    }

    suspend fun cancel(context: Context, id: Long) = withContext(Dispatchers.IO) {
        mutex.withLock {
            WorkManager.getInstance(context).cancelUniqueWork("$PREFIX$id").result.get()
        }
        Unit
    }
}

class TripReminderWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val id = inputData.getLong("stayId", -1)
        val stay = try {
            TripDatabase.getDatabase(applicationContext).tripDao().getStay(id)
        } catch (error: android.database.SQLException) {
            Log.e("TripReminder", "Could not read the trip reminder; retrying.", error)
            return Result.retry()
        } ?: return Result.success()
        if (stay.isBooked || !stay.reminderEnabled ||
            stay.fromDate != inputData.getString("fromDate") ||
            stay.reminderDays != inputData.getInt("reminderDays", -1)
        ) return Result.success()
        val today = SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).format(java.util.Date())
        if (stay.fromDate < today) return Result.success()
        if (!NotificationHelper.hasNotificationPermission(applicationContext) ||
            !NotificationManagerCompat.from(applicationContext).areNotificationsEnabled()
        ) {
            Log.w("TripReminder", "Trip reminder could not be shown: notifications are disabled.")
            return Result.failure()
        }
        val manager = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            manager.createNotificationChannel(
                NotificationChannel("trip_reminders", "Trip booking reminders", NotificationManager.IMPORTANCE_DEFAULT)
            )
        }
        val intent = Intent(applicationContext, MainActivity::class.java)
        val pending = PendingIntent.getActivity(applicationContext, 0, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val notification = NotificationCompat.Builder(applicationContext, "trip_reminders")
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("Stay not booked")
            .setContentText("${stay.place}: ${stay.fromDate}")
            .setContentIntent(pending)
            .setAutoCancel(true)
            .build()
        try {
            NotificationManagerCompat.from(applicationContext).notify("trip-stay-$id", 1, notification)
        } catch (_: SecurityException) {
            Log.w("TripReminder", "Trip reminder could not be shown: notification permission was revoked.")
            return Result.failure()
        }
        return Result.success()
    }
}
