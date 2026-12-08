package com.personal.expensetracker.domain

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.util.Locale

enum class DatePreset(val label: String) {
    TODAY("Today"), WEEK("This week"), MONTH("This month"), YEAR("This year"),
    ALL("All time"), CUSTOM("Custom range")
}

data class DateSelection(
    val preset: DatePreset,
    val start: LocalDate? = null,
    val end: LocalDate? = null,
) {
    init {
        require(preset != DatePreset.CUSTOM || (start != null && end != null && start <= end)) {
            "Choose a valid start and end date."
        }
    }

    fun dates(today: LocalDate): ClosedRange<LocalDate>? = when (preset) {
        DatePreset.TODAY -> today..today
        DatePreset.WEEK -> today.sunday()..today.sunday().plusDays(6)
        DatePreset.MONTH -> today.withDayOfMonth(1)..today.withDayOfMonth(today.lengthOfMonth())
        DatePreset.YEAR -> today.withDayOfYear(1)..today.withDayOfYear(today.lengthOfYear())
        DatePreset.ALL -> null
        DatePreset.CUSTOM -> requireNotNull(start)..requireNotNull(end)
    }

    fun filter(
        transactions: List<Transaction>,
        zone: ZoneId = ZoneId.systemDefault(),
        today: LocalDate = LocalDate.now(zone),
    ): List<Transaction> {
        val dates = dates(today) ?: return transactions
        val first = dates.start.atStartOfDay(zone).toInstant().toEpochMilli()
        val limit = dates.endInclusive.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
        return transactions.filter { it.timestamp >= first && it.timestamp < limit }
    }
}

fun LocalDate.sunday(): LocalDate = with(TemporalAdjusters.previousOrSame(DayOfWeek.SUNDAY))

private val dateFormatter = DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.forLanguageTag("en-IN"))
private val timeFormatter = DateTimeFormatter.ofPattern("hh:mm a", Locale.forLanguageTag("en-IN"))

fun Long.localTime(zone: ZoneId = ZoneId.systemDefault()) = Instant.ofEpochMilli(this).atZone(zone)
fun LocalDate.displayDate(): String = format(dateFormatter)
fun Long.displayTime(): String = localTime().format(timeFormatter)

data class TransactionFilter(
    val dates: DateSelection = DateSelection(DatePreset.ALL),
    val type: TransactionType? = null,
    val method: PaymentMethod? = null,
    val query: String = "",
) {
    fun apply(
        transactions: List<Transaction>,
        zone: ZoneId = ZoneId.systemDefault(),
        today: LocalDate = LocalDate.now(zone),
    ): List<Transaction> = dates.filter(transactions, zone, today)
        .filter { transaction ->
            (type == null || transaction.type == type) &&
                (method == null || transaction.method == method) &&
                transaction.description.contains(query.trim(), ignoreCase = true)
        }
        .sortedWith(compareByDescending<Transaction> { it.timestamp }.thenByDescending { it.id })
}

data class PeriodSummary(
    val spending: Map<PaymentMethod, java.math.BigInteger>,
    val received: java.math.BigInteger,
) {
    val spent get() = spending.values.fold(java.math.BigInteger.ZERO) { total, value -> total + value }
    val upiSpent get() = spending.getValue(PaymentMethod.UPI)
    val upiNet get() = received - upiSpent
}

fun List<Transaction>.summarize(): PeriodSummary {
    val (expenses, incoming) = partition { it.type == TransactionType.EXPENSE }
    val grouped = expenses.groupBy { it.method }
    return PeriodSummary(
        spending = PaymentMethod.entries.associateWith { grouped[it].orEmpty().sumAmounts() },
        received = incoming.sumAmounts(),
    )
}
