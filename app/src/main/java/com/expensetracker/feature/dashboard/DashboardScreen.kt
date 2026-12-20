package com.expensetracker.feature.dashboard

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.expensetracker.domain.model.BudgetProgress
import com.expensetracker.domain.model.CategorySpend
import com.expensetracker.domain.model.TimePeriod
import com.expensetracker.domain.model.toEpochMillisRange
import com.expensetracker.feature.transactions.CustomDateRangeDialog
import com.expensetracker.feature.transactions.TransactionItem
import com.expensetracker.feature.transactions.TransactionWithCategory
import java.text.NumberFormat
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

// ─── Screen ──────────────────────────────────────────────────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    viewModel: DashboardViewModel = hiltViewModel(),
) {
    val selectedPeriod by viewModel.selectedPeriod.collectAsStateWithLifecycle()
    val totalSpent by viewModel.totalSpent.collectAsStateWithLifecycle()
    val spendingByCategory by viewModel.spendingByCategory.collectAsStateWithLifecycle()
    val budgetProgressList by viewModel.budgetProgress.collectAsStateWithLifecycle()
    val matchingGlobalBudgetLimit by viewModel.matchingGlobalBudgetLimit.collectAsStateWithLifecycle()
    val selectedCategoryDrillDown by viewModel.selectedCategoryDrillDown.collectAsStateWithLifecycle()
    val drillDownTransactions by viewModel.drillDownTransactions.collectAsStateWithLifecycle()

    var showDateRangePicker by remember { mutableStateOf(false) }

    if (showDateRangePicker) {
        CustomDateRangeDialog(
            onDismiss = { showDateRangePicker = false },
            onConfirm = { startMillis, endMillis ->
                viewModel.selectPeriod(TimePeriod.Custom(startMillis, endMillis))
                showDateRangePicker = false
            },
        )
    }

    // Drill-down bottom sheet
    if (selectedCategoryDrillDown != null) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { viewModel.selectCategoryDrillDown(null) },
            sheetState = sheetState,
            dragHandle = { BottomSheetDefaults.DragHandle() },
        ) {
            CategoryTransactionsDrillDown(
                categorySpend = selectedCategoryDrillDown!!,
                transactions = drillDownTransactions,
            )
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Period filter chips
        DashboardPeriodFilterRow(
            selected = selectedPeriod,
            onSelect = { period ->
                if (period is TimePeriod.Custom) {
                    showDateRangePicker = true
                } else {
                    viewModel.selectPeriod(period)
                }
            },
        )

        HorizontalDivider()

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // 1. Total Spent Summary Card
            item {
                TotalSpentCard(
                    totalSpent = totalSpent,
                    budgetLimit = matchingGlobalBudgetLimit,
                    period = selectedPeriod,
                )
            }

            // 2. Spending by Category Chart
            item {
                SpendingChartCard(
                    spendingByCategory = spendingByCategory,
                    onBarClick = { spend -> viewModel.selectCategoryDrillDown(spend) },
                )
            }

            // 3. Category Breakdown Legend / List
            if (spendingByCategory.isNotEmpty()) {
                item {
                    CategoryBreakdownCard(
                        spendingByCategory = spendingByCategory,
                        totalSpent = totalSpent,
                        onCategoryClick = { spend -> viewModel.selectCategoryDrillDown(spend) },
                    )
                }
            }

            // 4. Budgets Header
            item {
                Text(
                    text = "Presupuestos",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
            }

            // 5. Budget Progress Bars — only for period matching selected filter
            val matchingPeriodType = when (selectedPeriod) {
                TimePeriod.Week -> "WEEKLY"
                TimePeriod.Month -> "MONTHLY"
                TimePeriod.Year -> "YEARLY"
                is TimePeriod.Custom -> null
            }
            val visibleBudgets = if (matchingPeriodType != null) {
                budgetProgressList.filter { it.periodType.uppercase() == matchingPeriodType }
            } else {
                budgetProgressList
            }

            if (visibleBudgets.isEmpty()) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    ) {
                        Text(
                            text = if (matchingPeriodType != null)
                                "No hay presupuestos para este período"
                            else
                                "No hay presupuestos activos",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(16.dp),
                        )
                    }
                }
            } else {
                items(visibleBudgets, key = { it.budgetId }) { progress ->
                    BudgetProgressBar(progress = progress)
                }
            }
        }
    }
}

// ─── Period Filter Row ────────────────────────────────────────────────────────

private data class PeriodOption(val label: String, val period: TimePeriod)

private val periodOptions = listOf(
    PeriodOption("Semana", TimePeriod.Week),
    PeriodOption("Mes", TimePeriod.Month),
    PeriodOption("Año", TimePeriod.Year),
    PeriodOption("Personalizado", TimePeriod.Custom(0L, 0L)),
)

