package com.staywatch.ride

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.PackageManager
import android.location.LocationManager
import android.os.Build
import android.os.IBinder
import android.os.Looper
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.staywatch.data.local.RideDatabase
import com.staywatch.data.local.RidePoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class RideTrackingService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val locationClient by lazy { LocationServices.getFusedLocationProviderClient(this) }
    private var rideId: Long? = null
    private val callback = object : LocationCallback() {
        override fun onLocationResult(result: LocationResult) {
            val id = rideId ?: return
            for (location in result.locations) {
                scope.launch(Dispatchers.IO) {
                    try {
                        RideDatabase.getDatabase(applicationContext).rideDao().addPoint(
                            RidePoint(rideId = id, latitude = location.latitude, longitude = location.longitude, timestamp = location.time)
                        )
                    } catch (error: android.database.SQLException) {
                        fail("Could not save the route. Recording stopped.")
                    }
                }
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }
        if (rideId != null) return START_NOT_STICKY
        val id = intent?.getLongExtra(EXTRA_RIDE_ID, -1) ?: -1
        if (id <= 0) {
            fail("Could not start recording: no ride selected.")
            return START_NOT_STICKY
        }
        createChannel()
        try {
            startForeground(NOTIFICATION_ID, notification())
        } catch (_: SecurityException) {
            fail("Android did not allow location recording. Check location permission and try again.")
            return START_NOT_STICKY
        } catch (_: IllegalStateException) {
            fail("Android could not start location recording. Open StayWatch and try again.")
            return START_NOT_STICKY
        }
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            fail("Precise location permission is required to record a ride.")
            return START_NOT_STICKY
        }
        val locationManager = getSystemService(LocationManager::class.java)
        if (!locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER) &&
            !locationManager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)
        ) {
            fail("Turn on device location before recording a ride.")
            return START_NOT_STICKY
        }
        rideId = id
        mutableState.value = TrackingState(id, starting = true)
        scope.launch {
            try {
                if (RideDatabase.getDatabase(applicationContext).rideDao().rideExists(id) == 0) {
                    fail("The selected ride no longer exists.")
                    return@launch
                }
            } catch (_: android.database.SQLException) {
                fail("Could not load the ride. Recording stopped.")
                return@launch
            }
            try {
                val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 30_000L)
                    .setMinUpdateDistanceMeters(20f)
                    .build()
                locationClient.requestLocationUpdates(request, callback, Looper.getMainLooper())
                    .addOnSuccessListener {
                        if (rideId == id) mutableState.value = TrackingState(id)
                    }
                    .addOnFailureListener {
                        if (rideId == id) fail("Location updates could not start: ${it.localizedMessage ?: "unknown error"}")
                    }
            } catch (_: SecurityException) {
                fail("Location permission is no longer available.")
            }
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        rideId = null
        locationClient.removeLocationUpdates(callback)
        mutableState.value = TrackingState(error = mutableState.value.error)
        scope.cancel()
        super.onDestroy()
    }

    private fun fail(message: String) {
        mutableState.value = TrackingState(error = message)
        stopSelf()
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            getSystemService(NotificationManager::class.java).createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "Ride recording", NotificationManager.IMPORTANCE_LOW)
            )
        }
    }

    private fun notification() = NotificationCompat.Builder(this, CHANNEL_ID)
        .setSmallIcon(android.R.drawable.ic_menu_mylocation)
        .setContentTitle("Recording your ride")
        .setContentText("Location is being saved on this device.")
        .setOngoing(true)
        .addAction(
            0, "Stop recording",
            PendingIntent.getService(
                this, 0, Intent(this, RideTrackingService::class.java).setAction(ACTION_STOP),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        )
        .build()

    companion object {
        const val EXTRA_RIDE_ID = "ride_id"
        private const val ACTION_STOP = "com.staywatch.ride.STOP"
        private const val CHANNEL_ID = "ride_recording"
        private const val NOTIFICATION_ID = 201
        private val mutableState = MutableStateFlow(TrackingState())
        val state = mutableState.asStateFlow()
    }
}

data class TrackingState(val rideId: Long? = null, val error: String? = null, val starting: Boolean = false)
