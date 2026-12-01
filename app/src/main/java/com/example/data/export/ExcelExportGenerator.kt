package com.example.data.export

import com.example.domain.model.AppLanguage
import com.example.domain.model.CurrencyOption
import com.example.domain.model.DateFormatPattern
import com.example.domain.model.Formatting
import com.example.domain.model.ReportSummary
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Pure Kotlin OOXML (.xlsx) workbook generator producing multi-sheet Excel workbooks
 * compatible with Microsoft Excel, Google Sheets, and WPS Office.
 */
object ExcelExportGenerator {

    private sealed class CellValue {
        data class Text(val value: String) : CellValue()
        data class Number(val value: Double) : CellValue()
    }

    private data class SheetSpec(
        val name: String,
        val rows: List<List<CellValue>>
    )

    fun writeFinancialReportXlsx(
        outputStream: OutputStream,
        report: ReportSummary,
        currency: CurrencyOption,
        dateFormat: DateFormatPattern,
        language: AppLanguage
    ) {
        val summarySheet = SheetSpec(
            name = "Summary",
            rows = listOf(
                listOf(CellValue.Text("My Personal Hisab Financial Report")),
                listOf(
                    CellValue.Text("Period"),
                    CellValue.Text(report.period.name),
                    CellValue.Text("From"),
                    CellValue.Text(Formatting.formatDate(report.startMillis, dateFormat)),
                    CellValue.Text("To"),
                    CellValue.Text(Formatting.formatDate(report.endMillis, dateFormat))
                ),
                listOf(CellValue.Text("Metric"), CellValue.Text("Amount (${currency.code})")),
                listOf(CellValue.Text("Total Income"), CellValue.Number(report.totalIncomePaise / 100.0)),
                listOf(CellValue.Text("Total Expenses"), CellValue.Number(report.totalExpensePaise / 100.0)),
                listOf(CellValue.Text("Net Savings"), CellValue.Number(report.netSavingsPaise / 100.0)),
                listOf(CellValue.Text("Loan Given"), CellValue.Number(report.loanGivenPaise / 100.0)),
                listOf(CellValue.Text("Loan Collected"), CellValue.Number(report.loanCollectedPaise / 100.0)),
                listOf(CellValue.Text("Loan Received"), CellValue.Number(report.loanReceivedPaise / 100.0)),
                listOf(CellValue.Text("Loan Repaid"), CellValue.Number(report.loanRepaidPaise / 100.0)),
                listOf(CellValue.Text("Opening Cash Flow"), CellValue.Number(report.cashFlow.openingCashFlowPaise / 100.0)),
                listOf(CellValue.Text("Closing Balance"), CellValue.Number(report.cashFlow.closingBalancePaise / 100.0))
            )
        )

        val txRows = mutableListOf<List<CellValue>>(
            listOf(
                CellValue.Text("ID"),
                CellValue.Text("Date"),
                CellValue.Text("Type"),
                CellValue.Text("Amount (${currency.code})"),
                CellValue.Text("Account"),
                CellValue.Text("To Account"),
                CellValue.Text("Category"),
                CellValue.Text("Person / Party"),
                CellValue.Text("Payment Method"),
                CellValue.Text("Description"),
                CellValue.Text("Notes")
            )
        )
        report.transactions.forEach { d ->
            val tx = d.transaction
            txRows.add(
                listOf(
                    CellValue.Text(tx.id),
                    CellValue.Text(Formatting.formatDate(tx.dateMillis, dateFormat)),
                    CellValue.Text(tx.type.name),
                    CellValue.Number(tx.amountPaise / 100.0),
                    CellValue.Text(d.accountName),
                    CellValue.Text(d.toAccountName.orEmpty()),
                    CellValue.Text(d.category?.localizedName(language).orEmpty()),
                    CellValue.Text(d.personName ?: tx.sourceOrParty),
                    CellValue.Text(tx.paymentMethod.name),
                    CellValue.Text(tx.description),
                    CellValue.Text(tx.notes)
                )
            )
        }

        val accountRows = mutableListOf<List<CellValue>>(
            listOf(
                CellValue.Text("Account Name"),
                CellValue.Text("Type"),
                CellValue.Text("Opening Balance"),
                CellValue.Text("Period Credit"),
                CellValue.Text("Period Debit"),
                CellValue.Text("Balance")
            )
        )
        report.accountSummaries.forEach { a ->
            accountRows.add(
                listOf(
                    CellValue.Text(a.account.name),
                    CellValue.Text(a.account.type.name),
                    CellValue.Number(a.account.openingBalancePaise / 100.0),
                    CellValue.Number(a.totalCreditPaise / 100.0),
                    CellValue.Number(a.totalDebitPaise / 100.0),
                    CellValue.Number(a.currentBalancePaise / 100.0)
                )
            )
        }

        val udharRows = mutableListOf<List<CellValue>>(
            listOf(
                CellValue.Text("Person Name"),
                CellValue.Text("Mobile"),
                CellValue.Text("Opening Balance"),
                CellValue.Text("Given"),
                CellValue.Text("Collected"),
                CellValue.Text("Taken"),
                CellValue.Text("Repaid"),
                CellValue.Text("Current Outstanding (+Lena / -Dena)")
            )
        )
        report.personSummaries.forEach { p ->
            udharRows.add(
                listOf(
                    CellValue.Text(p.person.name),
                    CellValue.Text(p.person.mobileNumber),
                    CellValue.Number(p.person.openingBalancePaise / 100.0),
                    CellValue.Number(p.moneyGivenPaise / 100.0),
                    CellValue.Number(p.moneyReceivedPaise / 100.0),
                    CellValue.Number(p.moneyTakenPaise / 100.0),
                    CellValue.Number(p.moneyPaidPaise / 100.0),
                    CellValue.Number(p.currentOutstandingPaise / 100.0)
                )
            )
        }

        val savingsRows = mutableListOf<List<CellValue>>(
            listOf(
                CellValue.Text("Goal Name"),
                CellValue.Text("Target Amount"),
                CellValue.Text("Saved Amount"),
                CellValue.Text("Remaining Amount"),
                CellValue.Text("Progress %")
            )
        )
        report.savingsGoals.forEach { g ->
            savingsRows.add(
                listOf(
                    CellValue.Text(g.name),
                    CellValue.Number(g.targetAmountPaise / 100.0),
                    CellValue.Number(g.savedAmountPaise / 100.0),
                    CellValue.Number(g.remainingAmountPaise / 100.0),
                    CellValue.Number(g.progressPercent.toDouble())
                )
            )
        }

        writeWorkbook(
            outputStream = outputStream,
            sheets = listOf(
                summarySheet,
                SheetSpec("Transactions", txRows),
                SheetSpec("Accounts", accountRows),
                SheetSpec("Udhar Khata", udharRows),
                SheetSpec("Savings Goals", savingsRows)
            )
        )
    }