@Composable
private fun DashboardPeriodFilterRow(
    selected: TimePeriod,
    onSelect: (TimePeriod) -> Unit,
) {
    LazyRow(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(periodOptions) { option ->
            val isSelected = when {
                option.period is TimePeriod.Custom && selected is TimePeriod.Custom -> true
                else -> selected::class == option.period::class
            }
            FilterChip(
                selected = isSelected,
                onClick = { onSelect(option.period) },
                label = { Text(option.label) },
            )
        }
    }
}

// ─── Total Spent Card ─────────────────────────────────────────────────────────

private val currencyFormat = NumberFormat.getCurrencyInstance(Locale("es", "MX"))

private val dateRangeFormatter = DateTimeFormatter.ofPattern("d MMM", Locale("es", "MX"))

@Composable
private fun TotalSpentCard(totalSpent: Double, budgetLimit: Double?, period: TimePeriod) {
    // Over budget → red, under budget with limit → blue, no budget → primary
    val containerColor = when {
        budgetLimit != null && totalSpent > budgetLimit -> Color(0xFFB00020)
        budgetLimit != null -> Color(0xFF1565C0)
        else -> MaterialTheme.colorScheme.primary
    }
    val onContainerColor = Color.White

    // Compute human-readable date range label
    val dateRangeLabel = remember(period) {
        when (period) {
            is TimePeriod.Custom -> {
                val zone = ZoneId.systemDefault()
                val start = Instant.ofEpochMilli(period.startMillis).atZone(zone).toLocalDate()
                val end = Instant.ofEpochMilli(period.endMillis).atZone(zone).toLocalDate()
                "del ${start.format(dateRangeFormatter)} al ${end.format(dateRangeFormatter)}"
            }
            else -> {
                val (startMs, endMs) = period.toEpochMillisRange()
                val zone = ZoneId.systemDefault()
                val start = Instant.ofEpochMilli(startMs).atZone(zone).toLocalDate()
                val end = Instant.ofEpochMilli(endMs).atZone(zone).toLocalDate()
                "del ${start.format(dateRangeFormatter)} al ${end.format(dateRangeFormatter)}"
            }
        }
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        colors = CardDefaults.cardColors(containerColor = containerColor),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
        ) {
            Text(
                text = "Gasto Total del Período",
                style = MaterialTheme.typography.labelLarge,
                color = onContainerColor.copy(alpha = 0.8f),
            )
            Spacer(modifier = Modifier.height(6.dp))
            if (budgetLimit != null) {
                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = currencyFormat.format(totalSpent),
                        style = MaterialTheme.typography.headlineLarge,
                        fontWeight = FontWeight.Bold,
                        color = onContainerColor,
                    )
                    Text(
                        text = "de ${currencyFormat.format(budgetLimit)}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = onContainerColor.copy(alpha = 0.75f),
                        modifier = Modifier.padding(bottom = 4.dp),
                    )
                }
            } else {
                Text(
                    text = currencyFormat.format(totalSpent),
                    style = MaterialTheme.typography.headlineLarge,
                    fontWeight = FontWeight.Bold,
                    color = onContainerColor,
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = dateRangeLabel,
                style = MaterialTheme.typography.labelSmall,
                color = onContainerColor.copy(alpha = 0.55f),
                fontSize = 11.sp,
            )
        }
    }
}

// ─── Spending Chart Card (Custom Canvas Chart) ────────────────────────────────
//
// Each category gets a bar:
//   • Solid fill = totalAmount (spent)
//   • Lighter shaded extension = budgetLimit (when present and > spent)
//   • If spent > budget the bar overflows visually in a warning color

