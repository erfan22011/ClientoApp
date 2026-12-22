package com.cliento.crm.core.util

/**
 * Handles Persian/Arabic-Indic digit conversion and text normalization for search.
 */
object DigitUtils {
    private val persianDigits = charArrayOf('۰', '۱', '۲', '۳', '۴', '۵', '۶', '۷', '۸', '۹')
    private val arabicDigits = charArrayOf('٠', '١', '٢', '٣', '٤', '٥', '٦', '٧', '٨', '٩')

    /**
     * Converts Persian (۰-۹) and Arabic-Indic (٠-٩) digits to ASCII (0-9).
     */
    fun toAsciiDigits(input: String): String {
        if (input.isEmpty()) return input
        val sb = StringBuilder(input.length)
        for (ch in input) {
            when (ch) {
                in '۰'..'۹' -> sb.append(('0' + (ch - '۰')))
                in '٠'..'٩' -> sb.append(('0' + (ch - '٠')))
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }

    /**
     * Converts ASCII (0-9) digits to Persian (۰-۹) digits.
     */
    fun toPersianDigits(input: String): String {
        if (input.isEmpty()) return input
        val sb = StringBuilder(input.length)
        for (ch in input) {
            when (ch) {
                in '0'..'9' -> sb.append(persianDigits[ch - '0'])
                in '٠'..'٩' -> sb.append(persianDigits[ch - '٠'])
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }

    fun localizeDigits(input: String, isPersian: Boolean): String =
        if (isPersian) toPersianDigits(input) else toAsciiDigits(input)

    /**
     * Normalizes Persian/Arabic characters (e.g., ي -> ی, ك -> ک), strips zero-width
     * directional marks, lowercases, and converts digits to ASCII for reliable SQL search.
     */
    fun normalizeForSearch(input: String): String {
        if (input.isBlank()) return ""
        val sb = StringBuilder(input.length)
        for (ch in input) {
            when (ch) {
                'ي', 'ى', 'ئ' -> sb.append('ی')
                'ك' -> sb.append('ک')
                'ة' -> sb.append('ه')
                'أ', 'إ', 'آ' -> sb.append('ا')
                'ؤ' -> sb.append('و')
                in '۰'..'۹' -> sb.append(('0' + (ch - '۰')))
                in '٠'..'٩' -> sb.append(('0' + (ch - '٠')))
                '\u200E', '\u200F', '\u202A', '\u202B', '\u202C', '\u202D', '\u202E', '\uFEFF' -> Unit
                '\u200C' -> sb.append(' ') // ZWNJ -> space for forgiving search
                else -> sb.append(ch.lowercaseChar())
            }
        }
        return sb.toString().trim().replace(Regex("\\s+"), " ")
    }
}
