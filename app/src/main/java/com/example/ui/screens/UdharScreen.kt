package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.export.ShareUtils
import com.example.data.local.AppPreferences
import com.example.data.repository.SaveTransactionResult
import com.example.domain.model.AccountWithBalance
import com.example.domain.model.Formatting
import com.example.domain.model.PaymentMethod
import com.example.domain.model.PersonModel
import com.example.domain.model.PersonWithBalance
import com.example.domain.model.TransactionDetails
import com.example.domain.model.TransactionType
import com.example.domain.model.UdharSection
import com.example.localization.LocalStrings
import com.example.ui.components.EmptyLedgerView
import com.example.ui.components.HisabDatePickerDialog
import com.example.ui.components.TransactionRowCard
import com.example.ui.theme.IncomeGreen
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.PayableOrange
import com.example.ui.theme.ReceivableBlue
import kotlinx.coroutines.launch
import java.io.OutputStream

@Composable
fun UdharScreen(
    persons: List<PersonWithBalance>,
    allTransactions: List<TransactionDetails>,
    accounts: List<AccountWithBalance>,
    prefs: AppPreferences,
    onSavePerson: (PersonModel?, String, String, String, Long, Long?, Boolean, String) -> Unit,
    onDeletePerson: suspend (String) -> Boolean,
    onRecordSettlement: suspend (PersonWithBalance, Long, String, PaymentMethod, Long, String) -> SaveTransactionResult,
    onAddLoanTransaction: (TransactionType, String) -> Unit,
    onExportPersonPdf: suspend (OutputStream, PersonWithBalance) -> Unit
) {
    val strings = LocalStrings.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var selectedTab by remember { mutableIntStateOf(0) }
    var selectedPersonId by remember { mutableStateOf<String?>(null) }
    var showAddEditDialog by remember { mutableStateOf<PersonModel?>(null) }
    var showNewPersonDialog by remember { mutableStateOf(false) }

    val selectedPerson = persons.firstOrNull { it.person.id == selectedPersonId }

    if (selectedPerson != null) {
        PersonUdharDetailScreen(
            personWithBalance = selectedPerson,
            transactions = allTransactions.filter { it.transaction.personId == selectedPerson.person.id },
            accounts = accounts,
            prefs = prefs,
            onBack = { selectedPersonId = null },
            onEditPerson = { showAddEditDialog = selectedPerson.person },
            onDeletePerson = {
                scope.launch {
                    val ok = onDeletePerson(selectedPerson.person.id)
                    if (ok) {
                        selectedPersonId = null
                    } else {
                        snackbarHostState.showSnackbar("Cannot delete person with existing transactions")
                    }
                }
            },
            onRecordSettlement = onRecordSettlement,
            onAddLoanTransaction = { type ->
                onAddLoanTransaction(type, selectedPerson.person.id)
            },
            onExportPersonPdf = onExportPersonPdf
        )
    } else {
        val oweMe = persons.filter { it.section == UdharSection.OWE_ME }
        val iOwe = persons.filter { it.section == UdharSection.I_OWE }
        val settled = persons.filter { it.section == UdharSection.SETTLED }
        val totalLena = oweMe.sumOf { it.currentOutstandingPaise }
        val totalDena = iOwe.sumOf { it.absoluteOutstandingPaise }

        val visibleList = when (selectedTab) {
            0 -> oweMe
            1 -> iOwe
            else -> settled
        }

        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            floatingActionButton = {
                FloatingActionButton(
                    onClick = { showNewPersonDialog = true },
                    modifier = Modifier.testTag("add_person_fab")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = strings.addPerson)
                }
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = strings.udharKhata,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(16.dp),
                            color = ReceivableBlue.copy(alpha = 0.1f)
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    text = strings.oweMeTab,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = ReceivableBlue
                                )
                                Text(
                                    text = Formatting.formatCurrency(totalLena, prefs.currency),
                                    style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMono),
                                    color = ReceivableBlue,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        Surface(
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(16.dp),
                            color = PayableOrange.copy(alpha = 0.1f)
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    text = strings.iOweTab,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = PayableOrange
                                )
                                Text(
                                    text = Formatting.formatCurrency(totalDena, prefs.currency),
                                    style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMono),
                                    color = PayableOrange,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                TabRow(selectedTabIndex = selectedTab) {
                    Tab(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        text = { Text("${strings.oweMeTab} (${oweMe.size})") }
                    )
                    Tab(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        text = { Text("${strings.iOweTab} (${iOwe.size})") }
                    )
                    Tab(
                        selected = selectedTab == 2,
                        onClick = { selectedTab = 2 },
                        text = { Text("${strings.settledTab} (${settled.size})") }
                    )
                }

                if (visibleList.isEmpty()) {
                    Box(modifier = Modifier.padding(16.dp)) {
                        EmptyLedgerView(
                            title = strings.noUdharRecords,
                            subtitle = strings.addPerson,
                            actionLabel = strings.addPerson,
                            onAction = { showNewPersonDialog = true }
                        )
                    }
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(visibleList, key = { it.person.id }) { p ->
                            PersonUdharCard(
                                personWithBalance = p,
                                prefs = prefs,
                                onClick = { selectedPersonId = p.person.id }
                            )
                        }
                        item { Spacer(modifier = Modifier.height(72.dp)) }
                    }
                }
            }
        }
    }

    if (showNewPersonDialog) {
        AddEditPersonDialog(
            existing = null,
            prefs = prefs,
            onSave = { name, phone, addr, openPaise, due, rem, notes ->
                onSavePerson(null, name, phone, addr, openPaise, due, rem, notes)
                showNewPersonDialog = false
            },
            onDismiss = { showNewPersonDialog = false }
        )
    }

    showAddEditDialog?.let { editing ->
        AddEditPersonDialog(
            existing = editing,
            prefs = prefs,
            onSave = { name, phone, addr, openPaise, due, rem, notes ->
                onSavePerson(editing, name, phone, addr, openPaise, due, rem, notes)
                showAddEditDialog = null
            },
            onDismiss = { showAddEditDialog = null }
        )
    }
}

