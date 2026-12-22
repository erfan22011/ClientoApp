package com.cliento.crm.data.io

import com.cliento.crm.core.util.DigitUtils
import com.cliento.crm.core.util.PhoneNormalizer

data class ExtractedSmsContact(
    val normalizedPhone: String,
    val contextSnippet: String
)

/**
 * Zero-permission SMS text extractor.
 * Works purely on text explicitly pasted or shared (ACTION_SEND) by the user.
 * Never requests READ_SMS or accesses the device SMS database.
 */
object SmsTextExtractor {

    private val phoneCandidateRegex = Regex("""(?:\+|00)?[\d\s\-()]{8,18}""")

    fun extract(
        rawText: String,
        subscriptionFilter: String = ""
    ): List<ExtractedSmsContact> {
        if (rawText.isBlank()) return emptyList()

        val latinText = DigitUtils.toLatinDigits(rawText)
        val normFilter = DigitUtils.normalizeForSearch(subscriptionFilter)
        val lines = rawText.lines()
        val results = LinkedHashMap<String, ExtractedSmsContact>()

        for (rawLine in lines) {
            val line = rawLine.trim()
            if (line.isEmpty()) continue
            if (normFilter.isNotEmpty() && !DigitUtils.normalizeForSearch(line).contains(normFilter)) {
                continue
            }
            val latinLine = DigitUtils.toLatinDigits(line)
            for (match in phoneCandidateRegex.findAll(latinLine)) {
                val candidate = match.value.trim()
                val normalized = PhoneNormalizer.normalize(candidate)
                if (normalized.isNotEmpty() && PhoneNormalizer.isValid(normalized)) {
                    if (normalized !in results) {
                        val snippet = if (line.length <= 110) line else line.take(109) + "…"
                        results[normalized] = ExtractedSmsContact(
                            normalizedPhone = normalized,
                            contextSnippet = snippet
                        )
                    }
                }
            }
        }

        // Fallback: if filter matched the whole block rather than the exact line containing the phone
        if (results.isEmpty() && (normFilter.isEmpty() || DigitUtils.normalizeForSearch(rawText).contains(normFilter))) {
            for (match in phoneCandidateRegex.findAll(latinText)) {
                val normalized = PhoneNormalizer.normalize(match.value.trim())
                if (normalized.isNotEmpty() && PhoneNormalizer.isValid(normalized) && normalized !in results) {
                    val snippet = rawText.replace('\n', ' ').replace('\r', ' ').trim()
                    results[normalized] = ExtractedSmsContact(
                        normalizedPhone = normalized,
                        contextSnippet = if (snippet.length <= 110) snippet else snippet.take(109) + "…"
                    )
                }
            }
        }

        return results.values.toList()
    }
}
