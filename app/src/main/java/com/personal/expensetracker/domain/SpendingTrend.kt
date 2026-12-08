package com.personal.expensetracker.domain

import java.math.BigInteger
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

data class SpendingBucket(val label: String, val amount: BigInteger)

private enum class Grouping { HOUR, DAY, WEEK, MONTH, YEAR }

fun DateSelection.spendingTrend(
    transactions: List<Transaction>,
    zone: ZoneId = ZoneId.systemDefault(),
    today: LocalDate = LocalDate.now(zone),
): List<SpendingBucket> {
    val expenses = filter(transactions, zone, today).filter { it.type == TransactionType.EXPENSE }
    val range = dates(today) ?: run {
        val first = expenses.minOfOrNull { it.timestamp }?.localTime(zone)?.toLocalDate()
            ?: return emptyList()
        val last = expenses.maxOf { it.timestamp }.localTime(zone).toLocalDate()
        first..last
    }
    val days = ChronoUnit.DAYS.between(range.start, range.endInclusive) + 1
    val grouping = when (preset) {
        DatePreset.TODAY -> Grouping.HOUR
        DatePreset.WEEK -> Grouping.DAY
        DatePreset.MONTH -> Grouping.WEEK
        DatePreset.YEAR -> Grouping.MONTH
        DatePreset.ALL -> Grouping.YEAR
        DatePreset.CUSTOM -> when {
            days == 1L -> Grouping.HOUR
            days <= 14 -> Grouping.DAY
            days <= 84 -> Grouping.WEEK
            days <= 731 -> Grouping.MONTH
            else -> Grouping.YEAR
        }
    }

    if (grouping == Grouping.HOUR) {
        val hours = expenses.groupBy { it.timestamp.localTime(zone).hour }
        return (0..23).map { hour ->
            val marker = if (hour < 12) "AM" else "PM"
            SpendingBucket("${(hour + 11) % 12 + 1} $marker", hours[hour].orEmpty().sumAmounts())
        }
    }

    fun LocalDate.bucketStart(): LocalDate = when (grouping) {
        Grouping.DAY -> this
        Grouping.WEEK -> sunday()
        Grouping.MONTH -> withDayOfMonth(1)
        Grouping.YEAR -> withDayOfYear(1)
        Grouping.HOUR -> error("Hours use the device's local clock.")
    }

    fun LocalDate.nextBucket(): LocalDate = when (grouping) {
        Grouping.DAY -> plusDays(1)
        Grouping.WEEK -> plusWeeks(1)
        Grouping.MONTH -> plusMonths(1)
        Grouping.YEAR -> plusYears(1)
        Grouping.HOUR -> error("Hours use the device's local clock.")
    }

    val formatter = DateTimeFormatter.ofPattern(when (grouping) {
        Grouping.DAY -> if (preset == DatePreset.WEEK) "EEE" else "d MMM"
        Grouping.WEEK -> "d MMM"
        Grouping.MONTH -> if (preset == DatePreset.YEAR) "MMM" else "MMM yy"
        Grouping.YEAR -> "uuuu"
        Grouping.HOUR -> error("Hours use the device's local clock.")
    }, Locale.ENGLISH)
    val grouped = expenses.groupBy { it.timestamp.localTime(zone).toLocalDate().bucketStart() }
    val end = range.endInclusive.bucketStart()
    return generateSequence(range.start.bucketStart()) { if (it < end) it.nextBucket() else null }
        .map { date ->
            SpendingBucket(date.format(formatter), grouped[date].orEmpty().sumAmounts())
        }
        .toList()
}