@Composable
private fun PersonUdharCard(
    personWithBalance: PersonWithBalance,
    prefs: AppPreferences,
    onClick: () -> Unit
) {
    val strings = LocalStrings.current
    val p = personWithBalance.person
    val accent = when (personWithBalance.section) {
        UdharSection.OWE_ME -> ReceivableBlue
        UdharSection.I_OWE -> PayableOrange
        UdharSection.SETTLED -> IncomeGreen
    }
    val statusText = when (personWithBalance.section) {
        UdharSection.OWE_ME -> strings.oweMeTab
        UdharSection.I_OWE -> strings.iOweTab
        UdharSection.SETTLED -> strings.settledLabel
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = p.name.take(1).uppercase(),
                    style = MaterialTheme.typography.titleMedium,
                    color = accent,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(p.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                val sub = buildList {
                    if (p.mobileNumber.isNotBlank()) add(p.mobileNumber)
                    p.dueDateMillis?.let { add("${strings.dueDateLabel}: ${Formatting.formatDate(it, prefs.dateFormat)}") }
                }.joinToString(" • ")
                if (sub.isNotBlank()) {
                    Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = Formatting.formatCurrency(personWithBalance.absoluteOutstandingPaise, prefs.currency),
                    style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMono),
                    color = accent,
                    fontWeight = FontWeight.Bold
                )
                Text(statusText, style = MaterialTheme.typography.labelSmall, color = accent)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PersonUdharDetailScreen(
    personWithBalance: PersonWithBalance,
    transactions: List<TransactionDetails>,
    accounts: List<AccountWithBalance>,
    prefs: AppPreferences,
    onBack: () -> Unit,
    onEditPerson: () -> Unit,
    onDeletePerson: () -> Unit,
    onRecordSettlement: suspend (PersonWithBalance, Long, String, PaymentMethod, Long, String) -> SaveTransactionResult,
    onAddLoanTransaction: (TransactionType) -> Unit,
    onExportPersonPdf: suspend (OutputStream, PersonWithBalance) -> Unit
) {
    val strings = LocalStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var showSettleDialog by remember { mutableStateOf(false) }

    val pdfExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    context.contentResolver.openOutputStream(uri)?.use { os ->
                        onExportPersonPdf(os, personWithBalance)
                    }
                }.onSuccess {
                    snackbarHostState.showSnackbar("PDF statement saved")
                }.onFailure {
                    snackbarHostState.showSnackbar("Failed to save PDF")
                }
            }
        }
    }

    val p = personWithBalance.person
    val accent = when (personWithBalance.section) {
        UdharSection.OWE_ME -> ReceivableBlue
        UdharSection.I_OWE -> PayableOrange
        UdharSection.SETTLED -> IncomeGreen
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text(p.name) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = strings.cancel)
                    }
                },
                actions = {
                    IconButton(onClick = onEditPerson) {
                        Icon(Icons.Filled.Edit, contentDescription = strings.editPerson)
                    }
                    IconButton(onClick = onDeletePerson) {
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
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = accent.copy(alpha = 0.1f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = when (personWithBalance.section) {
                                UdharSection.OWE_ME -> strings.lenaHaiLabel
                                UdharSection.I_OWE -> strings.denaHaiLabel
                                UdharSection.SETTLED -> strings.settledLabel
                            },
                            style = MaterialTheme.typography.labelLarge,
                            color = accent
                        )
                        Text(
                            text = Formatting.formatCurrency(personWithBalance.absoluteOutstandingPaise, prefs.currency),
                            style = MaterialTheme.typography.displaySmall.copy(fontFamily = JetBrainsMono),
                            color = accent,
                            fontWeight = FontWeight.Bold
                        )
                        if (p.mobileNumber.isNotBlank() || p.address.isNotBlank()) {
                            Text(
                                text = listOf(p.mobileNumber, p.address).filter { it.isNotBlank() }.joinToString(" • "),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        p.dueDateMillis?.let {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.NotificationsActive, contentDescription = null, modifier = Modifier.size(16.dp), tint = accent)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    "${strings.dueDateLabel}: ${Formatting.formatDate(it, prefs.dateFormat)}",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    }
                }
            }

            // Breakdown grid
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(strings.openingBalance, style = MaterialTheme.typography.bodySmall)
                            Text(Formatting.formatCurrency(p.openingBalancePaise, prefs.currency), style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMono))
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(strings.moneyGivenTotal, style = MaterialTheme.typography.bodySmall)
                            Text(Formatting.formatCurrency(personWithBalance.moneyGivenPaise, prefs.currency), style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMono), color = ReceivableBlue)
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(strings.moneyReceivedTotal, style = MaterialTheme.typography.bodySmall)
                            Text(Formatting.formatCurrency(personWithBalance.moneyReceivedPaise, prefs.currency), style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMono), color = IncomeGreen)
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(strings.moneyTakenTotal, style = MaterialTheme.typography.bodySmall)
                            Text(Formatting.formatCurrency(personWithBalance.moneyTakenPaise, prefs.currency), style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMono), color = PayableOrange)
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(strings.moneyPaidTotal, style = MaterialTheme.typography.bodySmall)
                            Text(Formatting.formatCurrency(personWithBalance.moneyPaidPaise, prefs.currency), style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMono), color = IncomeGreen)
                        }
                    }
                }
            }

            // Actions
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = { onAddLoanTransaction(TransactionType.LOAN_GIVEN) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(strings.typeLoanGiven, maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = { onAddLoanTransaction(TransactionType.LOAN_RECEIVED) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(strings.typeLoanReceived, maxLines = 1)
                        }
                    }
                    if (personWithBalance.currentOutstandingPaise != 0L) {
                        Button(
                            onClick = { showSettleDialog = true },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("udhar_settle_button")
                        ) {
                            Icon(Icons.Filled.Payments, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(strings.recordPayment)
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = {
                                ShareUtils.shareUdharWhatsAppReminder(
                                    context,
                                    personWithBalance,
                                    prefs.currency,
                                    prefs.dateFormat,
                                    prefs.language
                                )
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(strings.whatsappReminder, maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = {
                                val safeName = p.name.replace(Regex("[^a-zA-Z0-9_-]"), "_")
                                pdfExportLauncher.launch("Udhar_${safeName}.pdf")
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(strings.exportPdfStatement, maxLines = 1)
                        }
                    }
                }
            }

            item {
                Text(
                    text = "${strings.navTransactions} (${transactions.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }

            items(transactions, key = { it.transaction.id }) { tx ->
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

    if (showSettleDialog) {
        UdharSettlementDialog(
            personWithBalance = personWithBalance,
            accounts = accounts.filter { !it.account.isArchived },
            prefs = prefs,
            onConfirm = { amountPaise, accId, method, date, notes ->
                scope.launch {
                    val res = onRecordSettlement(personWithBalance, amountPaise, accId, method, date, notes)
                    if (res is SaveTransactionResult.Success) {
                        showSettleDialog = false
                        snackbarHostState.showSnackbar("Payment recorded")
                    } else if (res is SaveTransactionResult.Error) {
                        snackbarHostState.showSnackbar(res.message)
                    }
                }
            },
            onDismiss = { showSettleDialog = false }
        )
    }
}

@Composable
private fun UdharSettlementDialog(
    personWithBalance: PersonWithBalance,
    accounts: List<AccountWithBalance>,
    prefs: AppPreferences,
    onConfirm: (Long, String, PaymentMethod, Long, String) -> Unit,
    onDismiss: () -> Unit
) {
    val strings = LocalStrings.current
    val fullAmount = personWithBalance.absoluteOutstandingPaise
    var amountText by remember { mutableStateOf(Formatting.paiseToInputString(fullAmount)) }
    var selectedAccId by remember { mutableStateOf(accounts.firstOrNull()?.account?.id.orEmpty()) }
    var method by remember { mutableStateOf(PaymentMethod.CASH) }
    var notes by remember { mutableStateOf("") }
    var dateMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings.recordPayment) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = Formatting.parseRupeesToPaise(amountText) == fullAmount,
                        onClick = { amountText = Formatting.paiseToInputString(fullAmount) },
                        label = { Text(strings.fullPayment) }
                    )
                    FilterChip(
                        selected = Formatting.parseRupeesToPaise(amountText) != fullAmount,
                        onClick = { amountText = "" },
                        label = { Text(strings.partialPayment) }
                    )
                }
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { if (it.isEmpty() || it.matches(Regex("^\\d*\\.?\\d{0,2}$"))) amountText = it },
                    label = { Text("${strings.amountLabel} (${prefs.currency.symbol})") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                AccountDropdown(
                    label = strings.accountLabel,
                    accounts = accounts,
                    selectedId = selectedAccId,
                    currency = prefs.currency,
                    onSelect = { selectedAccId = it }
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
                    val paise = Formatting.parseRupeesToPaise(amountText) ?: 0L
                    if (paise > 0L && selectedAccId.isNotBlank()) {
                        onConfirm(paise, selectedAccId, method, dateMillis, notes)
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

@Composable
private fun AddEditPersonDialog(
    existing: PersonModel?,
    prefs: AppPreferences,
    onSave: (String, String, String, Long, Long?, Boolean, String) -> Unit,
    onDismiss: () -> Unit
) {
    val strings = LocalStrings.current
    var name by remember { mutableStateOf(existing?.name.orEmpty()) }
    var mobile by remember { mutableStateOf(existing?.mobileNumber.orEmpty()) }
    var address by remember { mutableStateOf(existing?.address.orEmpty()) }
    var openingText by remember {
        mutableStateOf(
            existing?.openingBalancePaise?.let { kotlin.math.abs(it) }
                ?.takeIf { it > 0 }
                ?.let { Formatting.paiseToInputString(it) }
                .orEmpty()
        )
    }
    var isLena by remember { mutableStateOf((existing?.openingBalancePaise ?: 0L) >= 0L) }
    var dueDateMillis by remember { mutableStateOf(existing?.dueDateMillis) }
    var reminderEnabled by remember { mutableStateOf(existing?.reminderEnabled ?: false) }
    var notes by remember { mutableStateOf(existing?.notes.orEmpty()) }
    var showDatePicker by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) strings.addPerson else strings.editPerson) },
        text = {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text(strings.personName) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("person_name_input")
                    )
                }
                item {
                    OutlinedTextField(
                        value = mobile,
                        onValueChange = { mobile = it },
                        label = { Text(strings.mobileNumber) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                item {
                    OutlinedTextField(
                        value = address,
                        onValueChange = { address = it },
                        label = { Text(strings.addressOptional) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                item {
                    OutlinedTextField(
                        value = openingText,
                        onValueChange = { if (it.isEmpty() || it.matches(Regex("^\\d*\\.?\\d{0,2}$"))) openingText = it },
                        label = { Text("${strings.openingBalance} (${prefs.currency.symbol})") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = isLena,
                            onClick = { isLena = true },
                            label = { Text(strings.oweMeTab) }
                        )
                        FilterChip(
                            selected = !isLena,
                            onClick = { isLena = false },
                            label = { Text(strings.iOweTab) }
                        )
                    }
                }
                item {
                    OutlinedButton(
                        onClick = { showDatePicker = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Filled.CalendarToday, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            dueDateMillis?.let { "${strings.dueDateLabel}: ${Formatting.formatDate(it, prefs.dateFormat)}" }
                                ?: strings.dueDateLabel
                        )
                    }
                }
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = reminderEnabled, onCheckedChange = { reminderEnabled = it })
                        Text(strings.enableReminder, style = MaterialTheme.typography.bodyMedium)
                    }
                }
                item {
                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text(strings.notesLabel) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.isNotBlank()) {
                        val absPaise = Formatting.parseRupeesToPaise(openingText) ?: 0L
                        val signedOpening = if (isLena) absPaise else -absPaise
                        onSave(name, mobile, address, signedOpening, dueDateMillis, reminderEnabled, notes)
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

    if (showDatePicker) {
        HisabDatePickerDialog(
            initialDateMillis = dueDateMillis ?: System.currentTimeMillis(),
            onDismiss = { showDatePicker = false },
            onConfirm = { picked ->
                dueDateMillis = picked
                showDatePicker = false
            }
        )
    }
}
