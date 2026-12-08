package com.personal.expensetracker.ui.settings

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import com.personal.expensetracker.domain.PaymentMethod
import com.personal.expensetracker.domain.formatInr
import com.personal.expensetracker.domain.parseBalance
import com.personal.expensetracker.ui.LedgerUiState
import com.personal.expensetracker.ui.LedgerViewModel
import com.personal.expensetracker.ui.SaveResult
import com.personal.expensetracker.ui.components.*
import java.math.BigDecimal

@Composable
fun SettingsScreen(state: LedgerUiState, model: LedgerViewModel, notify: (String) -> Unit) {
    var active by rememberSaveable { mutableStateOf<PaymentMethod?>(null) }
    var amount by rememberSaveable { mutableStateOf("") }

    ScreenColumn("Settings") {
        Panel(Modifier.fillMaxWidth()) {
            SectionTitle("Available balances")
            listOf(PaymentMethod.CREDIT_CARD, PaymentMethod.CASH).forEach { method ->
                LabeledValue(method.label, formatInr(state.balances[method]))
                TextButton(onClick = {
                    active = method
                    amount = BigDecimal.valueOf(state.balances[method], 2).toPlainString()
                }) { Text("Adjust ${method.label}") }
            }
        }
        ExportPanel(state, model, notify)
        Panel(Modifier.fillMaxWidth()) {
            SectionTitle("Appearance")
            androidx.compose.foundation.layout.Row(Modifier.fillMaxWidth(),
                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                Text("Dark theme", Modifier.weight(1f))
                Switch(state.dark, onCheckedChange = { dark ->
                    model.setDark(dark) { if (it is SaveResult.Failed) notify(it.message) }
                }, enabled = !state.saving)
            }
        }
    }

    active?.let { method ->
        val value = parseBalance(amount)
        AlertDialog(
            onDismissRequest = { if (!state.saving) active = null },
            title = { Text("Set ${method.label} balance") },
            text = {
                OutlinedTextField(
                    amount, { amount = it }, label = { Text("New balance (INR)") },
                    prefix = { Text("\u20B9") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    isError = amount.isNotBlank() && value == null,
                )
            },
            confirmButton = {
                TextButton(enabled = value != null && !state.saving, onClick = {
                    if (value != null) model.setBalance(method, value) { result ->
                        if (result == SaveResult.Done) {
                            active = null
                            notify("Balance updated.")
                        } else if (result is SaveResult.Failed) {
                            notify(result.message)
                        }
                    }
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { active = null }, enabled = !state.saving) { Text("Cancel") } },
        )
    }
}

