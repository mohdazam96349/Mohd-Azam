package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CompareArrows
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.AppPreferences
import com.example.domain.model.AppLanguage
import com.example.domain.model.CategorySpend
import com.example.domain.model.DashboardSummary
import com.example.domain.model.Formatting
import com.example.domain.model.MonthlyPoint
import com.example.domain.model.TransactionDetails
import com.example.domain.model.TransactionType
import com.example.localization.LocalStrings
import com.example.ui.components.EmptyLedgerView
import com.example.ui.components.ExpensePieChart
import com.example.ui.components.IncomeVsExpenseBarChart
import com.example.ui.components.MonthlyFinancialChart
import com.example.ui.components.TransactionRowCard
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.ExpenseRed
import com.example.ui.theme.IncomeGreen
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.PayableOrange
import com.example.ui.theme.ReceivableBlue
import com.example.ui.theme.TransferPurple

@Composable
fun DashboardScreen(
    summary: DashboardSummary,
    monthlySeries: List<MonthlyPoint>,
    expenseBreakdown: List<CategorySpend>,
    recentTransactions: List<TransactionDetails>,
    prefs: AppPreferences,
    onQuickAdd: (TransactionType) -> Unit,
    onOpenTransaction: (String) -> Unit,
    onViewAllTransactions: () -> Unit,
    onOpenAccounts: () -> Unit,
    onOpenUdhar: () -> Unit,
    onOpenSavings: () -> Unit,
    onOpenCalendar: () -> Unit,
    onOpenSettings: () -> Unit,
    onToggleLanguage: () -> Unit
) {
    val strings = LocalStrings.current
    val currency = prefs.currency

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Top Header Bar
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = strings.appName,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = Formatting.formatDate(System.currentTimeMillis(), prefs.dateFormat),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(onClick = onToggleLanguage)
                            .testTag("language_quick_toggle"),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Translate,
                                contentDescription = strings.languageSetting,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (prefs.language == AppLanguage.HINDI) "EN" else "हिं",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    IconButton(
                        onClick = onOpenCalendar,
                        modifier = Modifier.testTag("dashboard_calendar_button")
                    ) {
                        Icon(Icons.Filled.CalendarMonth, contentDescription = strings.calendar)
                    }
                    IconButton(
                        onClick = onOpenSettings,
                        modifier = Modifier.testTag("dashboard_settings_button")
                    ) {
                        Icon(Icons.Filled.Settings, contentDescription = strings.settings)
                    }
                }
            }
        }

        // Hero Net Balance Card
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                shadowElevation = 4.dp
            ) {
                Box(
                    modifier = Modifier
                        .background(
                            Brush.linearGradient(
                                colors = listOf(
                                    EmeraldPrimary,
                                    Color(0xFF14745B)
                                )
                            )
                        )
                        .padding(20.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Column {
                            Text(
                                text = strings.totalAvailableBalance,
                                style = MaterialTheme.typography.labelLarge,
                                color = Color.White.copy(alpha = 0.82f)
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = Formatting.formatCurrency(summary.totalAvailableBalancePaise, currency),
                                style = MaterialTheme.typography.displaySmall.copy(fontFamily = JetBrainsMono),
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            HeroSubPill(
                                icon = Icons.Filled.Payments,
                                label = strings.cashInHand,
                                value = Formatting.formatCurrency(summary.cashInHandPaise, currency),
                                onClick = onOpenAccounts,
                                modifier = Modifier.weight(1f)
                            )
                            HeroSubPill(
                                icon = Icons.Filled.AccountBalance,
                                label = strings.totalBankBalance,
                                value = Formatting.formatCurrency(summary.totalBankBalancePaise, currency),
                                onClick = onOpenAccounts,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }

        // Quick Add Buttons
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = strings.quickActions,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    QuickActionTile(
                        icon = Icons.Filled.ArrowDownward,
                        label = strings.addIncome,
                        color = IncomeGreen,
                        onClick = { onQuickAdd(TransactionType.INCOME) },
                        modifier = Modifier.weight(1f).testTag("quick_add_income")
                    )
                    QuickActionTile(
                        icon = Icons.Filled.ArrowUpward,
                        label = strings.addExpense,
                        color = ExpenseRed,
                        onClick = { onQuickAdd(TransactionType.EXPENSE) },
                        modifier = Modifier.weight(1f).testTag("quick_add_expense")
                    )
                    QuickActionTile(
                        icon = Icons.AutoMirrored.Filled.CompareArrows,
                        label = strings.transfer,
                        color = TransferPurple,
                        onClick = { onQuickAdd(TransactionType.TRANSFER) },
                        modifier = Modifier.weight(1f).testTag("quick_add_transfer")
                    )
                    QuickActionTile(
                        icon = Icons.Filled.Person,
                        label = strings.udharEntry,
                        color = ReceivableBlue,
                        onClick = { onQuickAdd(TransactionType.LOAN_GIVEN) },
                        modifier = Modifier.weight(1f).testTag("quick_add_udhar")
                    )
                }
            }
        }

        // Current Month Snapshot (Income / Expense / Net Savings)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MetricTile(
                    label = strings.currentMonthIncome,
                    value = Formatting.formatCurrency(summary.currentMonthIncomePaise, currency),
                    accent = IncomeGreen,
                    modifier = Modifier.weight(1f)
                )
                MetricTile(
                    label = strings.currentMonthExpenses,
                    value = Formatting.formatCurrency(summary.currentMonthExpensePaise, currency),
                    accent = ExpenseRed,
                    modifier = Modifier.weight(1f)
                )
                MetricTile(
                    label = strings.netSavings,
                    value = Formatting.formatCurrency(summary.currentMonthNetSavingsPaise, currency),
                    accent = if (summary.currentMonthNetSavingsPaise >= 0) EmeraldPrimary else ExpenseRed,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Udhar & Total Income/Expense/Savings Grid
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MetricTile(
                    label = strings.moneyGivenLenaHai,
                    value = Formatting.formatCurrency(summary.totalMoneyGivenPaise, currency),
                    accent = ReceivableBlue,
                    onClick = onOpenUdhar,
                    modifier = Modifier.weight(1f)
                )
                MetricTile(
                    label = strings.moneyBorrowedDenaHai,
                    value = Formatting.formatCurrency(summary.totalMoneyBorrowedPaise, currency),
                    accent = PayableOrange,
                    onClick = onOpenUdhar,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MetricTile(
                    label = strings.totalIncome,
                    value = Formatting.formatCurrency(summary.totalIncomePaise, currency),
                    accent = IncomeGreen,
                    modifier = Modifier.weight(1f)
                )
                MetricTile(
                    label = strings.totalExpenses,
                    value = Formatting.formatCurrency(summary.totalExpensePaise, currency),
                    accent = ExpenseRed,
                    modifier = Modifier.weight(1f)
                )
                MetricTile(
                    label = strings.totalSavings,
                    value = Formatting.formatCurrency(summary.totalSavingsPaise, currency),
                    accent = EmeraldPrimary,
                    onClick = onOpenSavings,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Quick Module Shortcuts (Accounts, Savings Goals, Calendar)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ModuleShortcutChip(
                    icon = Icons.Filled.AccountBalanceWallet,
                    label = strings.accounts,
                    onClick = onOpenAccounts,
                    modifier = Modifier.weight(1f).testTag("shortcut_accounts")
                )
                ModuleShortcutChip(
                    icon = Icons.Filled.Savings,
                    label = strings.savings,
                    onClick = onOpenSavings,
                    modifier = Modifier.weight(1f).testTag("shortcut_savings")
                )
                ModuleShortcutChip(
                    icon = Icons.Filled.CalendarMonth,
                    label = strings.calendar,
                    onClick = onOpenCalendar,
                    modifier = Modifier.weight(1f).testTag("shortcut_calendar")
                )
            }
        }

        // Income vs Expense Bar Chart
        item {
            SectionCard(title = strings.incomeVsExpense) {
                IncomeVsExpenseBarChart(
                    incomePaise = summary.currentMonthIncomePaise,
                    expensePaise = summary.currentMonthExpensePaise,
                    incomeLabel = strings.currentMonthIncome,
                    expenseLabel = strings.currentMonthExpenses,
                    currency = currency
                )
            }
        }

        // Monthly Financial Trend Chart
        item {
            SectionCard(title = strings.monthlyFinancialChart) {
                MonthlyFinancialChart(
                    points = monthlySeries,
                    currency = currency,
                    incomeLabel = strings.typeIncome,
                    expenseLabel = strings.typeExpense
                )
            }
        }

        // Expense Category Pie Chart
        item {
            SectionCard(title = strings.expenseByCategory) {
                ExpensePieChart(
                    items = expenseBreakdown,
                    currency = currency,
                    language = prefs.language,
                    totalLabel = strings.typeExpense,
                    emptyText = strings.noTransactionsYet
                )
            }
        }

        // Recent Transactions Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = strings.recentTransactions,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                if (recentTransactions.isNotEmpty()) {
                    TextButton(onClick = onViewAllTransactions) {
                        Text(strings.viewAll)
                    }
                }
            }
        }

        if (recentTransactions.isEmpty()) {
            item {
                EmptyLedgerView(
                    title = strings.noTransactionsYet,
                    subtitle = strings.noTransactionsHint,
                    actionLabel = strings.newTransaction,
                    onAction = { onQuickAdd(TransactionType.EXPENSE) }
                )
            }
        } else {
            items(recentTransactions.take(6), key = { it.transaction.id }) { item ->
                TransactionRowCard(
                    item = item,
                    currency = currency,
                    dateFormat = prefs.dateFormat,
                    language = prefs.language,
                    onClick = { onOpenTransaction(item.transaction.id) }
                )
            }
        }

        item { Spacer(modifier = Modifier.height(16.dp)) }
    }
}

@Composable
private fun HeroSubPill(
    icon: ImageVector,
    label: String,
    value: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        color = Color.White.copy(alpha = 0.14f),
        shape = RoundedCornerShape(14.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = Color.White,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Column {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.8f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = value,
                    style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMono),
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun QuickActionTile(
    icon: ImageVector,
    label: String,
    color: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 12.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(color.copy(alpha = 0.13f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = color,
                    modifier = Modifier.size(20.dp)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun MetricTile(
    label: String,
    value: String,
    accent: Color,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMono),
                color = accent,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ModuleShortcutChip(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
        shape = RoundedCornerShape(14.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun SectionCard(
    title: String,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        shape = RoundedCornerShape(20.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            content()
        }
    }
}
