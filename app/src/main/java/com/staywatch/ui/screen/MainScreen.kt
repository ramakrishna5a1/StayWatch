package com.staywatch.ui.screen

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.ui.NavDisplay
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.rememberNavBackStack
import kotlinx.serialization.Serializable

@Serializable
sealed interface StayWatchRoute : NavKey

@Serializable
data object DashboardRoute : StayWatchRoute

@Serializable
data class AddHotelRoute(val hotelId: Long? = null) : StayWatchRoute

@Serializable
data class DetailsRoute(val hotelId: Long) : StayWatchRoute

@Serializable
data object AlertsRoute : StayWatchRoute

@Serializable
data object SettingsRoute : StayWatchRoute

@Serializable
data object TripsRoute : StayWatchRoute

@Composable
fun MainScreen(initialHotelId: Long? = null, openTrips: Boolean = false) {
    val initialRoutes = remember(initialHotelId, openTrips) {
        if (initialHotelId != null) {
            listOf(DashboardRoute, DetailsRoute(initialHotelId))
        } else if (openTrips) {
            listOf(DashboardRoute, TripsRoute)
        } else {
            listOf(DashboardRoute)
        }
    }
    val backStack = rememberNavBackStack(*initialRoutes.toTypedArray())

    NavDisplay(
        backStack = backStack,
        entryProvider = { key ->
            NavEntry(key) { route ->
                when (route) {
                    is DashboardRoute -> {
                        DashboardScreen(
                            onNavigateToAddHotel = { backStack.add(AddHotelRoute()) },
                            onNavigateToDetails = { hotelId -> backStack.add(DetailsRoute(hotelId)) },
                            onNavigateToAlerts = { backStack.add(AlertsRoute) },
                            onNavigateToSettings = { backStack.add(SettingsRoute) },
                            onNavigateToTrips = { backStack.add(TripsRoute) }
                        )
                    }
                    is AddHotelRoute -> {
                        AddHotelScreen(
                            onNavigateBack = { backStack.removeLastOrNull() }
                        )
                    }
                    is DetailsRoute -> {
                        DetailsScreen(
                            hotelId = route.hotelId,
                            onNavigateBack = { backStack.removeLastOrNull() }
                        )
                    }
                    is AlertsRoute -> {
                        AlertsScreen(
                            onNavigateBack = { backStack.removeLastOrNull() }
                        )
                    }
                    is SettingsRoute -> {
                        SettingsScreen(
                            onNavigateBack = { backStack.removeLastOrNull() }
                        )
                    }
                    is TripsRoute -> {
                        TripsScreen(onNavigateBack = { backStack.removeLastOrNull() })
                    }
                }
            }
        }
    )
}
