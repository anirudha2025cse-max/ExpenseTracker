package com.personal.expensetracker.ui.settings

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.personal.expensetracker.domain.DatePreset
import com.personal.expensetracker.domain.DateSelection
import com.personal.expensetracker.ui.LedgerUiState
import com.personal.expensetracker.ui.LedgerViewModel
import com.personal.expensetracker.ui.SaveResult
import com.personal.expensetracker.ui.components.DateRangePicker
import com.personal.expensetracker.ui.components.DateSelectionSaver
import com.personal.expensetracker.ui.components.Panel
import com.personal.expensetracker.ui.components.SectionTitle
import com.personal.expensetracker.util.export.ExportFormat
import java.time.LocalDate

@Composable
fun ExportPanel(state: LedgerUiState, model: LedgerViewModel, notify: (String) -> Unit) {
    var dates by rememberSaveable(stateSaver = DateSelectionSaver) {
        mutableStateOf(DateSelection(DatePreset.ALL))
    }
    fun export(uri: Uri?, format: ExportFormat) {
        if (uri != null) model.export(uri, format, dates) { result ->
            when (result) {
                SaveResult.Done -> notify("Export saved.")
                is SaveResult.Failed -> notify(result.message)
                SaveResult.ConfirmNegative -> Unit
            }
        }
    }

    val csv = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(ExportFormat.CSV.mimeType)) {
        export(it, ExportFormat.CSV)
    }
    val xlsx = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(ExportFormat.XLSX.mimeType)) {
        export(it, ExportFormat.XLSX)
    }

    Panel(Modifier.fillMaxWidth()) {
        SectionTitle("Export transactions")
        DateRangePicker(dates) { dates = it }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(enabled = !state.saving && !state.loading, onClick = {
                csv.launch("expense-tracker-${LocalDate.now()}.csv")
            }) { Text("CSV") }
            OutlinedButton(enabled = !state.saving && !state.loading, onClick = {
                xlsx.launch("expense-tracker-${LocalDate.now()}.xlsx")
            }) { Text("Excel") }
        }
    }
}
