package com.cliento.crm

import com.cliento.crm.data.io.SmsTextExtractor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SmsTextExtractorTest {

    @Test
    fun extractsNormalizedNumbersAndFiltersBySubscription() {
        val sample = """
            اشتراک ویژه علی - شماره تماس: +98 912 111 2233
            مشتری جدید اشتراک نقره‌ای: 09359998877
            تمديد اشتراك ويژه علي: ۰۹۱۹۴۴۴۵۵۶۶
            متن بدون شماره
        """.trimIndent()

        val filtered = SmsTextExtractor.extract(sample, "اشتراک ویژه علی")
        assertEquals(2, filtered.size)
        assertEquals("09121112233", filtered[0].normalizedPhone)
        assertEquals("09194445566", filtered[1].normalizedPhone)

        val all = SmsTextExtractor.extract(sample)
        assertEquals(3, all.size)
    }

    @Test
    fun returnsEmptyForBlankOrNoNumberText() {
        assertTrue(SmsTextExtractor.extract("   ").isEmpty())
        assertTrue(SmsTextExtractor.extract("سلام فقط متن بدون شماره").isEmpty())
    }
}
