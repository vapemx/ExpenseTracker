package com.expensetracker.domain.model

data class Transaction(
    val id: Long,
    val amount: Double,
    val merchant: String,
    val bankSource: String,
    val categoryId: Long,
    val timestamp: Long,
    val rawNotificationText: String
)
