package com.expensetracker.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Raw record of every notification that reaches [ExpenseNotificationListener].
 * Stored regardless of whether the notification was ultimately parsed into a transaction.
 *
 * [status] values:
 *   "IGNORED"   — package not in the bank allow-list
 *   "NO_MATCH"  — bank recognised, but regex returned null
 *   "SAVED"     — parsed successfully and inserted as a transaction
 *   "ERROR"     — unexpected exception during processing
 */
@Entity(tableName = "notification_log")
data class NotificationLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestamp: Long,
    val packageName: String,
    val title: String,
    val body: String,
    /** One of: IGNORED, NO_MATCH, SAVED, ERROR */
    val status: String,
    /** Extra detail: parsed merchant+amount when SAVED, exception message when ERROR, else empty. */
    val detail: String = "",
)
