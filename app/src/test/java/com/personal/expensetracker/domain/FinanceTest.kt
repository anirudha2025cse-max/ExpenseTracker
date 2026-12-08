package com.personal.expensetracker.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

class FinanceTest {
    private val initial = AvailableBalances(1_000_000, 100_000)

    private fun expense(method: PaymentMethod, amount: Long = 50_000) =
        Transaction(amount = amount, description = "Lunch", method = method,
            type = TransactionType.EXPENSE, timestamp = 1)

    @Test fun balancesReflectOnlyCardAndCashExpenses() {
        assertEquals(AvailableBalances(950_000, 100_000),
            initial.applying(null, expense(PaymentMethod.CREDIT_CARD)))
        assertEquals(AvailableBalances(1_000_000, 50_000),
            initial.applying(null, expense(PaymentMethod.CASH)))
        val upi = expense(PaymentMethod.UPI)
        assertEquals(initial, initial.applying(null, upi))
        assertEquals(initial, initial.applying(null, upi.copy(type = TransactionType.RECEIVED)))
    }

    @Test fun editsApplyTheDifferenceAndChangePaymentMethod() {
        val original = expense(PaymentMethod.CREDIT_CARD)
        val afterAdd = initial.applying(null, original)
        assertEquals(AvailableBalances(970_000, 100_000),
            afterAdd.applying(original, original.copy(amount = 30_000)))
        assertEquals(AvailableBalances(1_000_000, 70_000),
            afterAdd.applying(original, original.copy(amount = 30_000, method = PaymentMethod.CASH)))
        assertEquals(initial, afterAdd.applying(original,
            original.copy(type = TransactionType.RECEIVED, method = PaymentMethod.UPI)))
    }

    @Test fun editsAndDeletesUseTheCurrentManuallyAdjustedBalance() {
        val original = expense(PaymentMethod.CREDIT_CARD)
        val adjusted = initial.applying(null, original).setting(PaymentMethod.CREDIT_CARD, 200_000)
        val edited = original.copy(amount = 30_000)
        assertEquals(220_000L, adjusted.applying(original, edited).creditCard)
        assertEquals(250_000L, adjusted.applying(original, null).creditCard)
    }

    @Test fun amountsAreExactAndBounded() {
        assertEquals(12_500_050L, parseAmount("125000.50"))
        assertEquals("\u20B91,25,000.50", formatInr(12_500_050))
        assertEquals(-10L, parseBalance("-0.10"))
        listOf("0", "-1", "1e2", "1.005", "1,000", "", "92233720368547758.08").forEach {
            assertNull(it, parseAmount(it))
        }
        assertEquals(Long.MAX_VALUE, parseAmount("92233720368547758.07"))
        assertThrows(ArithmeticException::class.java) {
            AvailableBalances(creditCard = Long.MIN_VALUE)
                .applying(null, expense(PaymentMethod.CREDIT_CARD))
        }
    }
}
