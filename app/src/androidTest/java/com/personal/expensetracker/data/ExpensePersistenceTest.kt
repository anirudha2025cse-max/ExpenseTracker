package com.personal.expensetracker.data

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.personal.expensetracker.data.local.ExpenseDatabase
import com.personal.expensetracker.data.repository.ExpenseRepository
import com.personal.expensetracker.domain.AvailableBalances
import com.personal.expensetracker.domain.PaymentMethod
import com.personal.expensetracker.domain.Transaction
import com.personal.expensetracker.domain.TransactionType
import java.util.UUID
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ExpensePersistenceTest {
    @Test fun reopeningDatabaseKeepsTransactionsBalancesAndAdjustments() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val name = "persistence-test-${UUID.randomUUID()}.db"
        val expense = Transaction(amount = 12550, description = "Test record",
            method = PaymentMethod.CASH, type = TransactionType.EXPENSE, timestamp = 123)
        try {
            Room.databaseBuilder(context, ExpenseDatabase::class.java, name).build().use { database ->
                val repository = ExpenseRepository(database)
                assertEquals(AvailableBalances(), repository.balances.first())
                repository.setBalance(PaymentMethod.CASH, 50_000, 1)
                repository.add(expense)
            }
            Room.databaseBuilder(context, ExpenseDatabase::class.java, name).build().use { database ->
                val repository = ExpenseRepository(database)
                assertEquals(AvailableBalances(cash = 37_450), repository.balances.first())
                assertEquals(listOf(expense), repository.getTransactions())
                assertEquals(50_000L, database.ledger().adjustments().single().newAmount)
            }
        } finally {
            context.deleteDatabase(name)
        }
        Unit
    }
}