@Composable
private fun SpendingChartCard(
    spendingByCategory: List<CategorySpend>,
    onBarClick: (CategorySpend) -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
        ) {
            Text(
                text = "Gastos por Categoría",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(modifier = Modifier.height(12.dp))

            if (spendingByCategory.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(180.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "Sin gastos en este período",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                val barColors = spendingByCategory.map { spend ->
                    runCatching {
                        Color(android.graphics.Color.parseColor(spend.colorHex))
                    }.getOrElse { Color(0xFF9E9E9E) }
                }

                val chartMax = spendingByCategory.maxOf { spend ->
                    maxOf(spend.totalAmount, spend.budgetLimit ?: spend.totalAmount)
                }.takeIf { it > 0.0 } ?: 1.0

                // Minimum 72dp per bar so they're always legible; scroll when they don't fit
                val barSlotWidth: Dp = 72.dp
                val chartWidth = (barSlotWidth * spendingByCategory.size)
                    .coerceAtLeast(barSlotWidth)

                val scrollState = rememberScrollState()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(scrollState),
                ) {
                    CategoryBarChart(
                        items = spendingByCategory,
                        barColors = barColors,
                        chartMax = chartMax,
                        onBarClick = onBarClick,
                        modifier = Modifier
                            .width(chartWidth)
                            .height(220.dp),
                    )
                }

                // Color-dot legend row — same scroll state not needed, LazyRow handles it
                Spacer(modifier = Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(spendingByCategory.indices.toList()) { index ->
                        val spend = spendingByCategory[index]
                        val color = barColors.getOrElse(index) { Color(0xFF9E9E9E) }
                        Row(
                            modifier = Modifier
                                .clickable { onBarClick(spend) }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(color),
                            )
                            Text(
                                text = if (spend.categoryName.length > 10)
                                    spend.categoryName.take(9) + "…"
                                else
                                    spend.categoryName,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}

// ─── Custom Canvas Bar Chart ──────────────────────────────────────────────────

@Composable
private fun CategoryBarChart(
    items: List<CategorySpend>,
    barColors: List<Color>,
    chartMax: Double,
    onBarClick: (CategorySpend) -> Unit,
    modifier: Modifier = Modifier,
) {
    // Reserve top padding for the text label above each bar
    val labelAreaDp = 40.dp

    Box(modifier = modifier) {
        Canvas(modifier = Modifier.matchParentSize()) {
            if (items.isEmpty()) return@Canvas

            val n = items.size
            val totalWidth = size.width
            val totalHeight = size.height

            // Chart plot area — top portion reserved for labels
            val labelAreaPx = labelAreaDp.toPx()
            val plotHeight = totalHeight - labelAreaPx
            val plotTop = labelAreaPx

            val barWidthFraction = 0.65f
            val slotWidth = totalWidth / n
            val barWidth = slotWidth * barWidthFraction
            val barLeft = (slotWidth - barWidth) / 2f
            val cornerPx = 10.dp.toPx()
            val strokeWidth = 2.dp.toPx()
            val dashOn = 6.dp.toPx()
            val dashOff = 4.dp.toPx()
            val budgetOutlineColor = Color(0xFF9E9E9E) // neutral grey, always visible

            items.forEachIndexed { index, spend ->
                val color = barColors.getOrElse(index) { Color(0xFF9E9E9E) }
                val x = index * slotWidth + barLeft
                val budget = spend.budgetLimit
                val isOverBudget = budget != null && spend.totalAmount > budget

                // 1. Solid bar = spent — always category color
                val spentRatio = (spend.totalAmount / chartMax).coerceIn(0.0, 1.0).toFloat()
                if (spentRatio > 0f) {
                    val spentBarHeight = plotHeight * spentRatio
                    val spentTop = plotTop + plotHeight - spentBarHeight
                    drawRoundRect(
                        color = color,
                        topLeft = Offset(x, spentTop),
                        size = Size(barWidth, spentBarHeight),
                        cornerRadius = CornerRadius(cornerPx),
                    )
                }

                // 2. Dashed outline rect = budget limit
                //    • Under budget: same color at 55% alpha (visible above the bar)
                //    • Over budget:  grey (always visible since bar overflows it)
                if (budget != null && budget > 0) {
                    val budgetRatio = (budget / chartMax).coerceIn(0.0, 1.0).toFloat()
                    val budgetBarHeight = plotHeight * budgetRatio
                    val budgetTop = plotTop + plotHeight - budgetBarHeight
                    val inset = strokeWidth / 2f
                    val outlineColor = if (isOverBudget)
                        budgetOutlineColor
                    else
                        color.copy(alpha = 0.55f)
                    drawRoundRect(
                        color = outlineColor,
                        topLeft = Offset(x + inset, budgetTop + inset),
                        size = Size(barWidth - strokeWidth, budgetBarHeight - strokeWidth),
                        cornerRadius = CornerRadius(cornerPx),
                        style = Stroke(
                            width = strokeWidth,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(dashOn, dashOff)),
                        ),
                    )
                }

                // 3. Text label above the bar: amount on top, % below it
                val topOfBar = if (spentRatio > 0f)
                    plotTop + plotHeight * (1f - spentRatio)
                else
                    plotTop + plotHeight

                val amountText = if (spend.totalAmount >= 1_000)
                    "$${(spend.totalAmount / 1_000).toInt()}k"
                else
                    "$${spend.totalAmount.toInt()}"

                val pctText = if (budget != null && budget > 0)
                    "${((spend.totalAmount / budget) * 100).toInt()}%"
                else
                    ""

                val textSizePx = 10.sp.toPx()
                val lineSpacingPx = 13.sp.toPx()
                val textArgb = android.graphics.Color.parseColor(
                    if (isOverBudget) "#B00020" else "#AAAAAA"
                )
                val paint = android.graphics.Paint().apply {
                    isAntiAlias = true
                    textSize = textSizePx
                    this.color = textArgb
                    textAlign = android.graphics.Paint.Align.CENTER
                    typeface = android.graphics.Typeface.DEFAULT_BOLD
                }
                val barCenter = x + barWidth / 2f

                // Draw amount just above the bar
                val amountY = (topOfBar - 4.dp.toPx()).coerceAtLeast(textSizePx + 2.dp.toPx())
                drawContext.canvas.nativeCanvas.drawText(amountText, barCenter, amountY, paint)

                // Draw % below the amount (if budget present)
                if (pctText.isNotEmpty()) {
                    paint.typeface = android.graphics.Typeface.DEFAULT
                    val pctY = (amountY - lineSpacingPx).coerceAtLeast(textSizePx)
                    drawContext.canvas.nativeCanvas.drawText(pctText, barCenter, pctY, paint)
                }
            }
        }

        // Invisible tap targets per bar
        Row(modifier = Modifier.matchParentSize()) {
            items.forEachIndexed { index, spend ->
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxSize()
                        .clickable { onBarClick(spend) },
                )
            }
        }
    }
}

// ─── Category Breakdown Legend / List ─────────────────────────────────────────

@Composable
private fun CategoryBreakdownCard(
    spendingByCategory: List<CategorySpend>,
    totalSpent: Double,
    onCategoryClick: (CategorySpend) -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            spendingByCategory.forEach { spend ->
                val percentage = if (totalSpent > 0) (spend.totalAmount / totalSpent * 100) else 0.0
                val catColor = runCatching {
                    Color(android.graphics.Color.parseColor(spend.colorHex))
                }.getOrElse { Color(0xFF9E9E9E) }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onCategoryClick(spend) },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(12.dp)
                            .clip(CircleShape)
                            .background(catColor),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = spend.categoryName,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = String.format(Locale.getDefault(), "%.1f%%", percentage),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 8.dp),
                    )
                    Text(
                        text = currencyFormat.format(spend.totalAmount),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }
}

// ─── Category Transactions Drill-Down Bottom Sheet ────────────────────────────

@Composable
private fun CategoryTransactionsDrillDown(
    categorySpend: CategorySpend,
    transactions: List<TransactionWithCategory>,
) {
    val catColor = runCatching {
        Color(android.graphics.Color.parseColor(categorySpend.colorHex))
    }.getOrElse { Color(0xFF9E9E9E) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 32.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(14.dp)
                    .clip(CircleShape)
                    .background(catColor),
            )
            Text(
                text = categorySpend.categoryName,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = currencyFormat.format(categorySpend.totalAmount),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = Color(0xFFB00020),
            )
        }

        HorizontalDivider()

        if (transactions.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(32.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "Sin transacciones",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                items(transactions, key = { it.transaction.id }) { item ->
                    TransactionItem(item = item, onClick = {})
                }
            }
        }
    }
}

