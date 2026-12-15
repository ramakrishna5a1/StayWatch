package com.staywatch.worker

import com.staywatch.data.local.TripStay
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class TripReminderSchedulerTest {
    @Test
    fun reminderUsesLocalNineAmAndSelectedDaysBefore() {
        val original = TimeZone.getDefault()
        try {
            TimeZone.setDefault(TimeZone.getTimeZone("Asia/Kolkata"))
            val stay = TripStay(tripId = 1, place = "Goa", fromDate = "2030-01-03", toDate = "2030-01-04",
                isBooked = false, bookingUrl = "", mapUrl = "", notes = "", reminderDays = 3)
            val actual = Calendar.getInstance().apply { timeInMillis = TripReminderScheduler.reminderTime(stay) }
            assertEquals(2029, actual.get(Calendar.YEAR))
            assertEquals(Calendar.DECEMBER, actual.get(Calendar.MONTH))
            assertEquals(31, actual.get(Calendar.DAY_OF_MONTH))
            assertEquals(9, actual.get(Calendar.HOUR_OF_DAY))
        } finally {
            TimeZone.setDefault(original)
        }
    }
}
