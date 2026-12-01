package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Image
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import coil.compose.rememberAsyncImagePainter
import com.example.data.export.ShareUtils
import com.example.data.local.AppPreferences
import com.example.data.repository.SaveTransactionResult
import com.example.domain.model.AccountWithBalance
import com.example.domain.model.AttachmentModel
import com.example.domain.model.CategoryKind
import com.example.domain.model.CategoryModel
import com.example.domain.model.Formatting
import com.example.domain.model.PaymentMethod
import com.example.domain.model.PersonWithBalance
import com.example.domain.model.TransactionDetails
import com.example.domain.model.TransactionModel
import com.example.domain.model.TransactionType
import com.example.localization.LocalStrings
import com.example.ui.components.HisabDatePickerDialog
import com.example.ui.theme.ChartPalette
import com.example.ui.theme.JetBrainsMono
import kotlinx.coroutines.launch
import java.io.File
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AddEditTransactionScreen(
    existing: TransactionDetails?,
    initialType: TransactionType,
    initialPersonId: String? = null,
    accounts: List<AccountWithBalance>,
    categories: List<CategoryModel>,
    persons: List<PersonWithBalance>,
    prefs: AppPreferences,
    onCopyAttachment: suspend (Uri, String) -> AttachmentModel?,
    onSave: suspend (TransactionModel, List<AttachmentModel>, Boolean) -> SaveTransactionResult,
    onDelete: (String) -> Unit,
    onQuickAddCategory: (String, String, CategoryKind, Long) -> Unit,
    onQuickAddPerson: (String, String) -> Unit,
    onBack: () -> Unit
) {
    val strings = LocalStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val txId = remember(existing) { existing?.transaction?.id ?: UUID.randomUUID().toString() }
    var selectedType by remember(existing, initialType) {
        mutableStateOf(existing?.transaction?.type ?: initialType)
    }
    var amountText by remember(existing) {
        mutableStateOf(
            existing?.transaction?.amountPaise?.let { Formatting.paiseToInputString(it) }.orEmpty()
        )
    }
    var dateMillis by remember(existing) {
        mutableLongStateOf(existing?.transaction?.dateMillis ?: System.currentTimeMillis())
    }
    var selectedAccountId by remember(existing, accounts) {
        mutableStateOf(
            existing?.transaction?.accountId
                ?: accounts.firstOrNull { !it.account.isArchived }?.account?.id
                ?: ""
        )
    }
    var selectedToAccountId by remember(existing, accounts) {
        mutableStateOf(
            existing?.transaction?.toAccountId
                ?: accounts.filter { !it.account.isArchived }.getOrNull(1)?.account?.id
                ?: ""
        )
    }
    var selectedCategoryId by remember(existing, selectedType, categories) {
        mutableStateOf(existing?.transaction?.categoryId)
    }
    var selectedPersonId by remember(existing, initialPersonId) {
        mutableStateOf(existing?.transaction?.personId ?: initialPersonId)
    }
    var sourceOrParty by remember(existing) {
        mutableStateOf(existing?.transaction?.sourceOrParty.orEmpty())
    }
    var paymentMethod by remember(existing) {
        mutableStateOf(existing?.transaction?.paymentMethod ?: PaymentMethod.CASH)
    }
    var description by remember(existing) {
        mutableStateOf(existing?.transaction?.description.orEmpty())
    }
    var notes by remember(existing) {
        mutableStateOf(existing?.transaction?.notes.orEmpty())
    }

    val attachments = remember(existing) {
        mutableStateListOf<AttachmentModel>().apply {
            if (existing != null) addAll(existing.attachments)
        }
    }

    var showDatePicker by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var showDuplicateDialog by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showAddCategoryDialog by remember { mutableStateOf(false) }
    var showAddPersonDialog by remember { mutableStateOf(false) }
    var isSaving by remember { mutableStateOf(false) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val copied = onCopyAttachment(uri, txId)
                if (copied != null) attachments.add(copied)
            }
        }
    }

    val documentPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val copied = onCopyAttachment(uri, txId)
                if (copied != null) attachments.add(copied)
            }
        }
    }

    fun submit(allowDuplicate: Boolean) {
        if (isSaving) return
        val paise = Formatting.parseRupeesToPaise(amountText)
        if (paise == null || paise <= 0L) {
            errorMsg = "Enter a valid positive amount"
            return
        }
        val effectiveCategoryId = if (selectedType == TransactionType.INCOME || selectedType == TransactionType.EXPENSE) {
            selectedCategoryId ?: categories.firstOrNull {
                it.kind == if (selectedType == TransactionType.INCOME) CategoryKind.INCOME else CategoryKind.EXPENSE
            }?.id
        } else null

        val now = System.currentTimeMillis()
        val tx = TransactionModel(
            id = txId,
            type = selectedType,
            amountPaise = paise,
            dateMillis = dateMillis,
            accountId = selectedAccountId,
            toAccountId = if (selectedType == TransactionType.TRANSFER) selectedToAccountId else null,
            categoryId = effectiveCategoryId,
            personId = if (selectedType in listOf(
                    TransactionType.LOAN_GIVEN,
                    TransactionType.LOAN_RECEIVED,
                    TransactionType.LOAN_COLLECTION,
                    TransactionType.LOAN_REPAYMENT
                )
            ) selectedPersonId else null,
            sourceOrParty = sourceOrParty.trim(),
            paymentMethod = paymentMethod,
            description = description.trim(),
            notes = notes.trim(),
            createdAtMillis = existing?.transaction?.createdAtMillis ?: now,
            updatedAtMillis = now
        )

        isSaving = true
        scope.launch {
            when (val res = onSave(tx, attachments.toList(), allowDuplicate)) {
                is SaveTransactionResult.Success -> {
                    isSaving = false
                    onBack()
                }
                is SaveTransactionResult.DuplicateDetected -> {
                    isSaving = false
                    showDuplicateDialog = true
                }
                is SaveTransactionResult.Error -> {
                    isSaving = false
                    errorMsg = res.message
                }
            }
        }
    }

    val visibleCategories = remember(categories, selectedType) {
        when (selectedType) {
            TransactionType.INCOME -> categories.filter { it.kind == CategoryKind.INCOME }
            TransactionType.EXPENSE -> categories.filter { it.kind == CategoryKind.EXPENSE }
            else -> emptyList()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(if (existing == null) strings.newTransaction else strings.editTransaction)
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = strings.cancel)
                    }
                },
                actions = {
                    if (existing != null) {
                        IconButton(
                            onClick = { showDeleteConfirm = true },
                            modifier = Modifier.testTag("delete_tx_button")
                        ) {
                            Icon(
                                Icons.Filled.Delete,
                                contentDescription = strings.delete,
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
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
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Transaction Type Horizontal Chips
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = strings.transactionType,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TransactionType.entries.forEach { t ->
                            FilterChip(
                                selected = selectedType == t,
                                onClick = {
                                    selectedType = t
                                    errorMsg = null
                                },
                                label = { Text(strings.transactionTypeLabel(t)) },
                                modifier = Modifier.testTag("tx_type_${t.name}")
                            )
                        }
                    }
                }
            }

            // Amount + Date Row
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = amountText,
                        onValueChange = { raw ->
                            if (raw.isEmpty() || raw.matches(Regex("^\\d*\\.?\\d{0,2}$"))) {
                                amountText = raw
                                errorMsg = null
                            }
                        },
                        label = { Text("${strings.amountLabel} (${prefs.currency.symbol})") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        textStyle = MaterialTheme.typography.titleLarge.copy(
                            fontFamily = JetBrainsMono,
                            fontWeight = FontWeight.Bold
                        ),
                        modifier = Modifier
                            .weight(1.2f)
                            .testTag("tx_amount_input")
                    )

                    OutlinedTextField(
                        value = Formatting.formatDate(dateMillis, prefs.dateFormat),
                        onValueChange = {},
                        readOnly = true,
                        label = { Text(strings.dateLabel) },
                        trailingIcon = {
                            IconButton(onClick = { showDatePicker = true }) {
                                Icon(Icons.Filled.CalendarToday, contentDescription = strings.dateLabel)
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .clickable { showDatePicker = true }
                    )
                }
            }

            // Account Selection (or From -> To for Transfer)
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    AccountDropdown(
                        label = if (selectedType == TransactionType.TRANSFER) strings.fromAccountLabel else strings.accountLabel,
                        accounts = accounts.filter { !it.account.isArchived },
                        selectedId = selectedAccountId,
                        currency = prefs.currency,
                        onSelect = { selectedAccountId = it }
                    )

                    if (selectedType == TransactionType.TRANSFER) {
                        AccountDropdown(
                            label = strings.toAccountLabel,
                            accounts = accounts.filter { !it.account.isArchived && it.account.id != selectedAccountId },
                            selectedId = selectedToAccountId,
                            currency = prefs.currency,
                            onSelect = { selectedToAccountId = it }
                        )
                    }
                }
            }

            // Category Selection for Income / Expense
            if (selectedType == TransactionType.INCOME || selectedType == TransactionType.EXPENSE) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = strings.categoryLabel,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            TextButton(onClick = { showAddCategoryDialog = true }) {
                                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(strings.addCategory)
                            }
                        }

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            val effectiveCat = selectedCategoryId ?: visibleCategories.firstOrNull()?.id
                            visibleCategories.forEach { cat ->
                                FilterChip(
                                    selected = effectiveCat == cat.id,
                                    onClick = { selectedCategoryId = cat.id },
                                    label = { Text(cat.localizedName(prefs.language)) }
                                )
                            }
                        }
                    }
                }
            }

            // Person Selector for Loan Transactions
            if (selectedType in listOf(
                    TransactionType.LOAN_GIVEN,
                    TransactionType.LOAN_RECEIVED,
                    TransactionType.LOAN_COLLECTION,
                    TransactionType.LOAN_REPAYMENT
                )
            ) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = strings.personLabel,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            TextButton(onClick = { showAddPersonDialog = true }) {
                                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(strings.addPerson)
                            }
                        }
                        PersonDropdown(
                            persons = persons,
                            selectedId = selectedPersonId,
                            onSelect = { selectedPersonId = it }
                        )
                    }
                }
            }

            // Income Source / Party
            if (selectedType == TransactionType.INCOME) {
                item {
                    OutlinedTextField(
                        value = sourceOrParty,
                        onValueChange = { sourceOrParty = it },
                        label = { Text(strings.incomeSourceLabel) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            // Payment Method
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = strings.paymentMethodLabel,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        PaymentMethod.entries.forEach { pm ->
                            FilterChip(
                                selected = paymentMethod == pm,
                                onClick = { paymentMethod = pm },
                                label = { Text(strings.paymentMethodLabel(pm)) }
                            )
                        }
                    }
                }
            }

            // Description & Notes
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = description,
                        onValueChange = { description = it },
                        label = { Text(strings.descriptionLabel) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("tx_description_input")
                    )
                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text(strings.notesLabel) },
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            // Attachments (Photo Picker + Document Picker)
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = strings.attachmentsLabel,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(
                            onClick = {
                                photoPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(strings.attachPhoto)
                        }
                        OutlinedButton(
                            onClick = {
                                documentPicker.launch(arrayOf("application/pdf", "image/*"))
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.AttachFile, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(strings.attachDocument)
                        }
                    }

                    attachments.forEach { att ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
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
                                if (att.mimeType.startsWith("image/")) {
                                    Image(
                                        painter = rememberAsyncImagePainter(File(att.localPath)),
                                        contentDescription = att.displayName,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                    )
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(MaterialTheme.colorScheme.primaryContainer),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            Icons.Filled.Description,
                                            contentDescription = att.displayName,
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(att.displayName, style = MaterialTheme.typography.bodyMedium, maxLines = 1)
                                    Text(
                                        "${(att.sizeBytes / 1024L).coerceAtLeast(1L)} KB",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(onClick = { attachments.remove(att) }) {
                                    Icon(Icons.Filled.Close, contentDescription = strings.delete)
                                }
                            }
                        }
                    }
                }
            }

            if (errorMsg != null) {
                item {
                    Text(
                        text = errorMsg!!,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }

            item {
                Button(
                    onClick = { submit(allowDuplicate = false) },
                    enabled = !isSaving,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("save_tx_button")
                ) {
                    Text(if (existing == null) strings.saveTransaction else strings.updateTransaction)
                }
                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }

    if (showDatePicker) {
        HisabDatePickerDialog(
            initialDateMillis = dateMillis,
            onDismiss = { showDatePicker = false },
            onConfirm = { picked ->
                dateMillis = picked
                showDatePicker = false
            }
        )
    }

    if (showDuplicateDialog) {
        AlertDialog(
            onDismissRequest = { showDuplicateDialog = false },
            title = { Text(strings.duplicateWarningTitle) },
            text = { Text(strings.duplicateWarningBody) },
            confirmButton = {
                Button(onClick = {
                    showDuplicateDialog = false
                    submit(allowDuplicate = true)
                }) {
                    Text(strings.saveAnyway)
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { showDuplicateDialog = false }) {
                    Text(strings.cancel)
                }
            }
        )
    }

    if (showDeleteConfirm && existing != null) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text(strings.delete) },
            text = { Text("Delete this transaction and recalculate balances?") },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    onClick = {
                        showDeleteConfirm = false
                        onDelete(existing.transaction.id)
                        onBack()
                    }
                ) {
                    Text(strings.delete)
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { showDeleteConfirm = false }) {
                    Text(strings.cancel)
                }
            }
        )
    }

    if (showAddCategoryDialog) {
        var catEn by remember { mutableStateOf("") }
        var catHi by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddCategoryDialog = false },
            title = { Text(strings.addCategory) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = catEn,
                        onValueChange = { catEn = it },
                        label = { Text("Name (English)") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = catHi,
                        onValueChange = { catHi = it },
                        label = { Text("नाम (हिन्दी)") },
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (catEn.isNotBlank()) {
                            val kind = if (selectedType == TransactionType.INCOME) CategoryKind.INCOME else CategoryKind.EXPENSE
                            onQuickAddCategory(catEn, catHi, kind, 0xFF0E5341)
                            showAddCategoryDialog = false
                        }
                    }
                ) {
                    Text(strings.save)
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { showAddCategoryDialog = false }) {
                    Text(strings.cancel)
                }
            }
        )
    }

    if (showAddPersonDialog) {
        var pName by remember { mutableStateOf("") }
        var pPhone by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddPersonDialog = false },
            title = { Text(strings.addPerson) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = pName,
                        onValueChange = { pName = it },
                        label = { Text(strings.personName) },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = pPhone,
                        onValueChange = { pPhone = it },
                        label = { Text(strings.mobileNumber) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (pName.isNotBlank()) {
                            onQuickAddPerson(pName, pPhone)
                            showAddPersonDialog = false
                        }
                    }
                ) {
                    Text(strings.save)
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { showAddPersonDialog = false }) {
                    Text(strings.cancel)
                }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountDropdown(
    label: String,
    accounts: List<AccountWithBalance>,
    selectedId: String,
    currency: com.example.domain.model.CurrencyOption,
    onSelect: (String) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val selected = accounts.firstOrNull { it.account.id == selectedId }
    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = !expanded }) {
        OutlinedTextField(
            value = selected?.let {
                "${it.account.name} (${Formatting.formatCurrency(it.currentBalancePaise, currency)})"
            } ?: "",
            onValueChange = {},
            readOnly = true,
            label = { Text(label) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            modifier = Modifier
                .fillMaxWidth()
                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            accounts.forEach { acc ->
                DropdownMenuItem(
                    text = {
                        Text("${acc.account.name} • ${Formatting.formatCurrency(acc.currentBalancePaise, currency)}")
                    },
                    onClick = {
                        onSelect(acc.account.id)
                        expanded = false
                    }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PersonDropdown(
    persons: List<PersonWithBalance>,
    selectedId: String?,
    onSelect: (String) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val selected = persons.firstOrNull { it.person.id == selectedId }
    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = !expanded }) {
        OutlinedTextField(
            value = selected?.person?.name ?: "",
            onValueChange = {},
            readOnly = true,
            label = { Text(LocalStrings.current.personLabel) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            modifier = Modifier
                .fillMaxWidth()
                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            persons.forEach { p ->
                DropdownMenuItem(
                    text = { Text(p.person.name) },
                    onClick = {
                        onSelect(p.person.id)
                        expanded = false
                    }
                )
            }
        }
    }
}
