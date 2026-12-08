package com.personal.expensetracker.ui.history

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.personal.expensetracker.domain.*
import com.personal.expensetracker.ui.LedgerUiState
import com.personal.expensetracker.ui.LedgerViewModel
import com.personal.expensetracker.ui.SaveResult
import com.personal.expensetracker.ui.addtransaction.TransactionEditor
import com.personal.expensetracker.ui.components.*

@Composable
fun HistoryScreen(state: LedgerUiState, model: LedgerViewModel, notify: (String) -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    var type by rememberSaveable { mutableStateOf<TransactionType?>(null) }
    var method by rememberSaveable { mutableStateOf<PaymentMethod?>(null) }
    var dates by rememberSaveable(stateSaver = DateSelectionSaver) { mutableStateOf(DateSelection(DatePreset.ALL)) }
    var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
    var editing by rememberSaveable { mutableStateOf(false) }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    val selected = state.transactions.find { it.id == selectedId }

    BackHandler(enabled = editing) {
        if (!state.saving) {
            editing = false
            selectedId = null
        }
    }

    if (editing && selected != null) {
        TransactionEditor(state, model, selected, notify) { editing = false; selectedId = null }
        return
    }

    val matches = TransactionFilter(dates, type, method, query).apply(state.transactions)
    val summary = matches.summarize()
    LazyColumn(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(vertical = 20.dp),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Transactions", style = MaterialTheme.typography.headlineMedium)
                OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(),
                    placeholder = { Text("Search by purpose...") }, label = { Text("Search") }, singleLine = true)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf(null to "All", TransactionType.EXPENSE to "Expenses",
                        TransactionType.RECEIVED to "Received").forEach { (option, label) ->
                        FilterChip(type == option, { type = option }, { Text(label) })
                    }
                }
                DateRangePicker(dates) { dates = it }
                ChoiceMenu("Payment", method, listOf(null) + PaymentMethod.entries, { it?.label ?: "All" }) {
                    method = it
                }
                Panel(Modifier.fillMaxWidth()) {
                    LabeledValue("Total spent", formatInr(summary.spent))
                    LabeledValue("Total received", formatInr(summary.received))
                    LabeledValue("Matching transactions", matches.size.toString())
                }
            }
        }
        if (matches.isEmpty()) item {
            SectionTitle("No transactions found")
            Text("Try a different search or change the filters.")
        }
        matches.groupBy { it.timestamp.localTime().toLocalDate() }.forEach { (date, entries) ->
            item(key = date.toString()) {
                LabeledValue(date.displayDate(), formatInr(entries.summarize().spent))
            }
            items(entries, key = { it.id }) { item ->
                TransactionRow(item, state.dark, showDate = false) { selectedId = item.id }
            }
        }
    }

    if (selected != null && !confirmDelete) {
        AlertDialog(
            onDismissRequest = { selectedId = null },
            title = { Text("Transaction details") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    LabeledValue("Amount", formatInr(selected.amount))
                    LabeledValue("Purpose", selected.description.ifBlank { "\u2014" })
                    LabeledValue("Type", if (selected.type == TransactionType.EXPENSE) "Expense" else "Received")
                    LabeledValue("Payment", selected.method.label)
                    LabeledValue("Date", selected.timestamp.localTime().toLocalDate().displayDate())
                    LabeledValue("Time", selected.timestamp.displayTime())
                }
            },
            confirmButton = { TextButton(onClick = { editing = true }) { Text("Edit") } },
            dismissButton = { TextButton(onClick = { confirmDelete = true }) {
                Text("Delete", color = MaterialTheme.colorScheme.error)
            } },
        )
    }
    if (selected != null && confirmDelete) {
        AlertDialog(
            onDismissRequest = { if (!state.saving) confirmDelete = false },
            title = { Text("Delete transaction?") },
            text = { Text("This permanently removes the record and reverses any balance deduction.") },
            confirmButton = {
                TextButton(enabled = !state.saving, onClick = {
                    model.delete(selected.id) { result ->
                        when (result) {
                            SaveResult.Done -> {
                                selectedId = null
                                confirmDelete = false
                                notify("Transaction deleted.")
                            }
                            is SaveResult.Failed -> notify(result.message)
                            SaveResult.ConfirmNegative -> Unit
                        }
                    }
                }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(enabled = !state.saving, onClick = { confirmDelete = false }) { Text("Cancel") }
            },
        )
    }
}


