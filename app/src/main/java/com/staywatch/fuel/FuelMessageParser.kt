package com.staywatch.fuel

import java.math.BigDecimal

internal data class FuelCandidate(val amountPaise: Long, val fuelKeyword: Boolean)

internal object FuelMessageParser {
    private val otp = Regex("""\b(otp|one[ -]time|verification code|authentication code|security code|passcode|password|pin)\b""", RegexOption.IGNORE_CASE)
    private val debit = Regex("""\b(debited|spent|paid|purchase|purchased|payment)\b""", RegexOption.IGNORE_CASE)
    private val incomplete = Regex("""\b(credited|reversed|refunded|declined|failed|unsuccessful|cancelled|canceled|pending|payment due|amount due)\b""", RegexOption.IGNORE_CASE)
    private val balance = Regex("""\b(?:available\s+)?(?:balance|bal)\b""", RegexOption.IGNORE_CASE)
    private val money = Regex("""(?:₹|\b(?:inr|rs)\.?)\s*((?:\d{1,3}(?:,\d{2})*,\d{3}|\d{1,3}(?:,\d{3})+|\d+)(?:\.\d{1,2})?)(?![\d,]|\.\d)""", RegexOption.IGNORE_CASE)
    private val fuel = Regex("""\b(fuel|petrol|diesel|gasoline|indian\s*oil|indianoil|bharat\s*petroleum|hindustan\s*petroleum|bpcl|hpcl|iocl)\b""", RegexOption.IGNORE_CASE)

    fun parse(text: String): FuelCandidate? {
        if (otp.containsMatchIn(text) || incomplete.containsMatchIn(text) || !debit.containsMatchIn(text)) return null
        val transaction = balance.find(text)?.let { text.substring(0, it.range.first) } ?: text
        val amounts = money.findAll(transaction).toList()
        if (amounts.size != 1) return null
        val match = amounts.single()
        if (transaction.substring(0, match.range.first).trimEnd().lastOrNull() in listOf('-', '−')) return null
        val value = match.groupValues[1].replace(",", "")
        val paise = try {
            BigDecimal(value).movePointRight(2).longValueExact()
        } catch (_: ArithmeticException) {
            return null
        } catch (_: NumberFormatException) {
            return null
        }
        if (paise <= 120_000L || paise > 100_000_000_000L) return null
        return FuelCandidate(paise, fuel.containsMatchIn(text))
    }
}
