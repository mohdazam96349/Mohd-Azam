package com.example.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CompareArrows
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.FamilyRestroom
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Laptop
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.MedicalServices
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Percent
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material.icons.filled.Store
import androidx.compose.material.icons.filled.TrendingDown
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.Work
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.model.AccountType
import com.example.domain.model.AppLanguage
import com.example.domain.model.CurrencyOption
import com.example.domain.model.DateFormatPattern
import com.example.domain.model.Formatting
import com.example.domain.model.TransactionDetails
import com.example.domain.model.TransactionType
import com.example.localization.LocalStrings
import com.example.ui.theme.ExpenseRed
import com.example.ui.theme.IncomeGreen
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.PayableOrange
import com.example.ui.theme.ReceivableBlue
import com.example.ui.theme.TransferPurple

fun iconForCategoryKey(key: String?): ImageVector = when (key) {
    "work" -> Icons.Filled.Work
    "store" -> Icons.Filled.Store
    "laptop" -> Icons.Filled.Laptop
    "percent" -> Icons.Filled.Percent
    "trending_up" -> Icons.Filled.TrendingUp
    "home" -> Icons.Filled.Home
    "payments" -> Icons.Filled.Payments
    "restaurant" -> Icons.Filled.Restaurant
    "shopping_bag" -> Icons.Filled.ShoppingBag
    "local_gas_station" -> Icons.Filled.LocalGasStation
    "directions_car" -> Icons.Filled.DirectionsCar
    "bolt" -> Icons.Filled.Bolt
    "smartphone" -> Icons.Filled.Smartphone
    "wifi" -> Icons.Filled.Wifi
    "medical_services" -> Icons.Filled.MedicalServices
    "school" -> Icons.Filled.School
    "apartment" -> Icons.Filled.Home
    "movie" -> Icons.Filled.Movie
    "family_restroom" -> Icons.Filled.FamilyRestroom
    "person" -> Icons.Filled.Person
    else -> Icons.Filled.Category
}

fun iconForAccountType(type: AccountType): ImageVector = when (type) {
    AccountType.CASH -> Icons.Filled.Payments
    AccountType.SAVINGS_BANK, AccountType.CURRENT_BANK -> Icons.Filled.AccountBalance
    AccountType.UPI -> Icons.Filled.Smartphone
    AccountType.OTHER -> Icons.Filled.AccountBalanceWallet
}

@Composable
fun TransactionRowCard(
    item: TransactionDetails,
    currency: CurrencyOption,
    dateFormat: DateFormatPattern,
    language: AppLanguage,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalStrings.current
    val tx = item.transaction

    val (accentColor, iconVector, signPrefix) = when (tx.type) {
        TransactionType.INCOME -> Triple(
            IncomeGreen,
            iconForCategoryKey(item.category?.iconKey ?: "trending_up"),
            "+"
        )
        TransactionType.EXPENSE -> Triple(
            ExpenseRed,
            iconForCategoryKey(item.category?.iconKey ?: "category"),
            "-"
        )
        TransactionType.TRANSFER -> Triple(
            TransferPurple,
            Icons.AutoMirrored.Filled.CompareArrows,
            ""
        )
        TransactionType.LOAN_GIVEN -> Triple(
            ReceivableBlue,
            Icons.Filled.Person,
            "-"
        )
        TransactionType.LOAN_COLLECTION -> Triple(
            IncomeGreen,
            Icons.Filled.Person,
            "+"
        )
        TransactionType.LOAN_RECEIVED -> Triple(
            PayableOrange,
            Icons.Filled.Person,
            "+"
        )
        TransactionType.LOAN_REPAYMENT -> Triple(
            PayableOrange,
            Icons.Filled.Person,
            "-"
        )
    }

    val title = when {
        tx.type == TransactionType.TRANSFER ->
            "${item.accountName} → ${item.toAccountName.orEmpty()}"
        item.category != null -> item.category.localizedName(language)
        item.personName != null -> "${item.personName} • ${strings.transactionTypeLabel(tx.type)}"
        tx.description.isNotBlank() -> tx.description
        else -> strings.transactionTypeLabel(tx.type)
    }

    val subtitleParts = buildList {
        add(Formatting.formatDate(tx.dateMillis, dateFormat))
        if (tx.type != TransactionType.TRANSFER) {
            add(item.accountName)
        }
        val extra = tx.description.ifBlank { tx.sourceOrParty }
        if (extra.isNotBlank() && extra != title) {
            add(extra)
        }
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        shape = RoundedCornerShape(16.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(accentColor.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = iconVector,
                    contentDescription = title,
                    tint = accentColor,
                    modifier = Modifier.size(22.dp)
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = subtitleParts.joinToString(" • "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (item.attachments.isNotEmpty()) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Icon(
                            imageVector = Icons.Filled.AttachFile,
                            contentDescription = strings.attachmentsLabel,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "$signPrefix${Formatting.formatCurrency(tx.amountPaise, currency)}",
                    style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMono),
                    color = accentColor,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = strings.paymentMethodLabel(tx.paymentMethod),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun EmptyLedgerView(
    title: String,
    subtitle: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_empty_ledger),
                contentDescription = title,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(108.dp)
                    .clip(RoundedCornerShape(18.dp))
            )
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            if (actionLabel != null && onAction != null) {
                Spacer(modifier = Modifier.height(14.dp))
                Button(onClick = onAction) {
                    Text(actionLabel)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HisabDatePickerDialog(
    initialDateMillis: Long,
    onDismiss: () -> Unit,
    onConfirm: (Long) -> Unit
) {
    val strings = LocalStrings.current
    val state = rememberDatePickerState(initialSelectedDateMillis = initialDateMillis)
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = {
                    val picked = state.selectedDateMillis ?: initialDateMillis
                    onConfirm(Formatting.startOfDay(picked) + 12L * 3600L * 1000L)
                }
            ) {
                Text(strings.confirm)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(strings.cancel)
            }
        }
    ) {
        DatePicker(state = state)
    }
}
