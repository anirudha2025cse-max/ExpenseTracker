package com.personal.expensetracker.util.export

import com.personal.expensetracker.domain.DatePreset
import com.personal.expensetracker.domain.DateSelection
import com.personal.expensetracker.domain.PaymentMethod
import com.personal.expensetracker.domain.Transaction
import com.personal.expensetracker.domain.TransactionType
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.time.LocalDate
import java.time.ZoneId
import java.util.zip.ZipInputStream
import javax.xml.parsers.DocumentBuilderFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TransactionExportTest {
    private val zone = ZoneId.of("Asia/Kolkata")
    private val sunday = LocalDate.of(2024, 2, 25)

    private fun item(description: String, date: LocalDate = sunday, amount: Long = 125050) =
        Transaction(amount = amount, description = description, method = PaymentMethod.UPI,
            type = TransactionType.EXPENSE, timestamp = date.atTime(12, 30).atZone(zone).toInstant().toEpochMilli())

    private fun export(format: ExportFormat, records: List<Transaction>, dates: DateSelection): ByteArray =
        ByteArrayOutputStream().also { TransactionExport.write(it, format, records, dates, zone, sunday) }.toByteArray()

    @Test fun csvEscapesAndFiltersTheSundayWeek() {
        val quoted = item("  =1, \"tea\"\nnext")
        val csv = export(ExportFormat.CSV, listOf(item("Previous Saturday", sunday.minusDays(1)), quoted),
            DateSelection(DatePreset.WEEK)).toString(Charsets.UTF_8)
        assertTrue(csv.startsWith("\uFEFF\"Date\",\"Time\",\"Transaction Type\",\"Payment Method\",\"Purpose\",\"Amount (INR)\"\r\n"))
        assertTrue(csv.contains("\"'  =1, \"\"tea\"\"\nnext\",\"1250.50\""))
        assertFalse(csv.contains("Previous Saturday"))
    }

    @Test fun xlsxUsesTypedCellsAndPreservesLongAmountsAndSpecialCharacters() {
        val bytes = export(ExportFormat.XLSX, listOf(
            item("=<Tea & coffee>"), item("Large amount", sunday.minusDays(1), Long.MAX_VALUE),
        ), DateSelection(DatePreset.ALL))
        val entries = mutableMapOf<String, ByteArray>()
        ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                entries[entry.name] = zip.readBytes()
                zip.closeEntry()
            }
        }
        assertEquals(5, entries.size)
        val parser = DocumentBuilderFactory.newInstance().newDocumentBuilder()
        val worksheet = parser.parse(ByteArrayInputStream(entries.getValue("xl/worksheets/sheet1.xml")))
        val cells = worksheet.getElementsByTagName("c")
        assertEquals(18, cells.length)
        assertEquals("=<Tea & coffee>", cells.item(10).textContent)
        assertEquals("1250.50", cells.item(11).textContent)
        assertEquals("92233720368547758.07", cells.item(17).textContent)
        assertEquals(0, worksheet.getElementsByTagName("f").length)
    }
}
