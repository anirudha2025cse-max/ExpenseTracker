package com.personal.expensetracker.domain

import java.math.BigInteger
import java.util.UUID

enum class PaymentMethod(val label: String) {
    CREDIT_CARD("Credit Card"), UPI("UPI"), CASH("Cash")
}

enum class TransactionType { EXPENSE, RECEIVED }

data class Transaction(
    val id: String = UUID.randomUUID().toString(),
    val amount: Long,
    val description: String,
    val method: PaymentMethod,
    val type: TransactionType,
    val timestamp: Long,
) {
    fun validated(): Transaction {
        require(amount > 0) { "Enter an amount greater than zero." }
        require(type != TransactionType.RECEIVED || method == PaymentMethod.UPI) {
            "Received payments must use UPI."
        }
        val purpose = description.trim()
        require(type != TransactionType.EXPENSE || purpose.isNotEmpty()) {
            "Enter a purpose for the expense."
        }
        return copy(description = purpose)
    }
}

data class AvailableBalances(val creditCard: Long = 0, val cash: Long = 0) {
    operator fun get(method: PaymentMethod): Long = when (method) {
        PaymentMethod.CREDIT_CARD -> creditCard
        PaymentMethod.CASH -> cash
        PaymentMethod.UPI -> error("UPI has no available balance.")
    }

    fun setting(method: PaymentMethod, amount: Long): AvailableBalances = when (method) {
        PaymentMethod.CREDIT_CARD -> copy(creditCard = amount)
        PaymentMethod.CASH -> copy(cash = amount)
        PaymentMethod.UPI -> error("UPI has no available balance.")
    }

    fun applying(previous: Transaction?, replacement: Transaction?): AvailableBalances =
        AvailableBalances(
            creditCard = applyDifference(PaymentMethod.CREDIT_CARD, creditCard, previous, replacement),
            cash = applyDifference(PaymentMethod.CASH, cash, previous, replacement),
        )
}

private fun applyDifference(
    method: PaymentMethod,
    balance: Long,
    previous: Transaction?,
    replacement: Transaction?,
): Long {
    fun expense(transaction: Transaction?): Long =
        transaction?.takeIf { it.type == TransactionType.EXPENSE && it.method == method }?.amount ?: 0

    val difference = expense(previous) - expense(replacement)
    return Math.addExact(balance, difference)
}

private val amountPattern = Regex("""[0-9]+(?:\.[0-9]{1,2})?""")
private val balancePattern = Regex("""-?[0-9]+(?:\.[0-9]{1,2})?""")

fun parseAmount(text: String): Long? = parsePaise(text, amountPattern)?.takeIf { it > 0 }

fun parseBalance(text: String): Long? = parsePaise(text, balancePattern)

private fun parsePaise(text: String, pattern: Regex): Long? {
    val clean = text.trim()
    if (!pattern.matches(clean)) return null
    return try {
        clean.toBigDecimal().movePointRight(2).longValueExact()
    } catch (_: ArithmeticException) {
        null
    }
}

fun formatInr(paise: Long): String = formatInr(BigInteger.valueOf(paise))

fun formatInr(paise: BigInteger): String {
    val digits = paise.abs().toString().padStart(3, '0')
    val whole = digits.dropLast(2)
    val prefix = whole.dropLast(3).reversed().chunked(2).joinToString(",").reversed()
    val grouped = if (prefix.isEmpty()) whole else prefix + "," + whole.takeLast(3)
    val sign = if (paise.signum() < 0) "-" else ""
    return sign + "\u20B9" + grouped + "." + digits.takeLast(2)
}

fun Iterable<Transaction>.sumAmounts(): BigInteger =
    fold(BigInteger.ZERO) { sum, transaction -> sum + BigInteger.valueOf(transaction.amount) }
