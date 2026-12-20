package com.expensetracker.notifications

// TODO: Implement in Sub-Task 3
interface BankNotificationParser {
    /** Returns a [ParsedTransaction] if the notification matches, null if it should be ignored. */
    fun parse(title: String, body: String): ParsedTransaction?
}

data class ParsedTransaction(
    val amount: Double,
    val merchant: String,
    val bankSource: String,
    val rawText: String
)
