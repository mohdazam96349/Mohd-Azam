package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.local.AppPreferences
import com.example.domain.model.Formatting
import com.example.domain.model.PersonWithBalance
import com.example.domain.model.ReminderModel
import com.example.domain.model.TransactionDetails
import com.example.domain.model.TransactionType
import com.example.localization.LocalStrings
import com.example.ui.components.HisabDatePickerDialog
import com.example.ui.components.TransactionRowCard
import com.example.ui.theme.ExpenseRed
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.IncomeGreen
import com.example.ui.theme.JetBrainsMono
import java.util.Calendar

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CalendarScreen(
    transactions: List<TransactionDetails>,
    persons: List<PersonWithBalance>,
    reminders: List<ReminderModel>,
    prefs: AppPreferences,
    onSaveReminder: (String, Long?, Long, String?, String) -> Unit,
    onToggleReminder: (ReminderModel) -> Unit,
    onDeleteReminder: (String) -> Unit,
    onBack: () -> Unit
) {
    val strings = LocalStrings.current
    val todayCal = remember { Calendar.getInstance() }
    var currentYear by remember { mutableIntStateOf(todayCal.get(Calendar.YEAR)) }
    var currentMonth by remember { mutableIntStateOf(todayCal.get(Calendar.MONTH)) }
    var selectedDayMillis by remember { mutableLongStateOf(Formatting.startOfDay(System.currentTimeMillis())) }
    var showAddReminder by remember { mutableStateOf(false) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ ->
        showAddReminder = true
    }

    val monthStart = Formatting.startOfMonth(currentYear, currentMonth)
    val monthEnd = Formatting.endOfMonth(currentYear, currentMonth)
    val monthTx = transactions.filter { it.transaction.dateMillis in monthStart..monthEnd }
    val monthIncome = monthTx.filter { it.transaction.type == TransactionType.INCOME }.sumOf { it.transaction.amountPaise }
    val monthExpense = monthTx.filter { it.transaction.type == TransactionType.EXPENSE }.sumOf { it.transaction.amountPaise }

    val dayStart = Formatting.startOfDay(selectedDayMillis)
    val dayEnd = Formatting.endOfDay(selectedDayMillis)
    val selectedDayTx = transactions.filter { it.transaction.dateMillis in dayStart..dayEnd }
    val selectedDayReminders = reminders.filter { it.dueDateMillis in dayStart..dayEnd }
    val selectedDayDuePersons = persons.filter { p ->
        val d = p.person.dueDateMillis
        d != null && d in dayStart..dayEnd && p.currentOutstandingPaise != 0L
    }

    val upcomingDuePersons = persons.filter {
        it.person.dueDateMillis != null && it.currentOutstandingPaise != 0L
    }.sortedBy { it.person.dueDateMillis }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(strings.financialCalendar) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = strings.cancel)
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        showAddReminder = true
                    }
                }
            ) {
                Icon(Icons.Filled.Add, contentDescription = strings.addReminder)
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
            // Month Header & Monthly Totals
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(onClick = {
                                if (currentMonth == 0) {
                                    currentMonth = 11
                                    currentYear--
                                } else {
                                    currentMonth--
                                }
                            }) {
                                Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Previous Month")
                            }
                            Text(
                                text = Formatting.monthYearLabel(currentYear, currentMonth),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            IconButton(onClick = {
                                if (currentMonth == 11) {
                                    currentMonth = 0
                                    currentYear++
                                } else {
                                    currentMonth++
                                }
                            }) {
                                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next Month")
                            }
                        }

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(strings.typeIncome, style = MaterialTheme.typography.labelSmall)
                                Text(
                                    Formatting.formatCompactCurrency(monthIncome, prefs.currency),
                                    style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMono),
                                    color = IncomeGreen,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(strings.typeExpense, style = MaterialTheme.typography.labelSmall)
                                Text(
                                    Formatting.formatCompactCurrency(monthExpense, prefs.currency),
                                    style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMono),
                                    color = ExpenseRed,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(strings.netSavings, style = MaterialTheme.typography.labelSmall)
                                Text(
                                    Formatting.formatCompactCurrency(monthIncome - monthExpense, prefs.currency),
                                    style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMono),
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        CalendarMonthGrid(
                            year = currentYear,
                            monthZeroBased = currentMonth,
                            selectedDayMillis = selectedDayMillis,
                            transactions = monthTx,
                            reminders = reminders,
                            persons = persons,
                            onSelectDay = { selectedDayMillis = it }
                        )
                    }
                }
            }

            // Selected Day Entries
            item {
                Text(
                    text = "${strings.transactionsOnDate} (${Formatting.formatDate(selectedDayMillis, prefs.dateFormat)})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }

            if (selectedDayTx.isEmpty() && selectedDayReminders.isEmpty() && selectedDayDuePersons.isEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = strings.noTransactionsYet,
                            modifier = Modifier.padding(16.dp),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            items(selectedDayDuePersons, key = { "due_${it.person.id}" }) { p ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = GoldAccent.copy(alpha = 0.12f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.NotificationsActive, contentDescription = null, tint = GoldAccent)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("${p.person.name} (${strings.dueDateLabel})", fontWeight = FontWeight.SemiBold)
                        }
                        Text(
                            Formatting.formatCurrency(p.absoluteOutstandingPaise, prefs.currency),
                            style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMono),
                            color = GoldAccent
                        )
                    }
                }
            }

            items(selectedDayReminders, key = { "rem_${it.id}" }) { rem ->
                ReminderCard(rem, prefs, onToggle = { onToggleReminder(rem) }, onDelete = { onDeleteReminder(rem.id) })
            }

            items(selectedDayTx, key = { it.transaction.id }) { tx ->
                TransactionRowCard(tx, prefs.currency, prefs.dateFormat, prefs.language, onClick = {})
            }

            // Upcoming Due Dates & Reminders
            if (upcomingDuePersons.isNotEmpty() || reminders.isNotEmpty()) {
                item {
                    Text(
                        text = strings.upcomingDueDates,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
                items(upcomingDuePersons.take(5), key = { "up_${it.person.id}" }) { p ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 1.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(p.person.name, fontWeight = FontWeight.SemiBold)
                                p.person.dueDateMillis?.let {
                                    Text(
                                        Formatting.formatDate(it, prefs.dateFormat),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Text(
                                Formatting.formatCurrency(p.absoluteOutstandingPaise, prefs.currency),
                                style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMono),
                                color = GoldAccent
                            )
                        }
                    }
                }
                items(reminders.filter { !it.isCompleted }, key = { "allrem_${it.id}" }) { rem ->
                    ReminderCard(rem, prefs, onToggle = { onToggleReminder(rem) }, onDelete = { onDeleteReminder(rem.id) })
                }
            }

            item { Spacer(modifier = Modifier.height(72.dp)) }
        }
    }

    if (showAddReminder) {
        AddReminderDialog(
            initialDateMillis = selectedDayMillis,
            prefs = prefs,
            onSave = { title, amountPaise, date, notes ->
                onSaveReminder(title, amountPaise, date, null, notes)
                showAddReminder = false
            },
            onDismiss = { showAddReminder = false }
        )
    }
}

