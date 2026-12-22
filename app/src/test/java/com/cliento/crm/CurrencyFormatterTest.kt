package com.cliento.crm

import com.cliento.crm.core.util.CurrencyFormatter
import com.cliento.crm.data.preferences.CurrencyUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CurrencyFormatterTest {

    @Test
    fun parsesPersianAndFormattedAmounts() {
        assertEquals(1250000L, CurrencyFormatter.parseAmount("۱,۲۵۰,۰۰۰"))
        assertEquals(500000L, CurrencyFormatter.parseAmount("500،000"))
        assertEquals(0L, CurrencyFormatter.parseAmount(""))
        assertNull(CurrencyFormatter.parseAmount("-100"))
        assertNull(CurrencyFormatter.parseAmount("abc"))
    }

    @Test
    fun formatsTomanAndRialWithEnglishDigits() {
        assertEquals("1,250,000 تومان", CurrencyFormatter.format(1250000L, CurrencyUnit.TOMAN, true))
        assertEquals("1,250,000 Toman", CurrencyFormatter.format(1250000L, CurrencyUnit.TOMAN, false))
        assertEquals("500,000 ریال", CurrencyFormatter.format(500000L, CurrencyUnit.RIAL, true))
        assertEquals("500,000 Rial", CurrencyFormatter.format(500000L, CurrencyUnit.RIAL, false))
    }
}
