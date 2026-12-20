package com.expensetracker.domain.model

/** Aggregated spending per category used by the dashboard chart. */
data class CategorySpend(
    val categoryId: Long,
    val categoryName: String,
    val colorHex: String,
    val totalAmount: Double,
    /** Budget limit for this category in the active period, null if no budget set. */
    val budgetLimit: Double? = null,
)
