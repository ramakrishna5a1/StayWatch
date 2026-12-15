package com.example.myapplication

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import com.staywatch.data.local.StayWatchDatabase
import com.staywatch.data.repository.SettingsRepository
import com.staywatch.ui.screen.MainScreen
import com.staywatch.ui.theme.StayWatchTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val hotelIdFromIntent = intent?.getLongExtra("hotel_id", -1L)?.takeIf { it != -1L }
        setContent {
            val context = LocalContext.current
            val database = StayWatchDatabase.getDatabase(context)
            val settingsRepo = SettingsRepository(database.monitoringSettingsDao())
            val settings by settingsRepo.settings.collectAsState(initial = null)
            val darkTheme = settings?.darkMode ?: isSystemInDarkTheme()

            StayWatchTheme(darkTheme = darkTheme) {
                MainScreen(initialHotelId = hotelIdFromIntent, openTrips = intent?.getBooleanExtra("open_trips", false) == true)
            }
        }
    }
}