    private fun writeWorkbook(outputStream: OutputStream, sheets: List<SheetSpec>) {
        ZipOutputStream(outputStream).use { zip ->
            writeEntry(zip, "[Content_Types].xml", contentTypesXml(sheets.size))
            writeEntry(zip, "_rels/.rels", rootRelsXml())
            writeEntry(zip, "xl/workbook.xml", workbookXml(sheets))
            writeEntry(zip, "xl/_rels/workbook.xml.rels", workbookRelsXml(sheets.size))
            writeEntry(zip, "xl/styles.xml", stylesXml())
            sheets.forEachIndexed { index, sheet ->
                writeEntry(zip, "xl/worksheets/sheet${index + 1}.xml", sheetXml(sheet.rows))
            }
        }
    }

    private fun writeEntry(zip: ZipOutputStream, name: String, content: String) {
        zip.putNextEntry(ZipEntry(name))
        zip.write(content.toByteArray(Charsets.UTF_8))
        zip.closeEntry()
    }

    private fun contentTypesXml(sheetCount: Int): String = buildString {
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        append("""<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">""")
        append("""<Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>""")
        append("""<Default Extension="xml" ContentType="application/xml"/>""")
        append("""<Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>""")
        append("""<Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>""")
        for (i in 1..sheetCount) {
            append("""<Override PartName="/xl/worksheets/sheet$i.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>""")
        }
        append("""</Types>""")
    }

    private fun rootRelsXml(): String =
        """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""" +
            """<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">""" +
            """<Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>""" +
            """</Relationships>"""

    private fun workbookXml(sheets: List<SheetSpec>): String = buildString {
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        append("""<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">""")
        append("""<sheets>""")
        sheets.forEachIndexed { idx, s ->
            append("""<sheet name="${escapeXml(s.name.take(31))}" sheetId="${idx + 1}" r:id="rId${idx + 1}"/>""")
        }
        append("""</sheets></workbook>""")
    }

    private fun workbookRelsXml(sheetCount: Int): String = buildString {
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        append("""<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">""")
        for (i in 1..sheetCount) {
            append("""<Relationship Id="rId$i" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet$i.xml"/>""")
        }
        append("""<Relationship Id="rId${sheetCount + 1}" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>""")
        append("""</Relationships>""")
    }

    private fun stylesXml(): String =
        """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""" +
            """<styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">""" +
            """<fonts count="2"><font><sz val="11"/><name val="Calibri"/></font><font><b/><sz val="11"/><name val="Calibri"/></font></fonts>""" +
            """<fills count="2"><fill><patternFill patternType="none"/></fill><fill><patternFill patternType="gray125"/></fill></fills>""" +
            """<borders count="1"><border><left/><right/><top/><bottom/><diagonal/></border></borders>""" +
            """<cellStyleXfs count="1"><xf numFmtId="0" fontId="0" fillId="0" borderId="0"/></cellStyleXfs>""" +
            """<cellXfs count="2"><xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0"/><xf numFmtId="0" fontId="1" fillId="0" borderId="0" xfId="0" applyFont="1"/></cellXfs>""" +
            """</styleSheet>"""

    private fun sheetXml(rows: List<List<CellValue>>): String = buildString {
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><sheetData>""")
        rows.forEachIndexed { rIdx, row ->
            val rNum = rIdx + 1
            val styleAttr = if (rIdx == 0) """ s="1"""" else ""
            append("""<row r="$rNum">""")
            row.forEachIndexed { cIdx, cell ->
                val ref = "${colLetter(cIdx)}$rNum"
                when (cell) {
                    is CellValue.Text -> {
                        append("""<c r="$ref"$styleAttr t="inlineStr"><is><t>${escapeXml(cell.value)}</t></is></c>""")
                    }
                    is CellValue.Number -> {
                        append("""<c r="$ref"$styleAttr><v>${cell.value}</v></c>""")
                    }
                }
            }
            append("""</row>""")
        }
        append("""</sheetData></worksheet>""")
    }

    private fun colLetter(index: Int): String {
        var n = index
        val sb = StringBuilder()
        while (n >= 0) {
            sb.append(('A'.code + (n % 26)).toChar())
            n = (n / 26) - 1
        }
        return sb.reverse().toString()
    }

    private fun escapeXml(raw: String): String = raw
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&apos;")
}
