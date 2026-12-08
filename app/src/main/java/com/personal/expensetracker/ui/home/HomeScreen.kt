package com.personal.expensetracker.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.personal.expensetracker.domain.DatePreset
import com.personal.expensetracker.domain.DateSelection
import com.personal.expensetracker.domain.PaymentMethod
import com.personal.expensetracker.domain.formatInr
import com.personal.expensetracker.domain.summarize
import com.personal.expensetracker.ui.LedgerUiState
import com.personal.expensetracker.ui.components.*
import com.personal.expensetracker.ui.theme.incomingColor

@Composable
fun HomeScreen(state: LedgerUiState, viewAll: () -> Unit) {
    var selection by rememberSaveable(stateSaver = DateSelectionSaver) { mutableStateOf(DateSelection(DatePreset.MONTH)) }
    val summary = selection.filter(state.transactions).summarize()
    val total = summary.spent
    ScreenColumn("Overview") {
        Panel(Modifier.fillMaxWidth()) {
            SectionTitle("Total expenditure")
            Text(formatInr(total), style = MaterialTheme.typography.headlineLarge)
            DateRangePicker(selection) { selection = it }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Panel(Modifier.weight(1f)) {
                Text("Credit Card Balance", style = MaterialTheme.typography.labelLarge)
                Text(formatInr(state.balances.creditCard), style = MaterialTheme.typography.titleMedium)
            }
            Panel(Modifier.weight(1f)) {
                Text("Cash Balance", style = MaterialTheme.typography.labelLarge)
                Text(formatInr(state.balances.cash), style = MaterialTheme.typography.titleMedium)
            }
        }
        Panel(Modifier.fillMaxWidth()) {
            SectionTitle("Spending by payment method")
            PaymentMethod.entries.forEach { method ->
                val amount = summary.spending.getValue(method)
                LabeledValue(method.label, formatInr(amount))
                val progress = if (total.signum() == 0) 0f else (amount.toDouble() / total.toDouble()).toFloat()
                LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
            }
        }
        Panel(Modifier.fillMaxWidth()) {
            SectionTitle("UPI activity")
            LabeledValue("Money received", "+" + formatInr(summary.received), incomingColor(state.dark))
            LabeledValue("Money spent", "-" + formatInr(summary.upiSpent), MaterialTheme.colorScheme.error)
        }
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            SectionTitle("Recent transactions")
            TextButton(onClick = viewAll) { Text("View all") }
        }
        if (state.transactions.isEmpty()) Text("Your recent transactions will appear here.")
        state.transactions.take(5).forEach { TransactionRow(it, state.dark, showDate = true) }
    }
}

