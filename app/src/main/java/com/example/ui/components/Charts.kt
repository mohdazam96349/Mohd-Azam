package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.model.AppLanguage
import com.example.domain.model.CategorySpend
import com.example.domain.model.CurrencyOption
import com.example.domain.model.Formatting
import com.example.domain.model.MonthlyPoint
import com.example.ui.theme.ExpenseRed
import com.example.ui.theme.IncomeGreen
import com.example.ui.theme.JetBrainsMono

@Composable
fun IncomeVsExpenseBarChart(
    incomePaise: Long,
    expensePaise: Long,
    incomeLabel: String,
    expenseLabel: String,
    currency: CurrencyOption,
    modifier: Modifier = Modifier
) {
    val maxVal = maxOf(incomePaise, expensePaise, 100L).toFloat()
    val incomeProgress by animateFloatAsState(
        targetValue = (incomePaise / maxVal).coerceIn(0f, 1f),
        animationSpec = tween(550),
        label = "income_bar"
    )
    val expenseProgress by animateFloatAsState(
        targetValue = (expensePaise / maxVal).coerceIn(0f, 1f),
        animationSpec = tween(550),
        label = "expense_bar"
    )

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        BarMetricLine(
            label = incomeLabel,
            amountText = Formatting.formatCurrency(incomePaise, currency),
            fraction = incomeProgress,
            barColor = IncomeGreen
        )
        BarMetricLine(
            label = expenseLabel,
            amountText = Formatting.formatCurrency(expensePaise, currency),
            fraction = expenseProgress,
            barColor = ExpenseRed
        )
    }
}

@Composable
private fun BarMetricLine(
    label: String,
    amountText: String,
    fraction: Float,
    barColor: Color
) {
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = amountText,
                style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMono),
                color = barColor,
                fontWeight = FontWeight.Bold
            )
        }
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(12.dp)
        ) {
            val radius = CornerRadius(size.height / 2f, size.height / 2f)
            drawRoundRect(color = trackColor, cornerRadius = radius)
            if (fraction > 0f) {
                drawRoundRect(
                    color = barColor,
                    size = Size(width = (size.width * fraction).coerceAtLeast(size.height), height = size.height),
                    cornerRadius = radius
                )
            }
        }
    }
}

@Composable
fun MonthlyFinancialChart(
    points: List<MonthlyPoint>,
    currency: CurrencyOption,
    incomeLabel: String,
    expenseLabel: String,
    modifier: Modifier = Modifier
) {
    if (points.isEmpty()) return
    val maxVal = points.maxOf { maxOf(it.incomePaise, it.expensePaise) }.coerceAtLeast(100L).toFloat()
    val outlineColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
    var selectedIdx by remember(points) { mutableIntStateOf(points.lastIndex) }
    val selected = points.getOrNull(selectedIdx)

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (selected != null) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                shape = RoundedCornerShape(12.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = selected.label,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            text = "+${Formatting.formatCompactCurrency(selected.incomePaise, currency)}",
                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMono),
                            color = IncomeGreen
                        )
                        Text(
                            text = "-${Formatting.formatCompactCurrency(selected.expensePaise, currency)}",
                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMono),
                            color = ExpenseRed
                        )
                    }
                }
            }
        }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(145.dp)
        ) {
            val count = points.size
            val groupWidth = size.width / count
            val barWidth = (groupWidth * 0.28f).coerceIn(10f, 28f)
            val gap = (barWidth * 0.28f).coerceAtLeast(4f)
            val chartBottom = size.height - 6f
            val chartHeight = chartBottom - 8f

            // Baseline & mid gridline
            drawLine(
                color = outlineColor,
                start = Offset(0f, chartBottom),
                end = Offset(size.width, chartBottom),
                strokeWidth = 1.5f
            )
            drawLine(
                color = outlineColor.copy(alpha = 0.25f),
                start = Offset(0f, chartBottom - chartHeight * 0.5f),
                end = Offset(size.width, chartBottom - chartHeight * 0.5f),
                strokeWidth = 1f
            )

            points.forEachIndexed { idx, pt ->
                val centerX = groupWidth * idx + groupWidth / 2f
                val incH = (pt.incomePaise / maxVal) * chartHeight
                val expH = (pt.expensePaise / maxVal) * chartHeight

                if (incH > 0f) {
                    drawRoundRect(
                        color = IncomeGreen,
                        topLeft = Offset(centerX - gap / 2f - barWidth, chartBottom - incH),
                        size = Size(barWidth, incH),
                        cornerRadius = CornerRadius(6f, 6f)
                    )
                } else {
                    drawRoundRect(
                        color = IncomeGreen.copy(alpha = 0.2f),
                        topLeft = Offset(centerX - gap / 2f - barWidth, chartBottom - 4f),
                        size = Size(barWidth, 4f),
                        cornerRadius = CornerRadius(2f, 2f)
                    )
                }

                if (expH > 0f) {
                    drawRoundRect(
                        color = ExpenseRed,
                        topLeft = Offset(centerX + gap / 2f, chartBottom - expH),
                        size = Size(barWidth, expH),
                        cornerRadius = CornerRadius(6f, 6f)
                    )
                } else {
                    drawRoundRect(
                        color = ExpenseRed.copy(alpha = 0.2f),
                        topLeft = Offset(centerX + gap / 2f, chartBottom - 4f),
                        size = Size(barWidth, 4f),
                        cornerRadius = CornerRadius(2f, 2f)
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceAround
        ) {
            points.forEachIndexed { idx, pt ->
                val isSelected = idx == selectedIdx
                Text(
                    text = pt.label,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                    color = if (isSelected) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { selectedIdx = idx }
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            LegendDot(color = IncomeGreen, text = incomeLabel)
            Spacer(modifier = Modifier.width(16.dp))
            LegendDot(color = ExpenseRed, text = expenseLabel)
        }
    }
}

@Composable
private fun LegendDot(color: Color, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
fun ExpensePieChart(
    items: List<CategorySpend>,
    currency: CurrencyOption,
    language: AppLanguage,
    totalLabel: String,
    emptyText: String,
    modifier: Modifier = Modifier
) {
    if (items.isEmpty()) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .padding(vertical = 18.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = emptyText,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        return
    }

    val totalPaise = items.sumOf { it.amountPaise }
    val sweepProgress by animateFloatAsState(
        targetValue = 1f,
        animationSpec = tween(650),
        label = "pie_sweep"
    )

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Box(
            modifier = Modifier.size(136.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.size(136.dp)) {
                val strokeWidth = 28.dp.toPx()
                val inset = strokeWidth / 2f
                val arcSize = Size(size.width - strokeWidth, size.height - strokeWidth)
                var startAngle = -90f
                items.forEach { cat ->
                    val sliceSweep = (cat.percentage / 100f) * 360f * sweepProgress
                    if (sliceSweep > 0.5f) {
                        drawArc(
                            color = Color(cat.colorHex),
                            startAngle = startAngle,
                            sweepAngle = (sliceSweep - 2f).coerceAtLeast(1f),
                            useCenter = false,
                            topLeft = Offset(inset, inset),
                            size = arcSize,
                            style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
                        )
                    }
                    startAngle += sliceSweep
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = totalLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = Formatting.formatCompactCurrency(totalPaise, currency),
                    style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMono),
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            items.take(5).forEach { item ->
                val catName = if (language == AppLanguage.HINDI) item.nameHi else item.nameEn
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(Color(item.colorHex))
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = catName,
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "${item.percentage.toInt()}%",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
