package com.cliento.crm

import com.cliento.crm.data.io.CustomerExcelMapper
import com.cliento.crm.data.io.XlsxCodec
import com.cliento.crm.data.local.PurchaseStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream

class XlsxCodecTest {

    @Test
    fun roundTripWritesAndReadsPersianRows() {
        val headers = CustomerExcelMapper.exportHeadersFa
        val rows = listOf(
            listOf("علی رضایی", "09123456789", "اشتراک ویژه", "خریداری شده", "1500000", "ویژه", "VIP", "مشتری & <تست>", "2026-12-01"),
            listOf("Sara Ahmadi", "09351112233", "Basic", "Not Purchased", "0", "", "", "Follow up", "")
        )

        val out = ByteArrayOutputStream()
        XlsxCodec.write(out, headers, rows, sheetName = "مشتریان", rightToLeft = true)
        val parsed = XlsxCodec.read(out.toByteArray().inputStream())

        assertEquals(3, parsed.size)
        assertEquals(headers.first(), parsed[0][0])
        assertEquals("علی رضایی", parsed[1][0])
        assertEquals("09123456789", parsed[1][1])
        assertEquals("مشتری & <تست>", parsed[1][7])
        assertEquals("Sara Ahmadi", parsed[2][0])
    }

    @Test
    fun sanitizesFormulaInjection() {
        val out = ByteArrayOutputStream()
        XlsxCodec.write(out, listOf("Name"), listOf(listOf("=CMD|' /C calc'!A0")))
        val parsed = XlsxCodec.read(out.toByteArray().inputStream())
        assertTrue(parsed[1][0].startsWith("'="))
    }

    @Test
    fun parsesImportPreviewWithDuplicatesAndErrors() {
        val raw = listOf(
            listOf("نام", "شماره", "اشتراک", "وضعیت", "مبلغ"),
            listOf("جدید", "۰۹۱۲۱۱۱۲۲۳۳", "Pro", "خریداری شده", "200000"),
            listOf("تکراری در دیتابیس", "+989120000000", "Pro", "purchased", "300000"),
            listOf("تکراری در فایل", "09121112233", "Pro", "not", "100"),
            listOf("", "09129998877", "", "", "")
        )
        val preview = CustomerExcelMapper.parseRows(raw, setOf("09120000000"))
        assertEquals(1, preview.validNewRows.size)
        assertEquals(PurchaseStatus.PURCHASED, preview.validNewRows.first().purchaseStatus)
        assertEquals(1, preview.duplicateDbRows.size)
        assertEquals(2, preview.errorRows.size)
    }

    @Test
    fun parsesUtf8BomCsvFallbackWithQuotedFields() {
        val csv = "\uFEFFنام و نام خانوادگی,شماره تماس,نام اشتراک / محصول,وضعیت خرید,مبلغ خرید\r\n" +
            ",09120000001,sample_user_1,خریداری شده,0\r\n" +
            "\"نام, تست\",09120000002,\"subA و subB\",خریداری شده,250000\r\n"
        val rows = XlsxCodec.read(csv.toByteArray(Charsets.UTF_8).inputStream())
        assertEquals(3, rows.size)
        assertEquals("09120000001", rows[1][1])
        assertEquals("sample_user_1", rows[1][2])
        assertEquals("نام, تست", rows[2][0])
        assertEquals("subA و subB", rows[2][2])

        val preview = CustomerExcelMapper.parseRows(rows, emptySet())
        assertEquals(2, preview.validNewRows.size)
        assertEquals(0, preview.errorRows.size)
        assertEquals(PurchaseStatus.PURCHASED, preview.validNewRows[0].purchaseStatus)
    }

    @Test
    fun writesBrandedBannerAndImportsItBackwardsCompatibly() {
        val headers = CustomerExcelMapper.exportHeadersFa
        val rows = listOf(
            listOf("مشتری تست", "09120000003", "test_sub_1", "خریداری شده", "100000", "", "", "یادداشت", "2026-12-22", "پرداخت نشده (بدهی)", "50000", "تسویه پایان ماه")
        )
        val out = ByteArrayOutputStream()
        XlsxCodec.write(
            outputStream = out,
            headers = headers,
            rows = rows,
            sheetName = "مشتریان",
            rightToLeft = true,
            titleBanner = "خروجی برنامه Cliento | کلاینتو"
        )
        val parsed = XlsxCodec.read(out.toByteArray().inputStream())
        assertEquals("خروجی برنامه Cliento | کلاینتو", parsed[0][0])
        assertEquals(headers.first(), parsed[1][0])

        val preview = CustomerExcelMapper.parseRows(parsed, emptySet())
        assertEquals(1, preview.validNewRows.size)
        assertEquals(0, preview.errorRows.size)
        assertEquals("test_sub_1", preview.validNewRows[0].subscriptionName)
    }
}
