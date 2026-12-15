package com.staywatch.fuel

import org.junit.Assert.*
import org.junit.Test

class FuelMessageParserTest {
    @Test fun recognizesFuelAndOtherPayments() {
        assertEquals(FuelCandidate(150050, true), FuelMessageParser.parse("INR 1,500.50 spent at Indian Oil. Available balance INR 20,000"))
        assertEquals(FuelCandidate(120001, false), FuelMessageParser.parse("Rs. 1200.01 debited for purchase"))
    }

    @Test fun rejectsOtpAndAmbiguousOrSmallAmounts() {
        assertNull(FuelMessageParser.parse("OTP 123456 for INR 2000 payment at petrol station"))
        assertNull(FuelMessageParser.parse("INR 1200 spent at petrol"))
        assertNull(FuelMessageParser.parse("INR 2000 credited"))
        assertNull(FuelMessageParser.parse("INR 2000 spent, INR 5000 paid"))
    }

    @Test fun rejectsIncompleteOrMalformedTransactions() {
        assertNull(FuelMessageParser.parse("INR 2500 payment at petrol station failed"))
        assertNull(FuelMessageParser.parse("INR 2500 debited then credited back"))
        assertNull(FuelMessageParser.parse("Authentication code for INR 2500 payment at petrol station"))
        assertNull(FuelMessageParser.parse("INR 1,200.999 spent at petrol"))
        assertNull(FuelMessageParser.parse("INR 1,,500 spent at petrol"))
        assertNull(FuelMessageParser.parse("-INR 1500 spent at petrol"))
    }

    @Test fun acceptsCommonNumberFormatsAndCreditCardDebits() {
        assertEquals(FuelCandidate(150000, true), FuelMessageParser.parse("INR 1,500. spent at petrol using credit card"))
        assertEquals(FuelCandidate(123456700, false), FuelMessageParser.parse("INR 12,34,567 paid"))
        assertEquals(FuelCandidate(123456700, false), FuelMessageParser.parse("INR 1,234,567 paid"))
    }
}
