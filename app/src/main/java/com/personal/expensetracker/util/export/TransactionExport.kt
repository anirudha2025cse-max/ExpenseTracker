package com.personal.expensetracker.util.export

import com.personal.expensetracker.domain.DateSelection
import com.personal.expensetracker.domain.Transaction
import com.personal.expensetracker.domain.TransactionType
import com.personal.expensetracker.domain.displayDate
import com.personal.expensetracker.domain.localTime
import java.io.OutputStream
import java.math.BigDecimal
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

enum class ExportFormat(val extension: String, val mimeType: String) {
    XLSX("xlsx", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"),
    CSV("csv", "text/csv"),
}

object TransactionExport {
    private val columns = listOf("Date", "Time", "Transaction Type", "Payment Method", "Purpose", "Amount (INR)")
    private val timeFormat = DateTimeFormatter.ofPattern("hh:mm a", Locale.forLanguageTag("en-IN"))

    fun write(
        output: OutputStream,
        format: ExportFormat,
        transactions: List<Transaction>,
        dates: DateSelection,
        zone: ZoneId = ZoneId.systemDefault(),
        today: LocalDate = LocalDate.now(zone),
    ) {
        val records = dates.filter(transactions, zone, today)
            .sortedWith(compareByDescending<Transaction> { it.timestamp }.thenByDescending { it.id })
        when (format) {
            ExportFormat.CSV -> writeCsv(output, records, zone)
            ExportFormat.XLSX -> writeXlsx(output, records, zone)
        }
    }

    private fun row(transaction: Transaction, zone: ZoneId): List<String> {
        val time = transaction.timestamp.localTime(zone)
        return listOf(
            time.toLocalDate().displayDate(),
            time.format(timeFormat),
            if (transaction.type == TransactionType.EXPENSE) "Expense" else "Received",
            transaction.method.label,
            transaction.description,
            BigDecimal.valueOf(transaction.amount, 2).toPlainString(),
        )
    }

    private fun writeCsv(output: OutputStream, records: List<Transaction>, zone: ZoneId) {
        output.bufferedWriter(Charsets.UTF_8).use { writer ->
            writer.write("\uFEFF")
            fun writeRow(fields: List<String>) {
                writer.write(fields.joinToString(",") { "\"" + it.replace("\"", "\"\"") + "\"" })
                writer.write("\r\n")
            }
            writeRow(columns)
            records.forEach { record ->
                val fields = row(record, zone).toMutableList()
                fields[4] = spreadsheetSafeText(fields[4])
                writeRow(fields)
            }
        }
    }

    private fun spreadsheetSafeText(text: String): String {
        val first = text.firstOrNull()
        val significant = text.firstOrNull {
            !it.isWhitespace() && !it.isISOControl() && Character.getType(it) != Character.FORMAT.toInt()
        }
        return if (first == '\t' || first == '\r' || first == '\n' ||
            significant in listOf('=', '+', '-', '@', '\uFF1D', '\uFF0B', '\uFF0D', '\uFF20')
        ) "'$text" else text
    }

    private fun writeXlsx(output: OutputStream, records: List<Transaction>, zone: ZoneId) {
        require(records.size < 1_048_576) { "Choose a shorter export period for Excel." }
        ZipOutputStream(output).use { zip ->
            fun entry(path: String, contents: String) {
                zip.putNextEntry(ZipEntry(path))
                zip.write(contents.toByteArray(Charsets.UTF_8))
                zip.closeEntry()
            }
            entry("[Content_Types].xml", """
                <Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
                  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
                  <Default Extension="xml" ContentType="application/xml"/>
                  <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
                  <Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
                </Types>
            """.trimIndent())
            entry("_rels/.rels", """
                <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
                  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
                </Relationships>
            """.trimIndent())
            entry("xl/workbook.xml", """
                <workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"
                          xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
                  <sheets><sheet name="Transactions" sheetId="1" r:id="rId1"/></sheets>
                </workbook>
            """.trimIndent())
            entry("xl/_rels/workbook.xml.rels", """
                <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
                  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
                </Relationships>
            """.trimIndent())
            zip.putNextEntry(ZipEntry("xl/worksheets/sheet1.xml"))
            val writer = zip.bufferedWriter(Charsets.UTF_8)
            writer.write("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><sheetData>""")
            fun writeRow(index: Int, fields: List<String>, numericAmount: Boolean) {
                writer.write("<row r=\"$index\">")
                fields.forEachIndexed { column, value ->
                    val reference = "${'A' + column}$index"
                    if (column == 5 && numericAmount && value.count(Char::isDigit) <= 15) {
                        writer.write("<c r=\"$reference\"><v>$value</v></c>")
                    } else {
                        require(value.length <= 32_767) { "A description is too long for Excel. Try CSV." }
                        writer.write("<c r=\"$reference\" t=\"inlineStr\"><is><t xml:space=\"preserve\">")
                        writer.write(escapeXml(value))
                        writer.write("</t></is></c>")
                    }
                }
                writer.write("</row>")
            }
            writeRow(1, columns, numericAmount = false)
            records.forEachIndexed { index, record -> writeRow(index + 2, row(record, zone), numericAmount = true) }
            writer.write("</sheetData></worksheet>")
            writer.flush()
            zip.closeEntry()
        }
    }

    private fun escapeXml(value: String): String = buildString {
        var offset = 0
        while (offset < value.length) {
            val point = value.codePointAt(offset)
            offset += Character.charCount(point)
            when (point) {
                '&'.code -> append("&amp;")
                '<'.code -> append("&lt;")
                '>'.code -> append("&gt;")
                '\r'.code -> append("&#13;")
                9, 10, in 32..0xD7FF, in 0xE000..0xFFFD, in 0x10000..0x10FFFF -> appendCodePoint(point)
                else -> append('\uFFFD')
            }
        }
    }
}
