package com.expensetracker.feature.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.expensetracker.data.repository.BudgetRepository
import com.expensetracker.data.repository.CategoryRepository
import com.expensetracker.data.repository.TransactionRepository
import com.expensetracker.domain.model.BudgetProgress
import com.expensetracker.domain.model.Category
import com.expensetracker.domain.model.CategorySpend
import com.expensetracker.domain.model.TimePeriod
import com.expensetracker.domain.model.Transaction
import com.expensetracker.domain.model.toEpochMillisRange
import com.expensetracker.feature.transactions.TransactionWithCategory
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters
import javax.inject.Inject

@HiltViewModel
class DashboardViewModel @Inject constructor(
    private val transactionRepository: TransactionRepository,
    private val budgetRepository: BudgetRepository,
    private val categoryRepository: CategoryRepository,
) : ViewModel() {

    /** Currently selected time period filter across the entire dashboard. */
    val selectedPeriod: MutableStateFlow<TimePeriod> = MutableStateFlow(TimePeriod.Month)

    /** Transactions filtered by the selected period. */
    @OptIn(ExperimentalCoroutinesApi::class)
    private val periodTransactions = selectedPeriod.flatMapLatest { period ->
        val (start, end) = period.toEpochMillisRange()
        transactionRepository.getByDateRange(start, end)
    }

    /** Total amount spent in the selected period. */
    val totalSpent: StateFlow<Double> =
        periodTransactions.map { txList ->
            txList.sumOf { it.amount }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = 0.0,
        )

    /** Spending grouped by category for the selected period, sorted descending by total spent.
     *  Each item carries the matching per-category budget limit (if one exists for the period). */
    val spendingByCategory: StateFlow<List<CategorySpend>> =
        combine(
            combine(periodTransactions, categoryRepository.getAll()) { txs, cats -> txs to cats },
            combine(selectedPeriod, budgetRepository.getAllWithCategory()) { period, budgets -> period to budgets },
        ) { (transactions, categories), (period, budgets) ->
            val matchingPeriodType = period.toMatchingBudgetPeriodType()
            val categoryMap = categories.associateBy { it.id }
            val spendByCatId = transactions.groupBy { it.categoryId }
                .mapValues { (_, txList) -> txList.sumOf { it.amount } }

            // Map categoryId → budget limit for the active period type
            val budgetByCategoryId: Map<Long, Double> = if (matchingPeriodType != null) {
                budgets
                    .filter { it.budget.categoryId != null && it.budget.periodType == matchingPeriodType }
                    .associate { it.budget.categoryId!! to it.budget.limitAmount }
            } else emptyMap()

            spendByCatId.map { (catId, sum) ->
                val cat = categoryMap[catId]
                CategorySpend(
                    categoryId = catId,
                    categoryName = cat?.name ?: "Sin categoría",
                    colorHex = cat?.colorHex ?: "#9E9E9E",
                    totalAmount = sum,
                    budgetLimit = budgetByCategoryId[catId],
                )
            }.sortedByDescending { it.totalAmount }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList(),
        )

    /**
     * The total budget limit for a global budget whose periodType matches the selected period.
     * Returns null when there is no matching global budget or the period is Custom.
     * Used to draw a horizontal threshold line on the spending chart.
     */
    val matchingGlobalBudgetLimit: StateFlow<Double?> =
        combine(
            selectedPeriod,
            budgetRepository.getAllWithCategory(),
        ) { period, budgets ->
            val matchingPeriodType = period.toMatchingBudgetPeriodType() ?: return@combine null
            budgets.firstOrNull { it.budget.categoryId == null && it.budget.periodType == matchingPeriodType }
                ?.budget?.limitAmount
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = null,
        )

    /**
     * Budget progress for all active budgets.
     * Combines all budgets (with category name from DAO join) with all transactions to compute
     * the actual spend within each budget's active period.
     */
    val budgetProgress: StateFlow<List<BudgetProgress>> =
        combine(
            budgetRepository.getAllWithCategory(),
            transactionRepository.getAll(),
        ) { budgetsWithCategory, allTransactions ->
            budgetsWithCategory.map { item ->
                val budget = item.budget
                val (periodStart, periodEnd) = calculateBudgetPeriodRange(
                    budget.startDate,
                    budget.periodType,
                )

                val spent = allTransactions.filter { tx ->
                    val inPeriod = tx.timestamp in periodStart..periodEnd
                    val categoryMatches = budget.categoryId == null || tx.categoryId == budget.categoryId
                    inPeriod && categoryMatches
                }.sumOf { it.amount }

                BudgetProgress(
                    budgetId = budget.id,
                    categoryId = budget.categoryId,
                    categoryName = item.categoryName,
                    limitAmount = budget.limitAmount,
                    spentAmount = spent,
                    periodType = budget.periodType,
                )
            }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList(),
        )

    /** Currently selected category for drill-down, null = no drill-down shown. */
    val selectedCategoryDrillDown: MutableStateFlow<CategorySpend?> = MutableStateFlow(null)

    /**
     * Transactions for the drill-down category in the selected period, enriched with category data.
     * Empty when [selectedCategoryDrillDown] is null.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    val drillDownTransactions: StateFlow<List<TransactionWithCategory>> =
        combine(
            selectedCategoryDrillDown,
            periodTransactions,
            categoryRepository.getAll(),
        ) { drillCategory, transactions, categories ->
            if (drillCategory == null) return@combine emptyList()
            val categoryMap = categories.associateBy { it.id }
            transactions
                .filter { it.categoryId == drillCategory.categoryId }
                .map { entity ->
                    val cat = categoryMap[entity.categoryId]
                    TransactionWithCategory(
                        transaction = Transaction(
                            id = entity.id,
                            amount = entity.amount,
                            merchant = entity.merchant,
                            bankSource = entity.bankSource,
                            categoryId = entity.categoryId,
                            timestamp = entity.timestamp,
                            rawNotificationText = entity.rawNotificationText,
                        ),
                        category = cat?.let {
                            Category(
                                id = it.id,
                                name = it.name,
                                icon = it.icon,
                                colorHex = it.colorHex,
                                isDefault = it.isDefault,
                            )
                        },
                    )
                }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList(),
        )

    fun selectPeriod(period: TimePeriod) {
        selectedPeriod.value = period
    }

    fun selectCategoryDrillDown(spend: CategorySpend?) {
        selectedCategoryDrillDown.value = spend
    }
}

/**
 * Maps a [TimePeriod] to the budget periodType string that would match it.
 * Returns null for Custom periods (no budget line shown).
 */
private fun TimePeriod.toMatchingBudgetPeriodType(): String? = when (this) {
    TimePeriod.Week -> "WEEKLY"
    TimePeriod.Month -> "MONTHLY"
    TimePeriod.Year -> "YEARLY"
    is TimePeriod.Custom -> null
}

/**
 * Calculates current active [periodStart, periodEnd] epoch millis for a budget
 * given its periodType ("WEEKLY", "MONTHLY", "YEARLY") and initial startDate.
 */
internal fun calculateBudgetPeriodRange(startDateMillis: Long, periodType: String): Pair<Long, Long> {
    val zone = ZoneId.systemDefault()
    val today = LocalDate.now(zone)
    val budgetLocalDate = Instant.ofEpochMilli(startDateMillis).atZone(zone).toLocalDate()

    val (startDate, endDate) = when (periodType.uppercase()) {
        "WEEKLY" -> {
            // Day of week of the budget's start date
            val budgetDayOfWeek = budgetLocalDate.dayOfWeek
            val start = today.with(TemporalAdjusters.previousOrSame(budgetDayOfWeek))
            val end = start.plusDays(6)
            start to end
        }
        "YEARLY" -> {
            val start = today.withDayOfYear(1)
            val end = today.with(TemporalAdjusters.lastDayOfYear())
            start to end
        }
        "MONTHLY" -> {
            val start = today.withDayOfMonth(1)
            val end = today.with(TemporalAdjusters.lastDayOfMonth())
            start to end
        }
        else -> {
            val start = today.withDayOfMonth(1)
            val end = today.with(TemporalAdjusters.lastDayOfMonth())
            start to end
        }
    }

    val startMillis = startDate.atStartOfDay(zone).toInstant().toEpochMilli()
    val endMillis = endDate.atTime(23, 59, 59).atZone(zone).toInstant().toEpochMilli()
    return startMillis to endMillis
}