@Composable
private fun CalendarMonthGrid(
    year: Int,
    monthZeroBased: Int,
    selectedDayMillis: Long,
    transactions: List<TransactionDetails>,
    reminders: List<ReminderModel>,
    persons: List<PersonWithBalance>,
    onSelectDay: (Long) -> Unit
) {
    val firstCal = Calendar.getInstance().apply {
        clear()
        set(Calendar.YEAR, year)
        set(Calendar.MONTH, monthZeroBased)
        set(Calendar.DAY_OF_MONTH, 1)
    }
    val daysInMonth = firstCal.getActualMaximum(Calendar.DAY_OF_MONTH)
    val startOffset = (firstCal.get(Calendar.DAY_OF_WEEK) - Calendar.SUNDAY + 7) % 7

    val txDaysIncome = transactions
        .filter { it.transaction.type == TransactionType.INCOME }
        .map { Formatting.startOfDay(it.transaction.dateMillis) }
        .toSet()
    val txDaysExpense = transactions
        .filter { it.transaction.type == TransactionType.EXPENSE }
        .map { Formatting.startOfDay(it.transaction.dateMillis) }
        .toSet()
    val dueDays = (reminders.filter { !it.isCompleted }.map { Formatting.startOfDay(it.dueDateMillis) } +
        persons.mapNotNull { it.person.dueDateMillis?.let(Formatting::startOfDay) }).toSet()

    val dayLabels = listOf("S", "M", "T", "W", "T", "F", "S")
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(modifier = Modifier.fillMaxWidth()) {
            dayLabels.forEach { d ->
                Text(
                    text = d,
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        val totalCells = startOffset + daysInMonth
        val rows = (totalCells + 6) / 7
        for (r in 0 until rows) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                for (c in 0 until 7) {
                    val idx = r * 7 + c
                    val dayNum = idx - startOffset + 1
                    if (dayNum in 1..daysInMonth) {
                        val dayCal = Calendar.getInstance().apply {
                            clear()
                            set(Calendar.YEAR, year)
                            set(Calendar.MONTH, monthZeroBased)
                            set(Calendar.DAY_OF_MONTH, dayNum)
                        }
                        val dayMillis = Formatting.startOfDay(dayCal.timeInMillis)
                        val isSelected = dayMillis == Formatting.startOfDay(selectedDayMillis)
                        val hasInc = dayMillis in txDaysIncome
                        val hasExp = dayMillis in txDaysExpense
                        val hasDue = dayMillis in dueDays

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .aspectRatio(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (isSelected) MaterialTheme.colorScheme.primaryContainer
                                    else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                                )
                                .then(
                                    if (isSelected) Modifier.border(
                                        1.5.dp,
                                        MaterialTheme.colorScheme.primary,
                                        RoundedCornerShape(10.dp)
                                    ) else Modifier
                                )
                                .clickable { onSelectDay(dayMillis) },
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = "$dayNum",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                    if (hasInc) Box(Modifier.size(5.dp).clip(CircleShape).background(IncomeGreen))
                                    if (hasExp) Box(Modifier.size(5.dp).clip(CircleShape).background(ExpenseRed))
                                    if (hasDue) Box(Modifier.size(5.dp).clip(CircleShape).background(GoldAccent))
                                }
                            }
                        }
                    } else {
                        Spacer(modifier = Modifier.weight(1f).aspectRatio(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun ReminderCard(
    reminder: ReminderModel,
    prefs: AppPreferences,
    onToggle: () -> Unit,
    onDelete: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(checked = reminder.isCompleted, onCheckedChange = { onToggle() })
            Column(modifier = Modifier.weight(1f)) {
                Text(reminder.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                Text(
                    Formatting.formatDate(reminder.dueDateMillis, prefs.dateFormat),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            reminder.amountPaise?.let {
                Text(
                    Formatting.formatCurrency(it, prefs.currency),
                    style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMono),
                    color = GoldAccent
                )
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Filled.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error)
            }
        }
    }
}

@Composable
private fun AddReminderDialog(
    initialDateMillis: Long,
    prefs: AppPreferences,
    onSave: (String, Long?, Long, String) -> Unit,
    onDismiss: () -> Unit
) {
    val strings = LocalStrings.current
    var title by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf("") }
    var dateMillis by remember { mutableLongStateOf(initialDateMillis) }
    var notes by remember { mutableStateOf("") }
    var showDatePicker by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings.addReminder) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text(strings.reminderTitle) },
                    singleLine = true
                )
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { if (it.isEmpty() || it.matches(Regex("^\\d*\\.?\\d{0,2}$"))) amountText = it },
                    label = { Text("${strings.amountLabel} (${prefs.currency.symbol})") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true
                )
                OutlinedButton(onClick = { showDatePicker = true }, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Filled.CalendarToday, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(Formatting.formatDate(dateMillis, prefs.dateFormat))
                }
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text(strings.notesLabel) },
                    singleLine = true
                )
            }
        },
        confirmButton = {
            Button(onClick = {
                if (title.isNotBlank()) {
                    onSave(title, Formatting.parseRupeesToPaise(amountText), dateMillis, notes)
                }
            }) { Text(strings.save) }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) { Text(strings.cancel) }
        }
    )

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
}
