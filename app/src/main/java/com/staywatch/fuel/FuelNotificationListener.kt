package com.staywatch.fuel

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.provider.Telephony
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.room.withTransaction
import com.example.myapplication.MainActivity
import com.staywatch.data.local.FuelExpense
import com.staywatch.data.local.TripDatabase
import com.staywatch.util.NotificationHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class FuelNotificationListener : NotificationListenerService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        if (sbn.packageName != Telephony.Sms.getDefaultSmsPackage(this)) return
        if (sbn.notification.flags and Notification.FLAG_GROUP_SUMMARY != 0) return
        val extras = sbn.notification.extras
        @Suppress("DEPRECATION")
        val latest = extras.getParcelableArray(Notification.EXTRA_MESSAGES)?.let {
            Notification.MessagingStyle.Message.getMessagesFromBundleArray(it).lastOrNull()
        }
        @Suppress("DEPRECATION")
        val sender = latest?.sender?.toString()?.takeIf { it.isNotBlank() }
            ?: extras.getCharSequence(Notification.EXTRA_TITLE)?.toString() ?: return
        if (!sender.contains("hdfc", ignoreCase = true)) return
        val text = latest?.text?.toString()
            ?: extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()
            ?: extras.getCharSequence(Notification.EXTRA_TEXT)?.toString() ?: return
        if (latest == null && '\n' in text) return
        val candidate = FuelMessageParser.parse(text) ?: return
        val date = SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).format(Date(sbn.postTime))
        val fingerprint = MessageDigest.getInstance("SHA-256")
            .digest("$date\u0000$sender\u0000$text".toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
        scope.launch {
            try {
                val db = TripDatabase.getDatabase(applicationContext)
                val id = db.withTransaction {
                    val dao = db.tripDao()
                    val places = dao.matchingPlaces(date)
                    val place = places.singleOrNull()
                    val tripId = places.map { it.tripId }.distinct().singleOrNull()
                    dao.insertFuelExpense(FuelExpense(
                        tripId = tripId, stayId = place?.id, date = date, amountPaise = candidate.amountPaise,
                        needsReview = !candidate.fuelKeyword || place == null, fingerprint = fingerprint
                    ))
                }
                if (id != -1L) notifyResult(candidate.fuelKeyword)
            } catch (error: android.database.SQLException) {
                Log.e("FuelTracking", "Could not save detected transaction.", error)
                notifyResult(false, failed = true)
            }
        }
    }

    private fun notifyResult(fuelKeyword: Boolean, failed: Boolean = false) {
        if (!NotificationHelper.hasNotificationPermission(this) ||
            !NotificationManagerCompat.from(this).areNotificationsEnabled()) {
            Log.w("FuelTracking", "Fuel tracking notification unavailable.")
            return
        }
        val manager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            manager.createNotificationChannel(NotificationChannel("fuel_expenses", "Fuel expenses", NotificationManager.IMPORTANCE_DEFAULT))
        }
        val intent = Intent(this, MainActivity::class.java).putExtra("open_trips", true)
        val pending = PendingIntent.getActivity(this, 998, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val message = when {
            failed -> "Could not save a detected transaction."
            fuelKeyword -> "A possible fuel expense was recorded or needs place selection."
            else -> "A payment may be a fuel expense. Review it in Trips."
        }
        val notification = NotificationCompat.Builder(this, "fuel_expenses")
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("Fuel expense")
            .setContentText(message)
            .setContentIntent(pending)
            .setAutoCancel(true)
            .build()
        try {
            NotificationManagerCompat.from(this).notify("fuel", 1, notification)
        } catch (_: SecurityException) {
            Log.w("FuelTracking", "Fuel notification permission revoked.")
        }
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }
}
