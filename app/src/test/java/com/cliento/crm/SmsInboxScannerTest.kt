package com.cliento.crm

import com.cliento.crm.data.io.SmsInboxScanner
import com.cliento.crm.data.io.SmsRawMessage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SmsInboxScannerTest {

    @Test
    fun matchesNormalizedSubscriptionAndGroupsByPhone() {
        val messages = listOf(
            SmsRawMessage("+989121112233", "سلام اشتراک ویژه علی فعال شد", 200L),
            SmsRawMessage("09121112233", "تمديد اشتراك ويژه علي انجام شد", 500L), // Arabic ي / ك
            SmsRawMessage("۰۹۳۵۴۴۴۵۵۶۶", "درخواست تمدید اشتراک ویژه علی", 350L), // Persian digits
            SmsRawMessage("09129998877", "پیام بی‌ربط", 900L),
            SmsRawMessage("short", "اشتراک ویژه علی", 800L) // invalid phone
        )

        val results = SmsInboxScanner.matchAndGroup(messages, "اشتراک ویژه علی")
        assertEquals(2, results.size)

        // Sorted by latestTimestamp descending
        assertEquals("09121112233", results[0].normalizedPhone)
        assertEquals(2, results[0].matchCount)
        assertEquals(500L, results[0].latestTimestamp)

        assertEquals("09354445566", results[1].normalizedPhone)
        assertEquals(1, results[1].matchCount)
        assertEquals(350L, results[1].latestTimestamp)
    }

    @Test
    fun returnsEmptyForBlankQuery() {
        val messages = listOf(
            SmsRawMessage("09121112233", "test message", 100L)
        )
        assertTrue(SmsInboxScanner.matchAndGroup(messages, "   ").isEmpty())
    }
}
