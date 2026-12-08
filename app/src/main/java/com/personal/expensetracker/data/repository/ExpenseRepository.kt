package com.personal.expensetracker.data.repository

import androidx.room.withTransaction
import com.personal.expensetracker.data.local.BalanceAdjustmentRow
import com.personal.expensetracker.data.local.ExpenseDatabase
import com.personal.expensetracker.data.local.row
import com.personal.expensetracker.domain.AvailableBalances
import com.personal.expensetracker.domain.PaymentMethod
import com.personal.expensetracker.domain.Transaction
import kotlinx.coroutines.flow.map

class ExpenseRepository(private val database: ExpenseDatabase) {
    private val ledger = database.ledger()

    val transactions = ledger.observeTransactions().map { rows -> rows.map { it.model() } }
    val balances = ledger.observeBalances().map { it?.model() ?: AvailableBalances() }

    suspend fun getTransactions(): List<Transaction> = ledger.transactions().map { it.model() }

    suspend fun add(transaction: Transaction, allowNegative: Boolean = false) {
        val replacement = transaction.validated()
        database.withTransaction {
            val existing = ledger.transaction(replacement.id)?.model()
            if (existing != null) {
                require(existing == replacement) { "This transaction ID is already in use." }
                return@withTransaction
            }
            val updated = updatedBalances(null, replacement, allowNegative)
            ledger.insert(replacement.row())
            ledger.saveBalances(updated.row())
        }
    }

    suspend fun edit(transaction: Transaction, allowNegative: Boolean = false) {
        val replacement = transaction.validated()
        database.withTransaction {
            val previous = requireNotNull(ledger.transaction(replacement.id)) {
                "This transaction no longer exists."
            }.model()
            val updated = updatedBalances(previous, replacement, allowNegative)
            ledger.update(replacement.row())
            ledger.saveBalances(updated.row())
        }
    }

    suspend fun delete(id: String) {
        database.withTransaction {
            val previous = ledger.transaction(id)?.model() ?: return@withTransaction
            val updated = updatedBalances(previous, null, allowNegative = true)
            ledger.delete(id)
            ledger.saveBalances(updated.row())
        }
    }

    suspend fun setBalance(method: PaymentMethod, amount: Long, timestamp: Long) {
        require(method != PaymentMethod.UPI) { "UPI has no available balance." }
        database.withTransaction {
            val current = currentBalances()
            ledger.saveBalances(current.setting(method, amount).row())
            ledger.insertAdjustment(
                BalanceAdjustmentRow(
                    method = method.name,
                    previousAmount = current[method],
                    newAmount = amount,
                    timestamp = timestamp,
                ),
            )
        }
    }

    private suspend fun currentBalances() = ledger.balances()?.model() ?: AvailableBalances()

    private suspend fun updatedBalances(
        previous: Transaction?,
        replacement: Transaction?,
        allowNegative: Boolean,
    ): AvailableBalances {
        val current = currentBalances()
        val updated = try {
            current.applying(previous, replacement)
        } catch (_: ArithmeticException) {
            throw IllegalArgumentException("The resulting balance is outside the supported range.")
        }
        if (!allowNegative &&
            (updated.creditCard < minOf(0L, current.creditCard) ||
                updated.cash < minOf(0L, current.cash))
        ) {
            throw NegativeBalanceException()
        }
        return updated
    }
}

class NegativeBalanceException : IllegalStateException("This expense would leave a negative balance.")
