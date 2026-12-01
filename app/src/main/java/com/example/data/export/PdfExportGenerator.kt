package com.example.data.export

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.example.domain.model.AppLanguage
import com.example.domain.model.CurrencyOption
import com.example.domain.model.DateFormatPattern
import com.example.domain.model.Formatting
import com.example.domain.model.PersonWithBalance
import com.example.domain.model.ReportSummary
import com.example.domain.model.TransactionDetails
import com.example.domain.model.TransactionType
import java.io.OutputStream

object PdfExportGenerator {

    private const val PAGE_WIDTH = 595
    private const val PAGE_HEIGHT = 842
    private const val MARGIN = 36f

    fun writeFinancialReportPdf(
        outputStream: OutputStream,
        report: ReportSummary,
        currency: CurrencyOption,
        dateFormat: DateFormatPattern,
        language: AppLanguage
    ) {
        val doc = PdfDocument()
        val titlePaint = Paint().apply {
            color = Color.rgb(14, 83, 65)
            textSize = 18f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val subtitlePaint = Paint().apply {
            color = Color.rgb(81, 99, 92)
            textSize = 10.5f
            isAntiAlias = true
        }
        val sectionPaint = Paint().apply {
            color = Color.rgb(16, 32, 26)
            textSize = 12.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val bodyPaint = Paint().apply {
            color = Color.rgb(30, 41, 37)
            textSize = 9.5f
            isAntiAlias = true
        }
        val boldBodyPaint = Paint().apply {
            color = Color.rgb(16, 32, 26)
            textSize = 9.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val linePaint = Paint().apply {
            color = Color.rgb(210, 219, 214)
            strokeWidth = 1f
        }
        val headerBgPaint = Paint().apply {
            color = Color.rgb(233, 239, 236)
        }

        var pageNum = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNum).create())
        var canvas = page.canvas
        var y = 44f

        fun newPage() {
            doc.finishPage(page)
            pageNum++
            page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNum).create())
            canvas = page.canvas
            y = 44f
        }

        fun ensureSpace(needed: Float) {
            if (y + needed > PAGE_HEIGHT - 36f) {
                newPage()
            }
        }

        // Title Header
        canvas.drawText("My Personal Hisab — Financial Report", MARGIN, y, titlePaint)
        y += 18f
        val periodText =
            "${report.period.name} | ${Formatting.formatDate(report.startMillis, dateFormat)} to ${Formatting.formatDate(report.endMillis, dateFormat)}"
        canvas.drawText(periodText, MARGIN, y, subtitlePaint)
        y += 12f
        canvas.drawLine(MARGIN, y, PAGE_WIDTH - MARGIN, y, linePaint)
        y += 20f

        // Key Summary
        canvas.drawText("Summary", MARGIN, y, sectionPaint)
        y += 16f
        val summaryRows = listOf(
            "Total Income" to Formatting.formatCurrency(report.totalIncomePaise, currency),
            "Total Expenses" to Formatting.formatCurrency(report.totalExpensePaise, currency),
            "Net Savings" to Formatting.formatCurrency(report.netSavingsPaise, currency),
            "Loan Given / Collected" to "${Formatting.formatCurrency(report.loanGivenPaise, currency)} / ${Formatting.formatCurrency(report.loanCollectedPaise, currency)}",
            "Loan Received / Repaid" to "${Formatting.formatCurrency(report.loanReceivedPaise, currency)} / ${Formatting.formatCurrency(report.loanRepaidPaise, currency)}"
        )
        summaryRows.forEach { (k, v) ->
            canvas.drawText(k, MARGIN, y, bodyPaint)
            canvas.drawText(v, 360f, y, boldBodyPaint)
            y += 15f
        }
        y += 10f

        // Account Balances
        ensureSpace(60f)
        canvas.drawText("Account Balances", MARGIN, y, sectionPaint)
        y += 16f
        report.accountSummaries.forEach { acc ->
            ensureSpace(18f)
            canvas.drawText("${acc.account.name} (${acc.account.type.name})", MARGIN, y, bodyPaint)
            canvas.drawText(Formatting.formatCurrency(acc.currentBalancePaise, currency), 360f, y, boldBodyPaint)
            y += 15f
        }
        y += 10f

        // Expense Categories
        if (report.expenseByCategory.isNotEmpty()) {
            ensureSpace(60f)
            canvas.drawText("Expense Breakdown by Category", MARGIN, y, sectionPaint)
            y += 16f
            report.expenseByCategory.forEach { cat ->
                ensureSpace(18f)
                val catName = if (language == AppLanguage.HINDI) cat.nameHi else cat.nameEn
                canvas.drawText(
                    "$catName (${String.format("%.1f", cat.percentage)}%)",
                    MARGIN,
                    y,
                    bodyPaint
                )
                canvas.drawText(Formatting.formatCurrency(cat.amountPaise, currency), 360f, y, boldBodyPaint)
                y += 15f
            }
            y += 10f
        }

        // Transactions Table
        ensureSpace(50f)
        canvas.drawText("Transactions (${report.transactions.size})", MARGIN, y, sectionPaint)
        y += 14f
        canvas.drawRect(MARGIN, y, PAGE_WIDTH - MARGIN, y + 18f, headerBgPaint)
        canvas.drawText("Date", MARGIN + 4f, y + 12f, boldBodyPaint)
        canvas.drawText("Type", 108f, y + 12f, boldBodyPaint)
        canvas.drawText("Category / Party", 195f, y + 12f, boldBodyPaint)
        canvas.drawText("Account", 355f, y + 12f, boldBodyPaint)
        canvas.drawText("Amount", 475f, y + 12f, boldBodyPaint)
        y += 26f

