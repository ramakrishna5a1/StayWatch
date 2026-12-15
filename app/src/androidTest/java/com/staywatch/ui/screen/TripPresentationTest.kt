package com.staywatch.ui.screen

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.staywatch.data.local.TripStay
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import java.text.DateFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class TripPresentationTest {
    @get:Rule val composeRule = createComposeRule()

    @Test
    fun stayCardShowsStatusAndProvidesActions() {
        var edited = false
        val stay = TripStay(
            tripId = 1, place = "Lonavala", fromDate = "2030-01-01", toDate = "2030-01-02",
            isBooked = true, bookingUrl = "https://example.com", mapUrl = "", notes = ""
        )
        composeRule.setContent {
            MaterialTheme {
                TripStayCard(stay, onBooking = {}, onMap = {}, onEdit = { edited = true }, onDelete = {})
            }
        }
        composeRule.onNodeWithText("Lonavala").assertExists()
        composeRule.onNodeWithText("Stay booked").assertExists()
        composeRule.onNodeWithText("Open booking link").assertExists()
        composeRule.onNodeWithText("Edit").performClick()
        composeRule.runOnIdle { assertEquals(true, edited) }
    }

    @Test
    fun calendarExposesAndSelectsToday() {
        val now = Date()
        val today = SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).format(now)
        val label = DateFormat.getDateInstance(DateFormat.FULL).format(now)
        var selection: String? = null
        composeRule.setContent {
            val selected = androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<String?>(null) }
            MaterialTheme {
                TripCalendar(emptyList(), selected.value) {
                    selection = it
                    selected.value = it
                }
            }
        }
        composeRule.onNodeWithContentDescription(label).performClick().assertIsSelected()
        composeRule.runOnIdle { assertEquals(today, selection) }
    }
}
