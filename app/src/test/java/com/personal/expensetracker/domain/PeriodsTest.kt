package com.personal.expensetracker.domain

import java.math.BigInteger
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Test

class PeriodsTest {
    private val zone = ZoneId.of("Asia/Kolkata")
    private val saturday = LocalDate.of(2024, 2, 24)
    private val sunday = saturday.plusDays(1)

    private fun transaction(
        date: LocalDate,
        description: String = "Lunch",
        type: TransactionType = TransactionType.EXPENSE,
        method: PaymentMethod = PaymentMethod.UPI,
        amount: Long = 100,
    ) = Transaction(
        amount = amount,
        description = description,
        type = type,
        method = method,
        timestamp = date.atStartOfDay(zone).toInstant().toEpochMilli(),
    )

    @Test fun weekRollsOverAtLocalSundayMidnight() {
        val selection = DateSelection(DatePreset.WEEK)
        assertEquals(saturday.minusDays(6)..saturday, selection.dates(saturday))
        assertEquals(sunday..sunday.plusDays(6), selection.dates(sunday))
        val after = transaction(sunday)
        val before = transaction(saturday).copy(timestamp = after.timestamp - 1)
        assertEquals(listOf(before), selection.filter(listOf(before, after), zone, saturday))
        assertEquals(listOf(after), selection.filter(listOf(before, after), zone, sunday))
    }

    @Test fun calendarRangesIncludeTheirLastDate() {
        val leapDay = LocalDate.of(2024, 2, 29)
        assertEquals(leapDay..leapDay, DateSelection(DatePreset.TODAY).dates(leapDay))
        assertEquals(leapDay.withDayOfMonth(1)..leapDay, DateSelection(DatePreset.MONTH).dates(leapDay))
        assertEquals(LocalDate.of(2024, 1, 1)..LocalDate.of(2024, 12, 31),
            DateSelection(DatePreset.YEAR).dates(leapDay))
        val last = transaction(leapDay.plusDays(1))
        val finalMillisecond = last.copy(timestamp = last.timestamp - 1)
        val custom = DateSelection(DatePreset.CUSTOM, sunday, leapDay)
        assertEquals(listOf(finalMillisecond), custom.filter(listOf(last, finalMillisecond), zone))
    }

    @Test fun searchAndFiltersCombineAndSummariesSeparateIncomingMoney() {
        val lunch = transaction(sunday)
        val older = transaction(saturday, description = "Lunch")
        val cash = transaction(sunday, method = PaymentMethod.CASH, amount = 200)
        val incoming = transaction(sunday, type = TransactionType.RECEIVED, amount = 350)
        val filter = TransactionFilter(DateSelection(DatePreset.WEEK),
            TransactionType.EXPENSE, PaymentMethod.UPI, " LUNCH ")
        assertEquals(listOf(lunch), filter.apply(listOf(older, cash, incoming, lunch), zone, sunday))
        val summary = listOf(lunch, cash, incoming).summarize()
        assertEquals(BigInteger.valueOf(300), summary.spent)
        assertEquals(BigInteger.valueOf(200), summary.spending.getValue(PaymentMethod.CASH))
        assertEquals(BigInteger.valueOf(100), summary.upiSpent)
        assertEquals(BigInteger.valueOf(350), summary.received)
        assertEquals(BigInteger.valueOf(250), summary.upiNet)
        assertEquals(BigInteger.ZERO, emptyList<Transaction>().summarize().spent)
    }
}
