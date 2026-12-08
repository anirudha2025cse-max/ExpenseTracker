package com.personal.expensetracker.ui.addtransaction

import android.app.TimePickerDialog
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.personal.expensetracker.domain.PaymentMethod
import com.personal.expensetracker.domain.Transaction
import com.personal.expensetracker.domain.TransactionType
import com.personal.expensetracker.domain.displayDate
import com.personal.expensetracker.domain.displayTime
import com.personal.expensetracker.domain.formatInr
import com.personal.expensetracker.domain.localTime
import com.personal.expensetracker.domain.parseAmount
import com.personal.expensetracker.ui.LedgerUiState
import com.personal.expensetracker.ui.LedgerViewModel
import com.personal.expensetracker.ui.SaveResult
import com.personal.expensetracker.ui.components.*
import java.math.BigDecimal
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.UUID

@Composable
fun TransactionEditor(
    state: LedgerUiState,
    model: LedgerViewModel,
    original: Transaction? = null,
    notify: (String) -> Unit,
    close: () -> Unit = {},
) {
    var amountText by rememberSaveable(original?.id) {
        mutableStateOf(original?.let { BigDecimal.valueOf(it.amount, 2).toPlainString() }.orEmpty())
    }
    var purpose by rememberSaveable(original?.id) { mutableStateOf(original?.description.orEmpty()) }
    var type by rememberSaveable(original?.id) { mutableStateOf(original?.type ?: TransactionType.EXPENSE) }
    var selectedMethod by rememberSaveable(original?.id) { mutableStateOf(original?.method ?: PaymentMethod.UPI) }
    var timestamp by rememberSaveable(original?.id) { mutableStateOf(original?.timestamp) }
    var id by rememberSaveable(original?.id) { mutableStateOf(original?.id ?: UUID.randomUUID().toString()) }
    var confirm by remember { mutableStateOf<Transaction?>(null) }
    val method = if (type == TransactionType.RECEIVED) PaymentMethod.UPI else selectedMethod
    val amount = parseAmount(amountText)
    val valid = amount != null && (type == TransactionType.RECEIVED || purpose.isNotBlank())
    val context = LocalContext.current
    val focus = LocalFocusManager.current
    val amountFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        if (original == null && amountText.isEmpty()) amountFocus.requestFocus()
    }

    fun save(transaction: Transaction, allowNegative: Boolean) {
        model.save(transaction, original != null, allowNegative) { result ->
            when (result) {
                SaveResult.Done -> {
                    focus.clearFocus()
                    if (original == null) {
                        amountText = ""
                        purpose = ""
                        timestamp = null
                        id = UUID.randomUUID().toString()
                    } else {
                        close()
                    }
                    notify(if (original == null) "Transaction saved." else "Transaction updated.")
                }
                SaveResult.ConfirmNegative -> confirm = transaction
                is SaveResult.Failed -> notify(result.message)
            }
        }
    }

    ScreenColumn(if (original == null) "Add Transaction" else "Edit Transaction") {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(type == TransactionType.EXPENSE, { type = TransactionType.EXPENSE }, { Text("Expense") })
            FilterChip(type == TransactionType.RECEIVED, { type = TransactionType.RECEIVED }, { Text("Money Received") })
        }
        OutlinedTextField(
            value = amountText,
            onValueChange = { amountText = it },
            modifier = Modifier.fillMaxWidth().focusRequester(amountFocus),
            label = { Text("Amount (INR)") },
            prefix = { Text("\u20B9") },
            textStyle = MaterialTheme.typography.headlineMedium,
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
            isError = amountText.isNotBlank() && amount == null,
            supportingText = {
                if (amountText.isNotBlank() && amount == null) Text("Enter a positive amount with up to two decimal places.")
            },
        )
        OutlinedTextField(
            value = purpose,
            onValueChange = { purpose = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text(if (type == TransactionType.EXPENSE) "Purpose" else "Description (optional)") },
            placeholder = { Text(if (type == TransactionType.EXPENSE) "e.g. Lunch, petrol, shopping" else "e.g. Friend, refund") },
            maxLines = 3,
        )
        SectionTitle("Payment method")
        if (type == TransactionType.RECEIVED) {
            Text("UPI")
        } else {
            PaymentMethod.entries.forEach { item ->
                FilterChip(
                    selected = method == item,
                    onClick = { selectedMethod = item },
                    label = { Text(item.label) },
                    leadingIcon = { PaymentIcon(item) },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        Panel(Modifier.fillMaxWidth()) {
            SectionTitle("Date and time")
            Text(timestamp?.let { it.localTime().toLocalDate().displayDate() + " / " + it.displayTime() }
                ?: "Current date and time at save")
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                TextButton(onClick = {
                    val chosen = timestamp?.localTime() ?: ZonedDateTime.now()
                    pickDate(context, chosen.toLocalDate()) { date ->
                        TimePickerDialog(context, { _, hour, minute ->
                            timestamp = date.atTime(hour, minute).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
                        }, chosen.hour, chosen.minute, false).show()
                    }
                }) { Text("Change") }
                if (timestamp != null) TextButton(onClick = { timestamp = null }) { Text("Reset") }
            }
        }
        if (method != PaymentMethod.UPI && amount != null) {
            val draft = Transaction(id, amount, purpose, method, type, timestamp ?: 0)
            Panel(Modifier.fillMaxWidth()) {
                SectionTitle("Balance preview")
                val next = runCatching { state.balances.applying(original, draft)[method] }.getOrNull()
                Text(formatInr(state.balances[method]) + " \u2192 " + (next?.let { formatInr(it) } ?: "Out of range"))
                if (next != null && next < 0) {
                    Text("This expense leaves a negative balance.", color = MaterialTheme.colorScheme.error)
                }
            }
        }
        Button(
            onClick = {
                if (amount != null) save(Transaction(id, amount, purpose, method, type,
                    timestamp ?: System.currentTimeMillis()), allowNegative = false)
            },
            enabled = valid && !state.saving,
            modifier = Modifier.fillMaxWidth(),
        ) { Text(if (original == null) "Save Transaction" else "Save Changes") }
        if (original != null) TextButton(onClick = close, enabled = !state.saving) { Text("Cancel") }
    }

    confirm?.let { transaction ->
        AlertDialog(
            onDismissRequest = { confirm = null },
            title = { Text("Allow negative balance?") },
            text = { Text("This transaction would leave an available balance below zero.") },
            confirmButton = { TextButton(onClick = {
                confirm = null
                save(transaction, allowNegative = true)
            }) { Text("Save anyway") } },
            dismissButton = { TextButton(onClick = { confirm = null }) { Text("Cancel") } },
        )
    }
}

