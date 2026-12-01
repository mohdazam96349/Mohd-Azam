package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.export.ShareUtils
import com.example.data.local.AppPreferences
import com.example.domain.model.AccountWithBalance
import com.example.domain.model.CategoryModel
import com.example.domain.model.Formatting
import com.example.domain.model.SortOrder
import com.example.domain.model.TransactionDetails
import com.example.domain.model.TransactionType
import com.example.localization.LocalStrings
import com.example.ui.components.EmptyLedgerView
import com.example.ui.components.HisabDatePickerDialog
import com.example.ui.components.TransactionRowCard
import com.example.ui.theme.JetBrainsMono
import com.example.ui.viewmodel.TransactionFilterState

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TransactionsScreen(
    transactions: List<TransactionDetails>,
    filterState: TransactionFilterState,
    accounts: List<AccountWithBalance>,
    categories: List<CategoryModel>,
    prefs: AppPreferences,
    onUpdateFilter: ((TransactionFilterState) -> TransactionFilterState) -> Unit,
    onClearFilters: () -> Unit,
    onEditTransaction: (String) -> Unit,
    onDuplicateTransaction: (String) -> Unit,
    onDeleteTransaction: (String) -> Unit,
    onAddTransaction: () -> Unit
) {
    val strings = LocalStrings.current
    val context = LocalContext.current

    var showFilterSheet by remember { mutableStateOf(false) }
    var selectedDetail by remember { mutableStateOf<TransactionDetails?>(null) }

    Column(modifier = Modifier.fillMaxSize()) {
        // Header + Search Bar
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = strings.navTransactions,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "${transactions.size}",
                        style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMono),
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    IconButton(
                        onClick = { showFilterSheet = true },
                        modifier = Modifier.testTag("tx_filter_button")
                    ) {
                        Icon(Icons.Filled.FilterList, contentDescription = strings.filterByAccount)
                    }
                }
            }

            OutlinedTextField(
                value = filterState.searchQuery,
                onValueChange = { q -> onUpdateFilter { it.copy(searchQuery = q) } },
                placeholder = { Text(strings.searchTransactions) },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                trailingIcon = {
                    if (filterState.searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onUpdateFilter { it.copy(searchQuery = "") } }) {
                            Icon(Icons.Filled.Close, contentDescription = strings.clearFilters)
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("tx_search_input")
            )

            // Type Filter Chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = filterState.typeFilter == null,
                    onClick = { onUpdateFilter { it.copy(typeFilter = null) } },
                    label = { Text(strings.filterAll) }
                )
                TransactionType.entries.forEach { t ->
                    FilterChip(
                        selected = filterState.typeFilter == t,
                        onClick = {
                            onUpdateFilter {
                                it.copy(typeFilter = if (it.typeFilter == t) null else t)
                            }
                        },
                        label = { Text(strings.transactionTypeLabel(t)) }
                    )
                }
            }
        }

        if (transactions.isEmpty()) {
            Box(modifier = Modifier.padding(16.dp)) {
                EmptyLedgerView(
                    title = strings.noTransactionsYet,
                    subtitle = strings.noTransactionsHint,
                    actionLabel = strings.newTransaction,
                    onAction = onAddTransaction
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(transactions, key = { it.transaction.id }) { item ->
                    TransactionRowCard(
                        item = item,
                        currency = prefs.currency,
                        dateFormat = prefs.dateFormat,
                        language = prefs.language,
                        onClick = { selectedDetail = item }
                    )
                }
                item { Spacer(modifier = Modifier.height(16.dp)) }
            }
        }
    }

    // Transaction Detail & Quick Action Sheet
    selectedDetail?.let { detail ->
        val tx = detail.transaction
        ModalBottomSheet(onDismissRequest = { selectedDetail = null }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = strings.transactionTypeLabel(tx.type),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = Formatting.formatCurrency(tx.amountPaise, prefs.currency),
                    style = MaterialTheme.typography.headlineMedium.copy(fontFamily = JetBrainsMono),
                    fontWeight = FontWeight.Bold
                )
                HorizontalDivider()
                DetailLine(strings.dateLabel, Formatting.formatDate(tx.dateMillis, prefs.dateFormat))
                DetailLine(
                    strings.accountLabel,
                    if (detail.toAccountName != null) "${detail.accountName} → ${detail.toAccountName}" else detail.accountName
                )
                detail.category?.let {
                    DetailLine(strings.categoryLabel, it.localizedName(prefs.language))
                }
                detail.personName?.let {
                    DetailLine(strings.personLabel, it)
                }
                if (tx.sourceOrParty.isNotBlank()) {
                    DetailLine(strings.incomeSourceLabel, tx.sourceOrParty)
                }
                DetailLine(strings.paymentMethodLabel, strings.paymentMethodLabel(tx.paymentMethod))
                if (tx.description.isNotBlank()) {
                    DetailLine(strings.descriptionLabel, tx.description)
                }
                if (tx.notes.isNotBlank()) {
                    DetailLine(strings.notesLabel, tx.notes)
                }

                if (detail.attachments.isNotEmpty()) {
                    Text(strings.attachmentsLabel, style = MaterialTheme.typography.labelLarge)
                    detail.attachments.forEach { att ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    ShareUtils.openAttachmentFile(context, att.localPath, att.mimeType)
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Filled.AttachFile, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(att.displayName, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            selectedDetail = null
                            onEditTransaction(tx.id)
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(strings.edit)
                    }
                    OutlinedButton(
                        onClick = {
                            selectedDetail = null
                            onDuplicateTransaction(tx.id)
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(strings.duplicate)
                    }
                    Button(
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                        onClick = {
                            selectedDetail = null
                            onDeleteTransaction(tx.id)
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(strings.delete)
                    }
                }
                Spacer(modifier = Modifier.height(18.dp))
            }
        }
    }

    if (showFilterSheet) {
        FilterOptionsDialog(
            filterState = filterState,
            accounts = accounts,
            categories = categories,
            prefs = prefs,
            onUpdateFilter = onUpdateFilter,
            onClear = {
                onClearFilters()
                showFilterSheet = false
            },
            onDismiss = { showFilterSheet = false }
        )
    }
}

