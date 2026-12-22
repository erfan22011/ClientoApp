package com.cliento.crm.data.io

import android.content.Context
import android.provider.Telephony
import com.cliento.crm.core.util.DigitUtils
import com.cliento.crm.core.util.PhoneNormalizer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class SmsRawMessage(
    val address: String,
    val body: String,
    val timestamp: Long,
    val type: Int = 1
)

data class SmsMatchResult(
    val normalizedPhone: String,
    val rawAddress: String,
    val latestSnippet: String,
    val latestTimestamp: Long,
    val matchCount: Int
)

/**
 * Strictly READ-ONLY SMS inbox & sent scanner (used in the `sms` product flavor only).
 * Never inserts, updates, deletes, or modifies any SMS record and never interferes
 * with the device's default SMS application.
 */
object SmsInboxScanner {

    private const val DEFAULT_MAX_SCAN = 5000

    suspend fun scanInbox(
        context: Context,
        subscriptionQuery: String,
        maxMessages: Int = DEFAULT_MAX_SCAN
    ): Result<List<SmsMatchResult>> = withContext(Dispatchers.IO) {
        runCatching {
            val normalizedQuery = DigitUtils.normalizeForSearch(subscriptionQuery)
            if (normalizedQuery.isEmpty()) return@runCatching emptyList()

            val projection = arrayOf(
                Telephony.Sms.ADDRESS,
                Telephony.Sms.BODY,
                Telephony.Sms.DATE,
                Telephony.Sms.TYPE
            )

            val collected = ArrayList<SmsRawMessage>(256)
            val cursor = context.contentResolver.query(
                Telephony.Sms.CONTENT_URI,
                projection,
                "${Telephony.Sms.TYPE} IN (?, ?)",
                arrayOf(
                    Telephony.Sms.MESSAGE_TYPE_INBOX.toString(),
                    Telephony.Sms.MESSAGE_TYPE_SENT.toString()
                ),
                "${Telephony.Sms.DATE} DESC"
            )

            cursor?.use { c ->
                val addressIdx = c.getColumnIndex(Telephony.Sms.ADDRESS)
                val bodyIdx = c.getColumnIndex(Telephony.Sms.BODY)
                val dateIdx = c.getColumnIndex(Telephony.Sms.DATE)
                val typeIdx = c.getColumnIndex(Telephony.Sms.TYPE)

                var scanned = 0
                while (c.moveToNext() && scanned < maxMessages) {
                    scanned++
                    val address = if (addressIdx >= 0) c.getString(addressIdx).orEmpty() else ""
                    val body = if (bodyIdx >= 0) c.getString(bodyIdx).orEmpty() else ""
                    val date = if (dateIdx >= 0) c.getLong(dateIdx) else 0L
                    val type = if (typeIdx >= 0) c.getInt(typeIdx) else 1

                    if (address.isBlank() || body.isBlank()) continue
                    collected.add(SmsRawMessage(address, body, date, type))
                }
            }

            matchAndGroup(collected, subscriptionQuery)
        }
    }

    /**
     * Pure matching & grouping function so it can be unit-tested without Android framework.
     */
    internal fun matchAndGroup(
        messages: List<SmsRawMessage>,
        subscriptionQuery: String
    ): List<SmsMatchResult> {
        val normQuery = DigitUtils.normalizeForSearch(subscriptionQuery)
        if (normQuery.isEmpty()) return emptyList()

        val grouped = LinkedHashMap<String, SmsMatchResult>()

        for (msg in messages.sortedByDescending { it.timestamp }) {
            val normBody = DigitUtils.normalizeForSearch(msg.body)
            if (!normBody.contains(normQuery)) continue

            val normalizedPhone = PhoneNormalizer.normalize(msg.address)
            if (normalizedPhone.isEmpty() || !PhoneNormalizer.isValid(normalizedPhone)) continue

            val snippet = buildSnippet(msg.body)
            val existing = grouped[normalizedPhone]
            if (existing == null) {
                grouped[normalizedPhone] = SmsMatchResult(
                    normalizedPhone = normalizedPhone,
                    rawAddress = msg.address,
                    latestSnippet = snippet,
                    latestTimestamp = msg.timestamp,
                    matchCount = 1
                )
            } else {
                grouped[normalizedPhone] = existing.copy(
                    matchCount = existing.matchCount + 1
                )
            }
        }

        return grouped.values.sortedByDescending { it.latestTimestamp }
    }

    private fun buildSnippet(body: String, maxLen: Int = 110): String {
        val compact = body.replace('\n', ' ').replace('\r', ' ').trim()
        return if (compact.length <= maxLen) compact else compact.take(maxLen - 1) + "…"
    }
}
