package com.example.ui.screens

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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.local.AppPreferences
import com.example.domain.model.Formatting
import com.example.domain.model.SavingsGoalModel
import com.example.localization.LocalStrings
import com.example.ui.components.EmptyLedgerView
import com.example.ui.components.HisabDatePickerDialog
import com.example.ui.theme.ChartPalette
import com.example.ui.theme.IncomeGreen
import com.example.ui.theme.JetBrainsMono

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SavingsScreen(
    goals: List<SavingsGoalModel>,
    prefs: AppPreferences,
    onSaveGoal: (SavingsGoalModel?, String, Long, Long, Long?, String, Long) -> Unit,
    onDeleteGoal: (String) -> Unit,
    onAddContribution: (String, Long, String?, Long, String) -> Unit,
    onBack: () -> Unit
) {
    val strings = LocalStrings.current
    var showCreateDialog by remember { mutableStateOf(false) }
    var editingGoal by remember { mutableStateOf<SavingsGoalModel?>(null) }
    var contributeGoal by remember { mutableStateOf<SavingsGoalModel?>(null) }

    val totalTarget = goals.sumOf { it.targetAmountPaise }
    val totalSaved = goals.sumOf { it.savedAmountPaise }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(strings.savingsGoals) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = strings.cancel)
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showCreateDialog = true },
                modifier = Modifier.testTag("add_goal_fab")
            ) {
                Icon(Icons.Filled.Add, contentDescription = strings.addSavingsGoal)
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
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(strings.totalSavings, style = MaterialTheme.typography.labelLarge)
                            Text(
                                Formatting.formatCurrency(totalSaved, prefs.currency),
                                style = MaterialTheme.typography.headlineSmall.copy(fontFamily = JetBrainsMono),
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(strings.targetAmount, style = MaterialTheme.typography.labelSmall)
                            Text(
                                Formatting.formatCurrency(totalTarget, prefs.currency),
                                style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMono),
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }

            if (goals.isEmpty()) {
                item {
                    EmptyLedgerView(
                        title = strings.savingsGoals,
                        subtitle = strings.addSavingsGoal,
                        actionLabel = strings.addSavingsGoal,
                        onAction = { showCreateDialog = true }
                    )
                }
            } else {
                items(goals, key = { it.id }) { goal ->
                    SavingsGoalCard(
                        goal = goal,
                        prefs = prefs,
                        onAddContribution = { contributeGoal = goal },
                        onEdit = { editingGoal = goal },
                        onDelete = { onDeleteGoal(goal.id) }
                    )
                }
            }

            item { Spacer(modifier = Modifier.height(72.dp)) }
        }
    }

    if (showCreateDialog) {
        AddEditSavingsGoalDialog(
            existing = null,
            prefs = prefs,
            onSave = { name, target, saved, targetDate, notes, colorHex ->
                onSaveGoal(null, name, target, saved, targetDate, notes, colorHex)
                showCreateDialog = false
            },
            onDismiss = { showCreateDialog = false }
        )
    }

    editingGoal?.let { g ->
        AddEditSavingsGoalDialog(
            existing = g,
            prefs = prefs,
            onSave = { name, target, saved, targetDate, notes, colorHex ->
                onSaveGoal(g, name, target, saved, targetDate, notes, colorHex)
                editingGoal = null
            },
            onDismiss = { editingGoal = null }
        )
    }

    contributeGoal?.let { g ->
        AddContributionDialog(
            goal = g,
            prefs = prefs,
            onConfirm = { amountPaise, notes ->
                onAddContribution(g.id, amountPaise, null, System.currentTimeMillis(), notes)
                contributeGoal = null
            },
            onDismiss = { contributeGoal = null }
        )
    }
}

