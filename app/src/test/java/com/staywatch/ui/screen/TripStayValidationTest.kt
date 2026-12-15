package com.staywatch.ui.screen

import com.staywatch.util.validateTripStay
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class TripStayValidationTest {
    @Test
    fun acceptsSameDayAndOptionalLinks() {
        assertNull(validateTripStay("Lonavala", "2026-12-23", "2026-12-23", "", ""))
        assertNull(validateTripStay("Lonavala", "2026-12-23", "2026-12-25", "https://example.com", "https://maps.google.com/?q=test"))
    }

    @Test
    fun rejectsInvalidDatesAndLinks() {
        assertNotNull(validateTripStay("", "2026-12-23", "2026-12-25", "", ""))
        assertNotNull(validateTripStay("Place", "2026-02-30", "2026-03-01", "", ""))
        assertNotNull(validateTripStay("Place", "2026-12-25", "2026-12-23", "", ""))
        assertNotNull(validateTripStay("Place", "2026-12-23", "2026-12-25", "javascript:alert(1)", ""))
        assertNotNull(validateTripStay("Place", "2026-12-23", "2026-12-25", "", "not a link"))
    }
}
