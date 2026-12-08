package com.personal.expensetracker.domain

import java.math.BigInteger
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Test

class SpendingTrendTest {
    private val zone = ZoneId.of("Asia/Kolkata")
    private val sunday = LocalDate.of(2024, 2, 25)

    private fun item(date: LocalDate, type: TransactionType = TransactionType.EXPENSE) =
        Transaction(amount = 100, description = "Test", method = PaymentMethod.UPI, type = type,
            timestamp = date.atTime(12, 0).atZone(zone).toInstant().toEpochMilli())

    @Test fun weeklyTrendFillsEmptyDaysInSundayOrder() {
        val records = listOf(item(sunday), item(sunday.minusDays(1)), item(sunday.plusDays(6)),
            item(sunday.plusDays(1), TransactionType.RECEIVED))
        val bins = DateSelection(DatePreset.WEEK).spendingTrend(records, zone, sunday)
        assertEquals(listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat"), bins.map { it.label })
        assertEquals(listOf(100L, 0L, 0L, 0L, 0L, 0L, 100L), bins.map { it.amount.toLong() })
    }

    @Test fun monthlyTrendUsesSundayBoundariesAndEmptyPeriods() {
        val bins = DateSelection(DatePreset.MONTH).spendingTrend(listOf(item(sunday)), zone, sunday)
        assertEquals(listOf("28 Jan", "4 Feb", "11 Feb", "18 Feb", "25 Feb"), bins.map { it.label })
        assertEquals(BigInteger.ZERO, bins.first().amount)
        assertEquals(BigInteger.valueOf(100), bins.last().amount)
    }

    @Test fun todayUsesTwentyFourLocalHours() {
        val bins = DateSelection(DatePreset.TODAY).spendingTrend(listOf(item(sunday)), zone, sunday)
        assertEquals(24, bins.size)
        assertEquals("12 AM", bins.first().label)
        assertEquals("12 PM", bins[12].label)
        assertEquals(BigInteger.valueOf(100), bins[12].amount)
    }
}
