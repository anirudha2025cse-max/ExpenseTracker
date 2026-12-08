package com.personal.expensetracker.ui

import android.app.Application
import android.net.Uri
import com.personal.expensetracker.domain.DateSelection
import com.personal.expensetracker.util.export.ExportFormat
import com.personal.expensetracker.util.export.TransactionExport
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.personal.expensetracker.data.local.ExpenseDatabase
import com.personal.expensetracker.data.preferences.AppearancePreferences
import com.personal.expensetracker.data.repository.ExpenseRepository
import com.personal.expensetracker.data.repository.NegativeBalanceException
import com.personal.expensetracker.domain.AvailableBalances
import com.personal.expensetracker.domain.PaymentMethod
import com.personal.expensetracker.domain.Transaction
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class LedgerUiState(
    val transactions: List<Transaction> = emptyList(),
    val balances: AvailableBalances = AvailableBalances(),
    val dark: Boolean = true,
    val loading: Boolean = true,
    val readError: String? = null,
    val saving: Boolean = false,
)

sealed interface SaveResult {
    data object Done : SaveResult
    data object ConfirmNegative : SaveResult
    data class Failed(val message: String) : SaveResult
}

class LedgerViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = ExpenseRepository(ExpenseDatabase.get(application))
    private val appearance = AppearancePreferences(application)
    private val mutableState = MutableStateFlow(LedgerUiState())
    val state = mutableState.asStateFlow()

    init {
        observe("Unable to load transactions.") {
            repository.transactions.collect { transactions ->
                mutableState.update { it.copy(transactions = transactions, loading = false) }
            }
        }
        observe("Unable to load balances.") {
            repository.balances.collect { balances ->
                mutableState.update { it.copy(balances = balances) }
            }
        }
        observe("Unable to load appearance settings.") {
            appearance.darkTheme.collect { dark -> mutableState.update { it.copy(dark = dark) } }
        }
    }

    fun save(transaction: Transaction, editing: Boolean, allowNegative: Boolean, done: (SaveResult) -> Unit) =
        write(done) {
            if (editing) repository.edit(transaction, allowNegative)
            else repository.add(transaction, allowNegative)
        }

    fun delete(id: String, done: (SaveResult) -> Unit) = write(done) { repository.delete(id) }

    fun setBalance(method: PaymentMethod, amount: Long, done: (SaveResult) -> Unit) =
        write(done) { repository.setBalance(method, amount, System.currentTimeMillis()) }

    fun setDark(dark: Boolean, done: (SaveResult) -> Unit) =
        write(done) { appearance.setDarkTheme(dark) }

    fun export(uri: Uri, format: ExportFormat, dates: DateSelection, done: (SaveResult) -> Unit) =
        write(done, "Could not export transactions. Choose a writable location and try again.") {
            val records = repository.getTransactions()
            withContext(Dispatchers.IO) {
                val resolver = getApplication<Application>().contentResolver
                val output = requireNotNull(resolver.openOutputStream(uri, "wt")) {
                    "Could not open the selected export location."
                }
                TransactionExport.write(output, format, records, dates)
            }
        }

    private fun observe(message: String, block: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                block()
            } catch (exception: CancellationException) {
                throw exception
            } catch (_: Exception) {
                mutableState.update { it.copy(readError = message, loading = false) }
            }
        }
    }

    private fun write(
        done: (SaveResult) -> Unit,
        errorMessage: String = "Could not save changes. Try again.",
        block: suspend () -> Unit,
    ) {
        if (mutableState.value.saving) return
        mutableState.update { it.copy(saving = true) }
        viewModelScope.launch {
            val result = try {
                block()
                SaveResult.Done
            } catch (exception: CancellationException) {
                throw exception
            } catch (_: NegativeBalanceException) {
                SaveResult.ConfirmNegative
            } catch (exception: IllegalArgumentException) {
                SaveResult.Failed(exception.message ?: "Check your inputs and try again.")
            } catch (_: Exception) {
                SaveResult.Failed(errorMessage)
            } finally {
                mutableState.update { it.copy(saving = false) }
            }
            done(result)
        }
    }
}

