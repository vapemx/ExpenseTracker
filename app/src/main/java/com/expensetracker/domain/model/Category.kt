package com.expensetracker.domain.model

data class Category(
    val id: Long,
    val name: String,
    val icon: String,
    val colorHex: String,
    val isDefault: Boolean
)
