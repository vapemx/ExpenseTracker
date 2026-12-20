package com.expensetracker.notifications

/**
 * Parses BBVA MX purchase notifications.
 *
 * Real format observed: "COMPRA TDC EN [COMERCIO] $[MONTO] [DD] [MES] [HH:mmh]"
 * Examples:
 *   "COMPRA TDC EN HEB CHIPINQUE $239.00 10 octubre 13:40h"
 *   "COMPRA TDC EN ELEPHANT BAKERY $95.00 10 octubre 12:54h"
 *
 * Amount format: $ sign, optional comma thousands separator, period decimal.
 * All other BBVA notification types return null and are silently ignored.
 */
class BbvaNotificationParser : BankNotificationParser {

    // Named groups: merchant, amount
    // Date suffix: "<dd> <month_word> <HH:mmh>" — captured loosely so month name variations are ok.
    private val pattern = Regex(
        """^COMPRA TDC EN (?<merchant>.+?)\s+\$(?<amount>[\d,]+\.\d{2})\s+\d{1,2}\s+\S+\s+\d{1,2}:\d{2}h$""",
        RegexOption.IGNORE_CASE
    )

    override fun parse(title: String, body: String): ParsedTransaction? {
        // BBVA puts the full purchase text in the notification body; try both body and title.
        val text = body.trim().ifBlank { title.trim() }
        val match = pattern.find(text) ?: return null

        val merchant = match.groups["merchant"]!!.value.trim()
        val rawAmount = match.groups["amount"]!!.value.replace(",", "")
        val amount = rawAmount.toDoubleOrNull() ?: return null

        return ParsedTransaction(
            amount = amount,
            merchant = merchant,
            bankSource = "BBVA",
            rawText = text
        )
    }
}