        report.transactions.forEach { item ->
            ensureSpace(20f)
            val tx = item.transaction
            val label = item.category?.localizedName(language)
                ?: item.personName
                ?: tx.description.ifBlank { tx.sourceOrParty }
            canvas.drawText(Formatting.formatDate(tx.dateMillis, dateFormat), MARGIN + 4f, y, bodyPaint)
            canvas.drawText(tx.type.name.take(12), 108f, y, bodyPaint)
            canvas.drawText(label.take(26), 195f, y, bodyPaint)
            canvas.drawText(item.accountName.take(18), 355f, y, bodyPaint)
            canvas.drawText(Formatting.formatCurrency(tx.amountPaise, currency), 475f, y, boldBodyPaint)
            y += 15f
        }

        doc.finishPage(page)
        doc.writeTo(outputStream)
        doc.close()
    }

    fun writeUdharPersonStatementPdf(
        outputStream: OutputStream,
        personWithBalance: PersonWithBalance,
        transactions: List<TransactionDetails>,
        currency: CurrencyOption,
        dateFormat: DateFormatPattern
    ) {
        val doc = PdfDocument()
        val titlePaint = Paint().apply {
            color = Color.rgb(14, 83, 65)
            textSize = 17f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val bodyPaint = Paint().apply {
            color = Color.rgb(30, 41, 37)
            textSize = 10f
            isAntiAlias = true
        }
        val boldPaint = Paint().apply {
            color = Color.rgb(16, 32, 26)
            textSize = 10f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val linePaint = Paint().apply {
            color = Color.rgb(210, 219, 214)
            strokeWidth = 1f
        }

        var pageNum = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNum).create())
        var canvas: Canvas = page.canvas
        var y = 44f

        fun ensureSpace(needed: Float) {
            if (y + needed > PAGE_HEIGHT - 36f) {
                doc.finishPage(page)
                pageNum++
                page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNum).create())
                canvas = page.canvas
                y = 44f
            }
        }

        val p = personWithBalance.person
        canvas.drawText("Udhar Khata Statement — ${p.name}", MARGIN, y, titlePaint)
        y += 18f
        if (p.mobileNumber.isNotBlank()) {
            canvas.drawText("Mobile: ${p.mobileNumber}", MARGIN, y, bodyPaint)
            y += 14f
        }
        if (p.address.isNotBlank()) {
            canvas.drawText("Address: ${p.address}", MARGIN, y, bodyPaint)
            y += 14f
        }
        canvas.drawLine(MARGIN, y, PAGE_WIDTH - MARGIN, y, linePaint)
        y += 18f

        val status = when {
            personWithBalance.currentOutstandingPaise > 0 ->
                "Lena Hai (To Receive): ${Formatting.formatCurrency(personWithBalance.currentOutstandingPaise, currency)}"
            personWithBalance.currentOutstandingPaise < 0 ->
                "Dena Hai (To Pay): ${Formatting.formatCurrency(personWithBalance.absoluteOutstandingPaise, currency)}"
            else -> "Settled (Nil Balance)"
        }
        canvas.drawText("Current Status: $status", MARGIN, y, boldPaint)
        y += 16f
        canvas.drawText(
            "Opening: ${Formatting.formatCurrency(p.openingBalancePaise, currency)} | Given: ${Formatting.formatCurrency(personWithBalance.moneyGivenPaise, currency)} | Collected: ${Formatting.formatCurrency(personWithBalance.moneyReceivedPaise, currency)}",
            MARGIN,
            y,
            bodyPaint
        )
        y += 14f
        canvas.drawText(
            "Taken: ${Formatting.formatCurrency(personWithBalance.moneyTakenPaise, currency)} | Repaid: ${Formatting.formatCurrency(personWithBalance.moneyPaidPaise, currency)}",
            MARGIN,
            y,
            bodyPaint
        )
        y += 20f
        canvas.drawLine(MARGIN, y, PAGE_WIDTH - MARGIN, y, linePaint)
        y += 18f

        canvas.drawText("Date", MARGIN, y, boldPaint)
        canvas.drawText("Type", 125f, y, boldPaint)
        canvas.drawText("Account / Notes", 240f, y, boldPaint)
        canvas.drawText("Amount", 465f, y, boldPaint)
        y += 16f

        transactions.forEach { item ->
            ensureSpace(18f)
            val tx = item.transaction
            val typeLabel = when (tx.type) {
                TransactionType.LOAN_GIVEN -> "Given (Lena)"
                TransactionType.LOAN_COLLECTION -> "Collected"
                TransactionType.LOAN_RECEIVED -> "Taken (Dena)"
                TransactionType.LOAN_REPAYMENT -> "Repaid"
                else -> tx.type.name
            }
            val desc = tx.notes.ifBlank { tx.description.ifBlank { item.accountName } }
            canvas.drawText(Formatting.formatDate(tx.dateMillis, dateFormat), MARGIN, y, bodyPaint)
            canvas.drawText(typeLabel, 125f, y, bodyPaint)
            canvas.drawText("${item.accountName} - $desc".take(36), 240f, y, bodyPaint)
            canvas.drawText(Formatting.formatCurrency(tx.amountPaise, currency), 465f, y, boldPaint)
            y += 15f
        }

        doc.finishPage(page)
        doc.writeTo(outputStream)
        doc.close()
    }
}
