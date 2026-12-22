package com.cliento.crm

import com.cliento.crm.core.util.DigitUtils
import com.cliento.crm.core.util.PhoneNormalizer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PhoneNormalizerTest {

    @Test
    fun normalizesPersianAndArabicDigits() {
        assertEquals("09123456789", PhoneNormalizer.normalize("۰۹۱۲ ۳۴۵ ۶۷۸۹"))
        assertEquals("09123456789", PhoneNormalizer.normalize("٠٩١٢-٣٤٥-٦٧٨٩"))
    }

    @Test
    fun normalizesIranianPrefixes() {
        assertEquals("09123456789", PhoneNormalizer.normalize("+98 912 345 6789"))
        assertEquals("09123456789", PhoneNormalizer.normalize("00989123456789"))
        assertEquals("09123456789", PhoneNormalizer.normalize("989123456789"))
        assertEquals("09123456789", PhoneNormalizer.normalize("9123456789"))
        assertEquals("09123456789", PhoneNormalizer.normalize("09123456789"))
    }

    @Test
    fun preservesInternationalNumbers() {
        assertEquals("+15551234567", PhoneNormalizer.normalize("+1 (555) 123-4567"))
    }

    @Test
    fun validatesPhoneLength() {
        assertTrue(PhoneNormalizer.isValid("۰۹۱۲۳۴۵۶۷۸۹"))
        assertFalse(PhoneNormalizer.isValid("123"))
        assertFalse(PhoneNormalizer.isValid(""))
        assertFalse(PhoneNormalizer.isValid("abc"))
    }

    @Test
    fun normalizesSearchText() {
        val norm = DigitUtils.normalizeForSearch("  علي\u200Cرضا كرمي ۰۹۱۲  ")
        assertEquals("علی رضا کرمی 0912", norm)
    }
}
