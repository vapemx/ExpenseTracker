package com.expensetracker.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

// categoryId is nullable (null = global budget). Room FK constraints do not support nullable FK
// columns reliably, so referential integrity is enforced at the repository layer instead.
//
// Unique constraint: only one budget per (categoryId, periodType) combination is allowed.
// For global budgets (categoryId = null) SQLite allows multiple NULL rows in a UNIQUE index —
// we enforce the global+period uniqueness at the repository/ViewModel layer instead.
@Entity(
    tableName = "budgets",
    indices = [Index(value = ["categoryId", "periodType"], unique = true)],
)
data class BudgetEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val categoryId: Long?,
    val limitAmount: Double,
    val periodType: String,
    val startDate: Long
)
