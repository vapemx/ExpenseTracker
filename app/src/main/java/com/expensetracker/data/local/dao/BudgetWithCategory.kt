package com.expensetracker.data.local.dao

import androidx.room.Embedded
import com.expensetracker.data.local.entity.BudgetEntity

/**
 * DAO join result used by BudgetsViewModel.
 * categoryName is null when the budget is global (Budget.categoryId = null).
 */
data class BudgetWithCategory(
    @Embedded val budget: BudgetEntity,
    val categoryName: String?
)
