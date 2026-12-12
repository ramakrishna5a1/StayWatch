package com.staywatch.util

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

data class StayDateRange(
    val checkIn: String,
    val checkOut: String
)

fun defaultStayDates(): StayDateRange {
    val checkIn = Calendar.getInstance().apply {
        add(Calendar.DAY_OF_YEAR, 30)
    }
    val checkOut = (checkIn.clone() as Calendar).apply {
        add(Calendar.DAY_OF_YEAR, 2)
    }
    val format = SimpleDateFormat("yyyy-MM-dd", Locale.ROOT)
    return StayDateRange(
        checkIn = format.format(checkIn.time),
        checkOut = format.format(checkOut.time)
    )
}
