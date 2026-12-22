package com.cliento.crm.core.util

/**
 * Normalizes Iranian and international phone numbers to prevent duplicates
 * and ensure reliable search and SMS intent launching.
 */
object PhoneNormalizer {

    /**
     * Returns a canonical normalized form for uniqueness checks and search.
     * Examples:
     * - "۰۹۱۲ ۳۴۵ ۶۷۸۹" -> "09123456789"
     * - "+98 912-345-6789" -> "09123456789"
     * - "00989123456789" -> "09123456789"
     * - "989123456789" -> "09123456789"
     * - "9123456789" -> "09123456789"
     * - "+1 (555) 123-4567" -> "+15551234567"
     */
    fun normalize(raw: String): String {
        val ascii = DigitUtils.toAsciiDigits(raw)
        val cleaned = buildString {
            ascii.forEachIndexed { index, ch ->
                when {
                    ch in '0'..'9' -> append(ch)
                    ch == '+' && isEmpty() -> append(ch)
                }
            }
        }
        if (cleaned.isEmpty()) return ""

        return when {
            cleaned.startsWith("+98") && cleaned.length == 13 && cleaned[3] == '9' ->
                "0" + cleaned.substring(3)
            cleaned.startsWith("+98") && cleaned.length >= 11 ->
                "0" + cleaned.substring(3)
            cleaned.startsWith("0098") && cleaned.length >= 12 ->
                "0" + cleaned.substring(4)
            cleaned.startsWith("98") && cleaned.length == 12 && cleaned[2] == '9' ->
                "0" + cleaned.substring(2)
            cleaned.startsWith("9") && cleaned.length == 10 ->
                "0$cleaned"
            else -> cleaned
        }
    }

    /**
     * Checks whether a phone number is plausibly valid (7 to 15 digits).
     */
    fun isValid(raw: String): Boolean {
        val normalized = normalize(raw)
        val digitCount = normalized.count { it in '0'..'9' }
        return digitCount in 7..15
    }

    /**
     * Formats phone for user display using English (ASCII) digits so numbers never
     * scramble or reverse inside RTL Persian layouts.
     */
    fun formatForDisplay(raw: String, isPersian: Boolean = false): String {
        val normalized = normalize(raw).ifEmpty { raw.trim() }
        val spaced = if (normalized.startsWith("09") && normalized.length == 11) {
            "${normalized.substring(0, 4)} ${normalized.substring(4, 7)} ${normalized.substring(7)}"
        } else {
            normalized
        }
        return DigitUtils.toAsciiDigits(spaced)
    }

    /**
     * Returns an ASCII phone number suitable for `smsto:` URI.
     */
    fun forSmsUri(raw: String): String {
        val normalized = normalize(raw)
        return normalized.ifEmpty { DigitUtils.toAsciiDigits(raw).filter { it.isDigit() || it == '+' } }
    }
}
