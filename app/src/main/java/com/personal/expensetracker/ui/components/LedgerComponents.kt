package com.personal.expensetracker.ui.components

import android.app.DatePickerDialog
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.CreditCard
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.personal.expensetracker.domain.DatePreset
import com.personal.expensetracker.domain.DateSelection
import com.personal.expensetracker.domain.PaymentMethod
import com.personal.expensetracker.domain.Transaction
import com.personal.expensetracker.domain.TransactionType
import com.personal.expensetracker.domain.displayDate
import com.personal.expensetracker.domain.displayTime
import com.personal.expensetracker.domain.formatInr
import com.personal.expensetracker.domain.localTime
import com.personal.expensetracker.ui.theme.incomingColor
import java.time.LocalDate

@Composable
fun ScreenColumn(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(title, style = MaterialTheme.typography.headlineMedium)
        content()
    }
}

@Composable
fun Panel(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp), content = content)
    }
}

@Composable
fun SectionTitle(title: String) {
    Text(title, style = MaterialTheme.typography.titleMedium)
}

@Composable
fun LabeledValue(label: String, value: String, color: Color = MaterialTheme.colorScheme.onSurface) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(label, Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, color = color)
    }
}

@Composable
fun PaymentIcon(method: PaymentMethod) {
    val icon = when (method) {
        PaymentMethod.CREDIT_CARD -> Icons.Outlined.CreditCard
        PaymentMethod.UPI -> Icons.Outlined.AccountBalanceWallet
        PaymentMethod.CASH -> Icons.Outlined.Payments
    }
    Icon(icon, contentDescription = null)
}

@Composable
fun TransactionRow(item: Transaction, dark: Boolean, showDate: Boolean, onClick: (() -> Unit)? = null) {
    val click = if (onClick == null) Modifier else Modifier.clickable(onClick = onClick)
    Row(
        Modifier.fillMaxWidth().then(click).padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        PaymentIcon(item.method)
        Column(Modifier.weight(1f)) {
            Text(item.description.ifBlank { "UPI payment received" })
            val date = if (showDate) item.timestamp.localTime().toLocalDate().displayDate() + " " else ""
            Text(
                item.method.label + " / " + date + item.timestamp.displayTime(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        val incoming = item.type == TransactionType.RECEIVED
        Text(
            (if (incoming) "+" else "-") + formatInr(item.amount),
            color = if (incoming) incomingColor(dark) else MaterialTheme.colorScheme.error,
            style = MaterialTheme.typography.labelLarge,
        )
    }
}

@Composable
fun <T> ChoiceMenu(label: String, value: T, choices: List<T>, name: (T) -> String, select: (T) -> Unit) {
    var open by remember { mutableStateOf(false) }
    androidx.compose.foundation.layout.Box {
        OutlinedButton(onClick = { open = true }) { Text("$label: ${name(value)}") }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            choices.forEach { choice ->
                DropdownMenuItem(text = { Text(name(choice)) }, onClick = {
                    open = false
                    select(choice)
                })
            }
        }
    }
}

@Composable
fun DateRangePicker(selection: DateSelection, onSelect: (DateSelection) -> Unit) {
    var custom by remember { mutableStateOf(false) }
    ChoiceMenu("Period", selection.preset, DatePreset.entries, { it.label }) {
        if (it == DatePreset.CUSTOM) custom = true else onSelect(DateSelection(it))
    }
    if (selection.preset == DatePreset.CUSTOM) {
        Text("${selection.start?.displayDate()} - ${selection.end?.displayDate()}")
    }
    if (custom) {
        val today = LocalDate.now()
        var start by remember { mutableStateOf(selection.start ?: today) }
        var end by remember { mutableStateOf(selection.end ?: today) }
        val context = LocalContext.current
        AlertDialog(
            onDismissRequest = { custom = false },
            title = { Text("Custom date range") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { pickDate(context, start) { start = it } }) {
                        Text("Start: ${start.displayDate()}")
                    }
                    OutlinedButton(onClick = { pickDate(context, end) { end = it } }) {
                        Text("End: ${end.displayDate()}")
                    }
                    if (start > end) Text("End date must follow the start date.", color = MaterialTheme.colorScheme.error)
                }
            },
            confirmButton = {
                TextButton(enabled = start <= end, onClick = {
                    onSelect(DateSelection(DatePreset.CUSTOM, start, end))
                    custom = false
                }) { Text("Apply") }
            },
            dismissButton = { TextButton(onClick = { custom = false }) { Text("Cancel") } },
        )
    }
}

fun pickDate(context: android.content.Context, initial: LocalDate, picked: (LocalDate) -> Unit) {
    DatePickerDialog(
        context,
        { _, year, month, day -> picked(LocalDate.of(year, month + 1, day)) },
        initial.year,
        initial.monthValue - 1,
        initial.dayOfMonth,
    ).show()
}

val DateSelectionSaver = androidx.compose.runtime.saveable.listSaver<DateSelection, String>(
    save = { listOf(it.preset.name, it.start?.toString().orEmpty(), it.end?.toString().orEmpty()) },
    restore = { parts ->
        DateSelection(
            DatePreset.valueOf(parts[0]),
            parts[1].takeIf(String::isNotEmpty)?.let(LocalDate::parse),
            parts[2].takeIf(String::isNotEmpty)?.let(LocalDate::parse),
        )
    },
)
