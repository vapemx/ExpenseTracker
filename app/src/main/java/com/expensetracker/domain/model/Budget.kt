package com.expensetracker.domain.model

data class Budget(
    val id: Long,
    val categoryId: Long?,
    val limitAmount: Double,
    val periodType: String,
    val startDate: Long
)