// ─── Budget Progress Bar Composable ──────────────────────────────────────────

@Composable
fun BudgetProgressBar(
    progress: BudgetProgress,
    modifier: Modifier = Modifier,
) {
    val ratio = if (progress.limitAmount > 0) {
        (progress.spentAmount / progress.limitAmount).toFloat()
    } else 0f
    val progressClamped = ratio.coerceIn(0f, 1f)

    val progressColor = when {
        ratio >= 1.0f -> Color(0xFFB00020)
        ratio >= 0.8f -> Color(0xFFE65100)
        else -> MaterialTheme.colorScheme.primary
    }
    val trackColor = progressColor.copy(alpha = 0.18f)

    val label = if (progress.categoryId == null) "Global" else progress.categoryName ?: "—"

    val periodLabel = when (progress.periodType.uppercase()) {
        "WEEKLY" -> "Semanal"
        "MONTHLY" -> "Mensual"
        "YEARLY" -> "Anual"
        else -> progress.periodType
    }

    val pctText = String.format(Locale.getDefault(), "%.0f%%", (ratio * 100).coerceAtMost(999f))

    Card(
        modifier = modifier.fillMaxWidth(),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = "($periodLabel)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 11.sp,
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = pctText,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = progressColor,
                    )
                    Text(
                        text = "${currencyFormat.format(progress.spentAmount)} / ${currencyFormat.format(progress.limitAmount)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (ratio >= 1.0f) Color(0xFFB00020) else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            LinearProgressIndicator(
                progress = { progressClamped },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(12.dp)
                    .clip(RoundedCornerShape(6.dp)),
                color = progressColor,
                trackColor = trackColor,
            )

            if (ratio >= 1.0f) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "¡Presupuesto excedido!",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFFB00020),
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}
