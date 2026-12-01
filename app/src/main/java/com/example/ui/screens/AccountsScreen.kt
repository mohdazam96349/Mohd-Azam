package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.CompareArrows
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.local.AppPreferences
import com.example.domain.model.AccountModel
import com.example.domain.model.AccountType
import com.example.domain.model.AccountWithBalance
import com.example.domain.model.Formatting
import com.example.domain.model.TransactionDetails
import com.example.localization.LocalStrings
import com.example.ui.components.TransactionRowCard
import com.example.ui.components.iconForAccountType
import com.example.ui.theme.ExpenseRed
import com.example.ui.theme.IncomeGreen
import com.example.ui.theme.JetBrainsMono
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountsScreen(
    accounts: List<AccountWithBalance>,
    allTransactions: List<TransactionDetails>,
    prefs: AppPreferences,
    onSaveAccount: (AccountModel?, String, AccountType, Long, String) -> Unit,
    onDeleteAccount: suspend (String) -> Boolean,
    onStartTransfer: () -> Unit,
    onBack: () -> Unit
) {
    val strings = LocalStrings.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var selectedAccountId by remember { mutableStateOf<String?>(null) }
    var editingAccount by remember { mutableStateOf<AccountModel?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }

    val selectedAccount = accounts.firstOrNull { it.account.id == selectedAccountId }

    if (selectedAccount != null) {
        val accTx = allTransactions.filter {
            it.transaction.accountId == selectedAccount.account.id ||
                it.transaction.toAccountId == selectedAccount.account.id
        }
        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                TopAppBar(
                    title = { Text(selectedAccount.account.name) },
                    navigationIcon = {
                        IconButton(onClick = { selectedAccountId = null }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = strings.cancel)
                        }
                    },
                    actions = {
                        IconButton(onClick = { editingAccount = selectedAccount.account }) {
                            Icon(Icons.Filled.Edit, contentDescription = strings.editAccount)
                        }
                        IconButton(onClick = {
                            scope.launch {
                                val deleted = onDeleteAccount(selectedAccount.account.id)
                                if (deleted) {
                                    selectedAccountId = null
                                } else {
                                    snackbarHostState.showSnackbar("Account has linked transactions")
                                }
                            }
                        }) {
                            Icon(Icons.Filled.Delete, contentDescription = strings.delete, tint = MaterialTheme.colorScheme.error)
                        }
                    }
                )
            }
        ) { innerPadding ->
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    AccountCard(
                        accountWithBalance = selectedAccount,
                        prefs = prefs,
                        onClick = {}
                    )
                }
                item {
                    Text(
                        text = "${strings.navTransactions} (${accTx.size})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
                items(accTx, key = { it.transaction.id }) { tx ->
                    TransactionRowCard(
                        item = tx,
                        currency = prefs.currency,
                        dateFormat = prefs.dateFormat,
                        language = prefs.language,
                        onClick = {}
                    )
                }
            }
        }
    } else {
        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                TopAppBar(
                    title = { Text(strings.bankAndCashAccounts) },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = strings.cancel)
                        }
                    },
                    actions = {
                        IconButton(
                            onClick = onStartTransfer,
                            modifier = Modifier.testTag("accounts_transfer_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.CompareArrows, contentDescription = strings.transferFunds)
                        }
                    }
                )
            },
            floatingActionButton = {
                FloatingActionButton(
                    onClick = { showCreateDialog = true },
                    modifier = Modifier.testTag("add_account_fab")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = strings.addAccount)
                }
            }
        ) { innerPadding ->
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    OutlinedButton(
                        onClick = onStartTransfer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.AutoMirrored.Filled.CompareArrows, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(strings.transferFunds)
                    }
                }
                items(accounts, key = { it.account.id }) { acc ->
                    AccountCard(
                        accountWithBalance = acc,
                        prefs = prefs,
                        onClick = { selectedAccountId = acc.account.id }
                    )
                }
                item { Spacer(modifier = Modifier.height(72.dp)) }
            }
        }
    }

    if (showCreateDialog) {
        AddEditAccountDialog(
            existing = null,
            prefs = prefs,
            onSave = { name, type, openPaise, notes ->
                onSaveAccount(null, name, type, openPaise, notes)
                showCreateDialog = false
            },
            onDismiss = { showCreateDialog = false }
        )
    }

    editingAccount?.let { acc ->
        AddEditAccountDialog(
            existing = acc,
            prefs = prefs,
            onSave = { name, type, openPaise, notes ->
                onSaveAccount(acc, name, type, openPaise, notes)
                editingAccount = null
            },
            onDismiss = { editingAccount = null }
        )
    }
}

@Composable
private fun AccountCard(
    accountWithBalance: AccountWithBalance,
    prefs: AppPreferences,
    onClick: () -> Unit
) {
    val strings = LocalStrings.current
    val acc = accountWithBalance.account

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = iconForAccountType(acc.type),
                            contentDescription = acc.name,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(acc.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            strings.accountTypeLabel(acc.type),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Text(
                    text = Formatting.formatCurrency(accountWithBalance.currentBalancePaise, prefs.currency),
                    style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMono),
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "${strings.openingBalance}: ${Formatting.formatCurrency(acc.openingBalancePaise, prefs.currency)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "${strings.totalCredit}: ${Formatting.formatCompactCurrency(accountWithBalance.totalCreditPaise, prefs.currency)}",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
                    color = IncomeGreen
                )
                Text(
                    text = "${strings.totalDebit}: ${Formatting.formatCompactCurrency(accountWithBalance.totalDebitPaise, prefs.currency)}",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
                    color = ExpenseRed
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddEditAccountDialog(
    existing: AccountModel?,
    prefs: AppPreferences,
    onSave: (String, AccountType, Long, String) -> Unit,
    onDismiss: () -> Unit
) {
    val strings = LocalStrings.current
    var name by remember { mutableStateOf(existing?.name.orEmpty()) }
    var type by remember { mutableStateOf(existing?.type ?: AccountType.SAVINGS_BANK) }
    var openText by remember {
        mutableStateOf(
            existing?.openingBalancePaise?.takeIf { it != 0L }?.let { Formatting.paiseToInputString(it) }.orEmpty()
        )
    }
    var notes by remember { mutableStateOf(existing?.notes.orEmpty()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) strings.addAccount else strings.editAccount) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(strings.accountName) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("account_name_input")
                )
                Text(strings.accountType, style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AccountType.entries.forEach { t ->
                        FilterChip(
                            selected = type == t,
                            onClick = { type = t },
                            label = { Text(strings.accountTypeLabel(t)) }
                        )
                    }
                }
                OutlinedTextField(
                    value = openText,
                    onValueChange = { if (it.isEmpty() || it.matches(Regex("^-?\\d*\\.?\\d{0,2}$"))) openText = it },
                    label = { Text("${strings.openingBalance} (${prefs.currency.symbol})") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text(strings.notesLabel) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.isNotBlank()) {
                        val paise = Formatting.parseRupeesToPaise(openText) ?: 0L
                        onSave(name, type, paise, notes)
                    }
                }
            ) {
                Text(strings.save)
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) { Text(strings.cancel) }
        }
    )
}
