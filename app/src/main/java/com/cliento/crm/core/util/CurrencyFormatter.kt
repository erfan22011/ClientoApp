package com.cliento.crm.core.util

import com.cliento.crm.data.preferences.CurrencyUnit
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

/**
 * Formats and parses monetary amounts with Toman/Rial support and Persian/English digits.
 */
object CurrencyFormatter {

    private val symbols = DecimalFormatSymbols(Locale.US).apply {
        groupingSeparator = ','
    }

    fun formatAmount(amount: Long, isPersian: Boolean): String {
        val formatted = DecimalFormat("#,###", symbols).format(amount)
        return DigitUtils.localizeDigits(formatted, isPersian)
    }

    fun format(amount: Long, currency: CurrencyUnit, isPersian: Boolean): String {
        val number = formatAmount(amount, isPersian)
        val unitLabel = when (currency) {
            CurrencyUnit.TOMAN -> if (isPersian) "تومان" else "Toman"
            CurrencyUnit.RIAL -> if (isPersian) "ریال" else "Rial"
        }
        return "$number $unitLabel"
    }

    /**
     * Parses a user-entered amount string containing Persian/Arabic/Latin digits and separators.
     * Returns null if invalid or negative.
     */
    fun parseAmount(raw: String): Long? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return 0L
        val ascii = DigitUtils.toAsciiDigits(trimmed)
            .replace(",", "")
            .replace("،", "")
            .replace("٬", "")
            .replace(" ", "")
            .replace("_", "")
        if (ascii.isEmpty()) return 0L
        // Reject decimal or negative inputs cleanly
        val parsed = ascii.toLongOrNull() ?: return null
        return if (parsed >= 0L) parsed else null
    }
}
