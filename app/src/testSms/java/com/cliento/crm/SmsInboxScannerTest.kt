package com.cliento.crm

import com.cliento.crm.data.io.SmsInboxScanner
import com.cliento.crm.data.io.SmsRawMessage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SmsInboxScannerTest {

    @Test
    fun matchesSubscriptionCaseInsensitivelyAndGroupsByPhone() {
        val messages = listOf(
            SmsRawMessage("+989123456789", "سلام اشتراک fatemeh1394 تمدید شد", 2000L, 1),
            SmsRawMessage("09123456789", "تایید سفارش Fatemeh1394", 3000L, 2),
            SmsRawMessage("09351112233", "پیام نامرتبط", 4000L, 1),
            SmsRawMessage("09129998877", "درخواست FATEMEH1394", 1000L, 1)
        )
        val matches = SmsInboxScanner.matchAndGroup(messages, "Fatemeh1394")
        assertEquals(2, matches.size)
        assertEquals("09123456789", matches[0].normalizedPhone)
        assertEquals(2, matches[0].matchCount)
        assertEquals("09129998877", matches[1].normalizedPhone)
        assertEquals(1, matches[1].matchCount)
    }

    @Test
    fun ignoresBlankQueryAndInvalidAddresses() {
        val messages = listOf(
            SmsRawMessage("IRANCELL", "Fatemeh1394", 1000L, 1),
            SmsRawMessage("123", "Fatemeh1394", 1000L, 1)
        )
        assertTrue(SmsInboxScanner.matchAndGroup(messages, "   ").isEmpty())
        assertTrue(SmsInboxScanner.matchAndGroup(messages, "Fatemeh1394").isEmpty())
    }
}
