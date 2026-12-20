package com.expensetracker.notifications

/**
 * Parses Hey Banco purchase notifications.
 *
 * Real format observed:
 *   "Compra Credito **6029 por $<monto> en <MERCHANT><ciudad estado NLE.>"
 *
 * The city/state suffix always ends with 2-3 uppercase letters followed by a period
 * at the very end of the string (Mexican state abbreviation, e.g. "NL.", "NLE.", "CDMX.").
 * Before that suffix there is always at least one uppercase word for the city name.
 *
 * Strip strategy (applied to the "rest" group = everything after "en "):
 *   1. Remove the trailing "  <CIUDAD ESTADO NLE." suffix using a regex that anchors to the
 *      state abbreviation at end-of-string.  The suffix regex matches:
 *        - optional whitespace
 *        - one or more city/state tokens (uppercase letters, spaces, digits)
 *        - ending with a 2-5 uppercase-letter abbreviation + "."
 *   2. What remains after stripping is the merchant name.
 *   3. Fallback: if the suffix regex does not match, use the whole "rest" string (trimmed).
 *
 * Examples:
 *   rest = "TACOS PRIMO       MONTERREY NL NL."   → merchant = "TACOS PRIMO"
 *   rest = "EL PAPALOTE CONSTITUCIMONTERREY NL NLE." → merchant = "EL PAPALOTE CONSTITUCI"
 *   rest = "CLIP MX*FERRE HOTEL PRMONTERREY   NLE." → merchant = "CLIP MX*FERRE HOTEL PR"
 *   rest = "ESTAC PUNTO VALLE CAJASN PEDRO GARZ019." → merchant = "ESTAC PUNTO VALLE CAJASN PEDRO GARZ019"
 *      (no state suffix detected → full rest used)
 *
 * Amount format: $ sign, optional comma thousands separator, period decimal.
 * Card field (e.g. **6029) is captured but ignored.
 * All other Hey Banco notification types return null and are silently ignored.
 */
class HeyBancoNotificationParser : BankNotificationParser {

    // Named groups: card (ignored), amount, rest (merchant + trailing city/state suffix)
    private val pattern = Regex(
        """^Compra Credito\s+(?<card>\S+)\s+por\s+\$(?<amount>[\d,]+\.\d{2})\s+en\s+(?<rest>.+)$""",
        RegexOption.IGNORE_CASE
    )

    /**
     * Matches a trailing Mexican city/state suffix.
     * The suffix starts (optionally after spaces) with the city token(s) and ends with a
     * 2–5 uppercase-letter state abbreviation + period.
     *
     * Pattern breakdown:
     *   \s*          — optional leading spaces (for the double-space separator case)
     *   [A-Z0-9 ]+   — city + intermediate state tokens (greedy, uppercase letters/digits/spaces)
     *   [A-Z]{2,5}   — final state abbreviation (NL, NLE, CDMX, JAL, …)
     *   \.           — literal period terminating the notification
     *   $            — end of string
     */
    private val citySuffix = Regex("""\s*[A-Z0-9 ]+[A-Z]{2,5}\.$""")

    override fun parse(title: String, body: String): ParsedTransaction? {
        val text = body.trim().ifBlank { title.trim() }
        val match = pattern.find(text) ?: return null

        val rawAmount = match.groups["amount"]!!.value.replace(",", "")
        val amount = rawAmount.toDoubleOrNull() ?: return null

        val rest = match.groups["rest"]!!.value
        // Strip city/state suffix from the end; fall back to full rest if not found.
        val merchant = citySuffix.replace(rest, "").trim().ifBlank { rest.trim() }

        return ParsedTransaction(
            amount = amount,
            merchant = merchant,
            bankSource = "HEY_BANCO",
            rawText = text
        )
    }
}
