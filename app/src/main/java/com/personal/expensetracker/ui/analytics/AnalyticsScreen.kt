package com.personal.expensetracker.ui.analytics

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.personal.expensetracker.domain.*
import com.personal.expensetracker.ui.LedgerUiState
import com.personal.expensetracker.ui.components.*
import com.personal.expensetracker.ui.theme.incomingColor
import java.math.BigInteger
import java.text.NumberFormat

@Composable
fun AnalyticsScreen(state: LedgerUiState) {
    var dates by rememberSaveable(stateSaver = DateSelectionSaver) {
        mutableStateOf(DateSelection(DatePreset.MONTH))
    }
    val summary = dates.filter(state.transactions).summarize()
    val trend = dates.spendingTrend(state.transactions)
    ScreenColumn("Analytics") {
        DateRangePicker(dates) { dates = it }
        Panel(Modifier.fillMaxWidth()) {
            SectionTitle("Total expenditure")
            Text(formatInr(summary.spent), style = MaterialTheme.typography.headlineLarge)
        }
        Panel(Modifier.fillMaxWidth()) {
            SectionTitle("Payment methods")
            PaymentChart(summary, state.dark)
        }
        Panel(Modifier.fillMaxWidth()) {
            SectionTitle("Spending trend")
            TrendChart(trend)
        }
        Panel(Modifier.fillMaxWidth()) {
            SectionTitle("UPI summary")
            LabeledValue("Money received", "+" + formatInr(summary.received), incomingColor(state.dark))
            LabeledValue("Money spent", "-" + formatInr(summary.upiSpent), MaterialTheme.colorScheme.error)
            LabeledValue("Net UPI activity", (if (summary.upiNet.signum() > 0) "+" else "") + formatInr(summary.upiNet))
            Text("Net UPI activity reflects recorded payments only. Check your bank for your actual balance.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun PaymentChart(summary: PeriodSummary, dark: Boolean) {
    var active by rememberSaveable { mutableStateOf<PaymentMethod?>(null) }
    val shades = if (dark) listOf(Color(0xFFF5F5F5), Color(0xFFABABAB), Color(0xFF777777))
        else listOf(Color(0xFF262626), Color(0xFF666666), Color(0xFF999999))
    val track = MaterialTheme.colorScheme.outlineVariant
    val total = summary.spent
    fun fraction(amount: BigInteger) = if (total.signum() == 0) 0.0 else amount.toDouble() / total.toDouble()
    val visibleAmount = active?.let { summary.spending.getValue(it) } ?: total

    Box(Modifier.fillMaxWidth().height(228.dp), contentAlignment = Alignment.Center) {
        Canvas(
            Modifier.size(212.dp).semantics { contentDescription = "Spending by payment method" },
        ) {
            val stroke = 18.dp.toPx()
            val inset = stroke / 2
            val ring = Size(size.width - stroke, size.height - stroke)
            val topLeft = Offset(inset, inset)
            drawArc(track, 0f, 360f, false, topLeft, ring, style = Stroke(stroke))
            var start = -90f
            PaymentMethod.entries.forEachIndexed { index, method ->
                val sweep = (fraction(summary.spending.getValue(method)) * 360).toFloat()
                if (sweep > 0f) {
                    val alpha = if (active == null || active == method) 1f else 0.25f
                    drawArc(shades[index], start, sweep, false, topLeft, ring, alpha = alpha, style = Stroke(stroke))
                }
                start += sweep
            }
        }
        Column(Modifier.width(148.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(active?.label ?: "Total", style = MaterialTheme.typography.labelMedium)
            Text(formatInr(visibleAmount), textAlign = TextAlign.Center, style = MaterialTheme.typography.titleMedium)
        }
    }
    if (total.signum() == 0) Text("No expenditure in this period.")
    val percent = NumberFormat.getPercentInstance().apply { maximumFractionDigits = 1 }
    PaymentMethod.entries.forEachIndexed { index, method ->
        val amount = summary.spending.getValue(method)
        Row(
            Modifier.fillMaxWidth().semantics { selected = active == method }
                .clickable(role = Role.Button) { active = if (active == method) null else method }
                .padding(vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Canvas(Modifier.size(12.dp)) { drawCircle(shades[index]) }
            Text(method.label, Modifier.weight(1f))
            Column(horizontalAlignment = Alignment.End) {
                Text(formatInr(amount))
                Text(percent.format(fraction(amount)), style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
private fun TrendChart(buckets: List<SpendingBucket>) {
    if (buckets.isEmpty()) {
        Text("No expenditure in this period.")
        return
    }

    var highlighted by rememberSaveable { mutableStateOf<String?>(null) }
    val peak = buckets.maxOf { it.amount }
    val ink = MaterialTheme.colorScheme.primary
    val track = MaterialTheme.colorScheme.outlineVariant
    val chosen = buckets.firstOrNull { it.label == highlighted }
    if (chosen != null) LabeledValue(chosen.label, formatInr(chosen.amount))
    else if (peak.signum() != 0) LabeledValue("Highest period", formatInr(peak))
    else Text("No expenditure in this period.")

    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        buckets.forEach { bucket ->
            val fraction = if (peak.signum() == 0) 0f else (bucket.amount.toDouble() / peak.toDouble()).toFloat()
            Column(
                Modifier.width(if (buckets.size == 7) 40.dp else 50.dp)
                    .semantics {
                        contentDescription = bucket.label + ", " + formatInr(bucket.amount)
                        selected = highlighted == bucket.label
                    }
                    .clickable(role = Role.Button) { highlighted = bucket.label },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Canvas(Modifier.width(20.dp).height(112.dp)) {
                    val height = (size.height * fraction).coerceAtLeast(1.dp.toPx())
                    val shade = if (highlighted == null || highlighted == bucket.label) ink else ink.copy(alpha = 0.45f)
                    drawRoundRect(
                        color = if (fraction > 0f) shade else track,
                        topLeft = Offset(0f, size.height - height),
                        size = Size(size.width, height),
                        cornerRadius = CornerRadius(2.dp.toPx()),
                    )
                }
                Text(bucket.label, textAlign = TextAlign.Center, style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}
