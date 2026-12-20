package com.expensetracker.domain.model

/** Progress of a budget for the current active period. */
data class BudgetProgress(
    val budgetId: Long,
    val categoryId: Long?,
    val categoryName: String?,
    val limitAmount: Double,
    val spentAmount: Double,
    val periodType: String
)
