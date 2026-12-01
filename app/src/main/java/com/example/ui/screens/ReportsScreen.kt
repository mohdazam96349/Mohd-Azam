package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.TableView
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.AppPreferences
import com.example.domain.model.AppLanguage
import com.example.domain.model.Formatting
import com.example.domain.model.ReportPeriod
import com.example.domain.model.ReportSummary
import com.example.domain.model.ReportTab
import com.example.domain.model.TransactionType
import com.example.localization.LocalStrings
import com.example.ui.components.ExpensePieChart
import com.example.ui.components.HisabDatePickerDialog
import com.example.ui.components.IncomeVsExpenseBarChart
import com.example.ui.components.TransactionRowCard
import com.example.ui.theme.ExpenseRed
import com.example.ui.theme.IncomeGreen
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.PayableOrange
import com.example.ui.theme.ReceivableBlue
import kotlinx.coroutines.launch
import java.io.OutputStream

@Composable
fun ReportsScreen(
    report: ReportSummary,
    prefs: AppPreferences,
    onSelectPeriod: (ReportPeriod) -> Unit,
    onSelectCustomRange: (Long, Long) -> Unit,
    onExportPdf: suspend (OutputStream) -> Unit,
    onExportExcel: suspend (OutputStream) -> Unit
) {
    val strings = LocalStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var selectedTab by remember { mutableStateOf(ReportTab.OVERVIEW) }
    var pickCustomStart by remember { mutableStateOf(false) }
    var pickCustomEnd by remember { mutableStateOf(false) }
    var tempStart by remember(report.startMillis) { mutableStateOf(report.startMillis) }

    val pdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    context.contentResolver.openOutputStream(uri)?.use { onExportPdf(it) }
                }.onSuccess {
                    snackbarHostState.showSnackbar("PDF report exported successfully")
                }.onFailure {
                    snackbarHostState.showSnackbar("PDF export failed: ${it.localizedMessage}")
                }
            }
        }
    }

    val excelLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
        )
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    context.contentResolver.openOutputStream(uri)?.use { onExportExcel(it) }
                }.onSuccess {
                    snackbarHostState.showSnackbar("Excel (.xlsx) report exported successfully")
                }.onFailure {
                    snackbarHostState.showSnackbar("Excel export failed: ${it.localizedMessage}")
                }
            }
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = strings.financialReports,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${Formatting.formatDate(report.startMillis, prefs.dateFormat)} — ${Formatting.formatDate(report.endMillis, prefs.dateFormat)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Period Selector
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ReportPeriod.entries.forEach { p ->
                        FilterChip(
                            selected = report.period == p,
                            onClick = {
                                if (p == ReportPeriod.CUSTOM) {
                                    pickCustomStart = true
                                } else {
                                    onSelectPeriod(p)
                                }
                            },
                            label = { Text(strings.reportPeriodLabel(p)) },
                            modifier = Modifier.testTag("report_period_${p.name}")
                        )
                    }
                }
            }

            // Export PDF / Excel buttons
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            pdfLauncher.launch("Hisab_Report_${Formatting.formatDate(System.currentTimeMillis())}.pdf")
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("export_pdf_button")
                    ) {
                        Icon(Icons.Filled.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(strings.exportPdf)
                    }
                    OutlinedButton(
                        onClick = {
                            excelLauncher.launch("Hisab_Report_${Formatting.formatDate(System.currentTimeMillis())}.xlsx")
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("export_excel_button")
                    ) {
                        Icon(Icons.Filled.TableView, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(strings.exportExcel)
                    }
                }
            }

            // Report Category Tabs
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ReportTab.entries.forEach { tab ->
                        FilterChip(
                            selected = selectedTab == tab,
                            onClick = { selectedTab = tab },
                            label = { Text(strings.reportTabLabel(tab)) }
                        )
                    }
                }
            }

            when (selectedTab) {
                ReportTab.OVERVIEW -> {
                    item {
                        SectionCard(title = strings.tabOverview) {
                            IncomeVsExpenseBarChart(
                                incomePaise = report.totalIncomePaise,
                                expensePaise = report.totalExpensePaise,
                                incomeLabel = strings.totalIncome,
                                expenseLabel = strings.totalExpenses,
                                currency = prefs.currency
                            )
                            HorizontalDivider()
                            ReportRow(
                                strings.netSavings,
                                Formatting.formatCurrency(report.netSavingsPaise, prefs.currency),
                                if (report.netSavingsPaise >= 0) IncomeGreen else ExpenseRed
                            )
                            ReportRow(
                                strings.typeLoanGiven,
                                Formatting.formatCurrency(report.loanGivenPaise, prefs.currency),
                                ReceivableBlue
                            )
                            ReportRow(
                                strings.typeLoanCollection,
                                Formatting.formatCurrency(report.loanCollectedPaise, prefs.currency),
                                IncomeGreen
                            )
                            ReportRow(
                                strings.typeLoanReceived,
                                Formatting.formatCurrency(report.loanReceivedPaise, prefs.currency),
                                PayableOrange
                            )
                            ReportRow(
                                strings.typeLoanRepayment,
                                Formatting.formatCurrency(report.loanRepaidPaise, prefs.currency),
                                PayableOrange
                            )
                        }
                    }
                }

                ReportTab.INCOME -> {
                    val incomeTx = report.transactions.filter { it.transaction.type == TransactionType.INCOME }
                    item {
                        SectionCard(title = strings.tabIncome) {
                            ExpensePieChart(
                                items = report.incomeByCategory,
                                currency = prefs.currency,
                                language = prefs.language,
                                totalLabel = strings.typeIncome,
                                emptyText = strings.noTransactionsYet
                            )
                        }
                    }
                    items(incomeTx, key = { it.transaction.id }) { tx ->
                        TransactionRowCard(tx, prefs.currency, prefs.dateFormat, prefs.language, onClick = {})
                    }
                }

                ReportTab.EXPENSE -> {
                    val expenseTx = report.transactions.filter { it.transaction.type == TransactionType.EXPENSE }
                    item {
                        SectionCard(title = strings.tabExpense) {
                            ExpensePieChart(
                                items = report.expenseByCategory,
                                currency = prefs.currency,
                                language = prefs.language,
                                totalLabel = strings.typeExpense,
                                emptyText = strings.noTransactionsYet
                            )
                        }
                    }
                    items(expenseTx, key = { it.transaction.id }) { tx ->
                        TransactionRowCard(tx, prefs.currency, prefs.dateFormat, prefs.language, onClick = {})
                    }
                }

                ReportTab.ACCOUNTS -> {
                    items(report.accountSummaries, key = { it.account.id }) { acc ->
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            tonalElevation = 1.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(acc.account.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                ReportRow(strings.totalCredit, Formatting.formatCurrency(acc.totalCreditPaise, prefs.currency), IncomeGreen)
                                ReportRow(strings.totalDebit, Formatting.formatCurrency(acc.totalDebitPaise, prefs.currency), ExpenseRed)
                                ReportRow(strings.currentBalance, Formatting.formatCurrency(acc.currentBalancePaise, prefs.currency), MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }

                ReportTab.CATEGORIES -> {
                    item {
                        SectionCard(title = strings.expenseByCategory) {
                            if (report.expenseByCategory.isEmpty()) {
                                Text(strings.noTransactionsYet, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            } else {
                                report.expenseByCategory.forEach { cat ->
                                    val name = if (prefs.language == AppLanguage.HINDI) cat.nameHi else cat.nameEn
                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text("$name (${cat.percentage.toInt()}%)", style = MaterialTheme.typography.bodyMedium)
                                            Text(
                                                Formatting.formatCurrency(cat.amountPaise, prefs.currency),
                                                style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMono)
                                            )
                                        }
                                        LinearProgressIndicator(
                                            progress = { (cat.percentage / 100f).coerceIn(0f, 1f) },
                                            color = Color(cat.colorHex),
                                            modifier = Modifier.fillMaxWidth().height(6.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                ReportTab.UDHAR -> {
                    items(report.personSummaries, key = { it.person.id }) { p ->
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            tonalElevation = 1.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(p.person.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                ReportRow(strings.moneyGivenTotal, Formatting.formatCurrency(p.moneyGivenPaise, prefs.currency), ReceivableBlue)
                                ReportRow(strings.moneyReceivedTotal, Formatting.formatCurrency(p.moneyReceivedPaise, prefs.currency), IncomeGreen)
                                ReportRow(strings.moneyTakenTotal, Formatting.formatCurrency(p.moneyTakenPaise, prefs.currency), PayableOrange)
                                ReportRow(strings.moneyPaidTotal, Formatting.formatCurrency(p.moneyPaidPaise, prefs.currency), IncomeGreen)
                                ReportRow(
                                    strings.currentOutstanding,
                                    Formatting.formatCurrency(p.absoluteOutstandingPaise, prefs.currency),
                                    if (p.currentOutstandingPaise >= 0) ReceivableBlue else PayableOrange
                                )
                            }
                        }
                    }
                }

                ReportTab.SAVINGS -> {
                    items(report.savingsGoals, key = { it.id }) { goal ->
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            tonalElevation = 1.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(goal.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text("${goal.progressPercent}%", style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMono))
                                }
                                LinearProgressIndicator(
                                    progress = { goal.progressFraction },
                                    modifier = Modifier.fillMaxWidth().height(8.dp)
                                )
                                ReportRow(strings.savedAmount, Formatting.formatCurrency(goal.savedAmountPaise, prefs.currency), IncomeGreen)
                                ReportRow(strings.targetAmount, Formatting.formatCurrency(goal.targetAmountPaise, prefs.currency), MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }

                ReportTab.CASH_FLOW -> {
                    val cf = report.cashFlow
                    item {
                        SectionCard(title = strings.tabCashFlow) {
                            ReportRow(strings.openingCashFlow, Formatting.formatCurrency(cf.openingCashFlowPaise, prefs.currency), MaterialTheme.colorScheme.onSurface)
                            ReportRow(strings.operatingInflow, Formatting.formatCurrency(cf.operatingInflowPaise, prefs.currency), IncomeGreen)
                            ReportRow(strings.operatingOutflow, Formatting.formatCurrency(cf.operatingOutflowPaise, prefs.currency), ExpenseRed)
                            ReportRow(strings.loanInflow, Formatting.formatCurrency(cf.loanInflowPaise, prefs.currency), ReceivableBlue)
                            ReportRow(strings.loanOutflow, Formatting.formatCurrency(cf.loanOutflowPaise, prefs.currency), PayableOrange)
                            HorizontalDivider()
                            ReportRow(
                                strings.netCashFlow,
                                Formatting.formatCurrency(cf.netCashFlowPaise, prefs.currency),
                                if (cf.netCashFlowPaise >= 0) IncomeGreen else ExpenseRed
                            )
                            ReportRow(strings.closingBalance, Formatting.formatCurrency(cf.closingBalancePaise, prefs.currency), MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }

    if (pickCustomStart) {
        HisabDatePickerDialog(
            initialDateMillis = tempStart,
            onDismiss = { pickCustomStart = false },
            onConfirm = { picked ->
                tempStart = picked
                pickCustomStart = false
                pickCustomEnd = true
            }
        )
    }

    if (pickCustomEnd) {
        HisabDatePickerDialog(
            initialDateMillis = report.endMillis,
            onDismiss = { pickCustomEnd = false },
            onConfirm = { picked ->
                pickCustomEnd = false
                onSelectCustomRange(tempStart, picked)
            }
        )
    }
}

@Composable
private fun ReportRow(label: String, value: String, valueColor: Color) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            value,
            style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMono),
            color = valueColor,
            fontWeight = FontWeight.Bold
        )
    }
}
