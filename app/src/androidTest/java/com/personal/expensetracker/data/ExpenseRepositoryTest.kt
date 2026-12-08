package com.personal.expensetracker.data

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.personal.expensetracker.data.local.ExpenseDatabase
import com.personal.expensetracker.data.repository.ExpenseRepository
import com.personal.expensetracker.data.repository.NegativeBalanceException
import com.personal.expensetracker.domain.AvailableBalances
import com.personal.expensetracker.domain.PaymentMethod
import com.personal.expensetracker.domain.Transaction
import com.personal.expensetracker.domain.TransactionType
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ExpenseRepositoryTest {
    private lateinit var database: ExpenseDatabase
    private lateinit var repository: ExpenseRepository

    @Before fun openDatabase() {
        database = Room.inMemoryDatabaseBuilder(
            InstrumentationRegistry.getInstrumentation().targetContext,
            ExpenseDatabase::class.java,
        ).build()
        repository = ExpenseRepository(database)
    }

    @After fun closeDatabase() {
        database.close()
    }

    private fun cardExpense(amount: Long = 500) = Transaction(
        amount = amount,
        description = "Test expense",
        method = PaymentMethod.CREDIT_CARD,
        type = TransactionType.EXPENSE,
        timestamp = 1,
    )

    @Test fun concurrentDuplicateSavesDeductOnce() = runBlocking {
        repository.setBalance(PaymentMethod.CREDIT_CARD, 1_000, 0)
        val item = cardExpense()
        val first = async { repository.add(item) }
        val second = async { repository.add(item) }
        first.await()
        second.await()
        assertEquals(listOf(item), repository.getTransactions())
        assertEquals(AvailableBalances(creditCard = 500), repository.balances.first())
    }

    @Test fun overflowLeavesTheOriginalRecordAndBalanceIntact() = runBlocking {
        val item = cardExpense()
        repository.add(item, allowNegative = true)
        repository.setBalance(PaymentMethod.CREDIT_CARD, Long.MAX_VALUE, 2)
        try {
            repository.delete(item.id)
            fail("Expected checked overflow")
        } catch (_: IllegalArgumentException) {
            assertEquals(listOf(item), repository.getTransactions())
            assertEquals(Long.MAX_VALUE, repository.balances.first().creditCard)
            assertEquals(-500L, database.ledger().adjustments().single().previousAmount)
        }
    }

    @Test fun databaseFailureRollsBackTheInsertedTransaction() = runBlocking {
        database.openHelper.writableDatabase.execSQL(
            """
            CREATE TRIGGER reject_balances BEFORE INSERT ON available_balances
            BEGIN SELECT RAISE(ABORT, 'Test balance write failure'); END
            """.trimIndent(),
        )
        try {
            repository.add(cardExpense(), allowNegative = true)
            fail("Expected the database trigger to reject the balance write")
        } catch (_: android.database.sqlite.SQLiteException) {
            assertEquals(emptyList<Transaction>(), repository.getTransactions())
            assertEquals(AvailableBalances(), repository.balances.first())
        }
    }

    @Test fun insufficientBalanceRequiresConfirmationAndCanBeReversedAfterAdjustment() = runBlocking {
        val item = cardExpense()
        try {
            repository.add(item)
            fail("Expected a negative balance warning")
        } catch (_: NegativeBalanceException) {
            assertEquals(emptyList<Transaction>(), repository.getTransactions())
            assertEquals(AvailableBalances(), repository.balances.first())
        }
        repository.add(item, allowNegative = true)
        repository.setBalance(PaymentMethod.CREDIT_CARD, 800, 2)
        repository.edit(item.copy(method = PaymentMethod.CASH), allowNegative = true)
        assertEquals(AvailableBalances(1_300, -500), repository.balances.first())
        repository.delete(item.id)
        assertEquals(AvailableBalances(1_300, 0), repository.balances.first())
    }
}