@Composable
private fun SavingsGoalCard(
    goal: SavingsGoalModel,
    prefs: AppPreferences,
    onAddContribution: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val strings = LocalStrings.current
    val accent = Color(goal.colorHex)

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Filled.Savings, contentDescription = null, tint = accent)
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(goal.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        goal.targetDateMillis?.let {
                            Text(
                                "${strings.dueDateLabel}: ${Formatting.formatDate(it, prefs.dateFormat)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                Row {
                    IconButton(onClick = onEdit) {
                        Icon(Icons.Filled.Edit, contentDescription = strings.editSavingsGoal)
                    }
                    IconButton(onClick = onDelete) {
                        Icon(Icons.Filled.Delete, contentDescription = strings.delete, tint = MaterialTheme.colorScheme.error)
                    }
                }
            }

            LinearProgressIndicator(
                progress = { goal.progressFraction },
                color = accent,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(10.dp)
                    .clip(RoundedCornerShape(5.dp))
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    "${strings.savedAmount}: ${Formatting.formatCurrency(goal.savedAmountPaise, prefs.currency)}",
                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMono),
                    color = IncomeGreen
                )
                Text(
                    "${goal.progressPercent}%",
                    style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMono),
                    color = accent,
                    fontWeight = FontWeight.Bold
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "${strings.remainingAmount}: ${Formatting.formatCurrency(goal.remainingAmountPaise, prefs.currency)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Button(onClick = onAddContribution) {
                    Text(strings.addContribution)
                }
            }
        }
    }
}

@Composable
private fun AddEditSavingsGoalDialog(
    existing: SavingsGoalModel?,
    prefs: AppPreferences,
    onSave: (String, Long, Long, Long?, String, Long) -> Unit,
    onDismiss: () -> Unit
) {
    val strings = LocalStrings.current
    var name by remember { mutableStateOf(existing?.name.orEmpty()) }
    var targetText by remember {
        mutableStateOf(existing?.targetAmountPaise?.let { Formatting.paiseToInputString(it) }.orEmpty())
    }
    var savedText by remember {
        mutableStateOf(existing?.savedAmountPaise?.let { Formatting.paiseToInputString(it) }.orEmpty())
    }
    var targetDateMillis by remember { mutableStateOf(existing?.targetDateMillis) }
    var notes by remember { mutableStateOf(existing?.notes.orEmpty()) }
    var showDatePicker by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) strings.addSavingsGoal else strings.editSavingsGoal) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(strings.goalName) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("goal_name_input")
                )
                OutlinedTextField(
                    value = targetText,
                    onValueChange = { if (it.isEmpty() || it.matches(Regex("^\\d*\\.?\\d{0,2}$"))) targetText = it },
                    label = { Text("${strings.targetAmount} (${prefs.currency.symbol})") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = savedText,
                    onValueChange = { if (it.isEmpty() || it.matches(Regex("^\\d*\\.?\\d{0,2}$"))) savedText = it },
                    label = { Text("${strings.savedAmount} (${prefs.currency.symbol})") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedButton(onClick = { showDatePicker = true }, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Filled.CalendarToday, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        targetDateMillis?.let { Formatting.formatDate(it, prefs.dateFormat) }
                            ?: strings.targetDateOptional
                    )
                }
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
            Button(onClick = {
                val targetPaise = Formatting.parseRupeesToPaise(targetText) ?: 0L
                val savedPaise = Formatting.parseRupeesToPaise(savedText) ?: 0L
                if (name.isNotBlank() && targetPaise > 0L) {
                    onSave(
                        name,
                        targetPaise,
                        savedPaise,
                        targetDateMillis,
                        notes,
                        existing?.colorHex ?: 0xFF0E5341
                    )
                }
            }) { Text(strings.save) }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) { Text(strings.cancel) }
        }
    )

    if (showDatePicker) {
        HisabDatePickerDialog(
            initialDateMillis = targetDateMillis ?: System.currentTimeMillis(),
            onDismiss = { showDatePicker = false },
            onConfirm = { picked ->
                targetDateMillis = picked
                showDatePicker = false
            }
        )
    }
}

@Composable
private fun AddContributionDialog(
    goal: SavingsGoalModel,
    prefs: AppPreferences,
    onConfirm: (Long, String) -> Unit,
    onDismiss: () -> Unit
) {
    val strings = LocalStrings.current
    var amountText by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("${strings.addContribution} — ${goal.name}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { if (it.isEmpty() || it.matches(Regex("^\\d*\\.?\\d{0,2}$"))) amountText = it },
                    label = { Text("${strings.amountLabel} (${prefs.currency.symbol})") },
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
            Button(onClick = {
                val paise = Formatting.parseRupeesToPaise(amountText) ?: 0L
                if (paise > 0L) onConfirm(paise, notes)
            }) { Text(strings.save) }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) { Text(strings.cancel) }
        }
    )
}
