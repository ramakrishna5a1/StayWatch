package com.staywatch.util

import org.junit.Assert.*
import org.junit.Test

class PlaceExpenseValidationTest {
    @Test fun validatesAmountsWithoutFloatingPointRounding() {
        assertEquals(120001L, parseExpenseAmount("1200.01"))
        assertEquals(1L, parseExpenseAmount("0.01"))
        assertNull(parseExpenseAmount("0"))
        assertNull(parseExpenseAmount("1.234"))
        assertNull(parseExpenseAmount("-5"))
        assertNull(parseExpenseAmount("1000000000.01"))
    }

    @Test fun validatesExpenseDetails() {
        assertNull(validatePlaceExpense("2030-01-02", "Food", "Lunch", 100))
        assertNotNull(validatePlaceExpense("2030-02-30", "Food", "", 100))
        assertNotNull(validatePlaceExpense("2030-01-02", " ", "", 100))
    }
}
