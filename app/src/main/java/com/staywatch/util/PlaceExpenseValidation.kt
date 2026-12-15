package com.staywatch.util

import java.math.BigDecimal
import java.text.ParsePosition
import java.text.SimpleDateFormat
import java.util.Locale

fun parseExpenseAmount(input: String): Long? {
    val value = input.trim()
    if (!Regex("""\d{1,10}(?:\.\d{1,2})?""").matches(value)) return null
    val paise = try { BigDecimal(value).movePointRight(2).longValueExact() }
    catch (_: ArithmeticException) { return null }
    return paise.takeIf { it in 1..100_000_000_000L }
}

fun validatePlaceExpense(date: String, category: String, description: String, amountPaise: Long): String? {
    val format = SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).apply { isLenient = false }
    val pos = ParsePosition(0)
    if (!Regex("""\d{4}-\d{2}-\d{2}""").matches(date) ||
        format.parse(date, pos) == null || pos.index != date.length) return "Enter a valid date."
    if (category.isBlank() || category.length > 80) return "Enter a category (up to 80 characters)."
    if (description.length > 500) return "Notes must be 500 characters or less."
    if (amountPaise !in 1..100_000_000_000L) return "Enter an amount above zero, up to ₹1,000,000,000."
    return null
}
