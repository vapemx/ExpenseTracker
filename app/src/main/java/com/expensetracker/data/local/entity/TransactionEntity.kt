package com.expensetracker.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

// categoryId defaults to 1 (the "Sin categoría" seed row, always inserted first in the DB callback).
// SET_DEFAULT requires a DEFAULT value on the column so SQLite can fall back when the referenced
// category is deleted.
@Entity(
    tableName = "transactions",
    foreignKeys = [
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["categoryId"],
            onDelete = ForeignKey.SET_DEFAULT
        )
    ],
    indices = [Index("categoryId")]
)
data class TransactionEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val amount: Double,
    val merchant: String,
    val bankSource: String,
    @ColumnInfo(defaultValue = "1")
    val categoryId: Long,
    val timestamp: Long,
    val rawNotificationText: String
)