@Composable
private fun DetailLine(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(modifier = Modifier.width(12.dp))
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FilterOptionsDialog(
    filterState: TransactionFilterState,
    accounts: List<AccountWithBalance>,
    categories: List<CategoryModel>,
    prefs: AppPreferences,
    onUpdateFilter: ((TransactionFilterState) -> TransactionFilterState) -> Unit,
    onClear: () -> Unit,
    onDismiss: () -> Unit
) {
    val strings = LocalStrings.current
    var pickStart by remember { mutableStateOf(false) }
    var pickEnd by remember { mutableStateOf(false) }
    var minText by remember(filterState.minAmountPaise) {
        mutableStateOf(filterState.minAmountPaise?.let { Formatting.paiseToInputString(it) }.orEmpty())
    }
    var maxText by remember(filterState.maxAmountPaise) {
        mutableStateOf(filterState.maxAmountPaise?.let { Formatting.paiseToInputString(it) }.orEmpty())
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings.filterByAccount) },
        text = {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                item {
                    Text("Sort", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            SortOrder.NEWEST_FIRST to strings.sortNewest,
                            SortOrder.OLDEST_FIRST to strings.sortOldest,
                            SortOrder.HIGHEST_AMOUNT to strings.sortHighest,
                            SortOrder.LOWEST_AMOUNT to strings.sortLowest
                        ).forEach { (ord, lbl) ->
                            FilterChip(
                                selected = filterState.sortOrder == ord,
                                onClick = { onUpdateFilter { it.copy(sortOrder = ord) } },
                                label = { Text(lbl) }
                            )
                        }
                    }
                }
                item {
                    Text(strings.filterByAccount, style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        accounts.forEach { acc ->
                            FilterChip(
                                selected = filterState.accountIdFilter == acc.account.id,
                                onClick = {
                                    onUpdateFilter {
                                        it.copy(
                                            accountIdFilter = if (it.accountIdFilter == acc.account.id) null else acc.account.id
                                        )
                                    }
                                },
                                label = { Text(acc.account.name) }
                            )
                        }
                    }
                }
                item {
                    Text(strings.filterByCategory, style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        categories.forEach { cat ->
                            FilterChip(
                                selected = filterState.categoryIdFilter == cat.id,
                                onClick = {
                                    onUpdateFilter {
                                        it.copy(
                                            categoryIdFilter = if (it.categoryIdFilter == cat.id) null else cat.id
                                        )
                                    }
                                },
                                label = { Text(cat.localizedName(prefs.language)) }
                            )
                        }
                    }
                }
                item {
                    Text(strings.filterByDate, style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { pickStart = true }, modifier = Modifier.weight(1f)) {
                            Text(filterState.startDateMillis?.let { Formatting.formatDate(it, prefs.dateFormat) } ?: "From")
                        }
                        OutlinedButton(onClick = { pickEnd = true }, modifier = Modifier.weight(1f)) {
                            Text(filterState.endDateMillis?.let { Formatting.formatDate(it, prefs.dateFormat) } ?: "To")
                        }
                    }
                }
                item {
                    Text(strings.filterByAmount, style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = minText,
                            onValueChange = {
                                minText = it
                                onUpdateFilter { f -> f.copy(minAmountPaise = Formatting.parseRupeesToPaise(it)) }
                            },
                            label = { Text(strings.minAmount) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = maxText,
                            onValueChange = {
                                maxText = it
                                onUpdateFilter { f -> f.copy(maxAmountPaise = Formatting.parseRupeesToPaise(it)) }
                            },
                            label = { Text(strings.maxAmount) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) { Text(strings.confirm) }
        },
        dismissButton = {
            TextButton(onClick = onClear) { Text(strings.clearFilters) }
        }
    )

    if (pickStart) {
        HisabDatePickerDialog(
            initialDateMillis = filterState.startDateMillis ?: System.currentTimeMillis(),
            onDismiss = { pickStart = false },
            onConfirm = { millis ->
                onUpdateFilter { it.copy(startDateMillis = Formatting.startOfDay(millis)) }
                pickStart = false
            }
        )
    }

    if (pickEnd) {
        HisabDatePickerDialog(
            initialDateMillis = filterState.endDateMillis ?: System.currentTimeMillis(),
            onDismiss = { pickEnd = false },
            onConfirm = { millis ->
                onUpdateFilter { it.copy(endDateMillis = Formatting.endOfDay(millis)) }
                pickEnd = false
            }
        )
    }
}
