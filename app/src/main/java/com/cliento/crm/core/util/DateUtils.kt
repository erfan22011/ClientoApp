package com.cliento.crm.core.util

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * Formats timestamps in Jalali (Solar Hijri) for Persian locale and Gregorian for English locale,
 * with zero external dependencies.
 */
object DateUtils {

    private val gregorianDateTime = ThreadLocal.withInitial {
        SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
    }
    private val gregorianDate = ThreadLocal.withInitial {
        SimpleDateFormat("yyyy-MM-dd", Locale.US)
    }

    fun formatDateTime(epochMillis: Long?, isPersian: Boolean): String {
        if (epochMillis == null || epochMillis <= 0L) return ""
        return if (isPersian) {
            val (jy, jm, jd, hh, mm) = toJalaliDateTime(epochMillis)
            val raw = String.format(Locale.US, "%04d/%02d/%02d %02d:%02d", jy, jm, jd, hh, mm)
            DigitUtils.toPersianDigits(raw)
        } else {
            gregorianDateTime.get()?.format(Date(epochMillis)).orEmpty()
        }
    }

    fun formatDate(epochMillis: Long?, isPersian: Boolean): String {
        if (epochMillis == null || epochMillis <= 0L) return ""
        return if (isPersian) {
            val (jy, jm, jd) = toJalaliDate(epochMillis)
            val raw = String.format(Locale.US, "%04d/%02d/%02d", jy, jm, jd)
            DigitUtils.toPersianDigits(raw)
        } else {
            gregorianDate.get()?.format(Date(epochMillis)).orEmpty()
        }
    }

    fun formatExportDate(epochMillis: Long?): String {
        if (epochMillis == null || epochMillis <= 0L) return ""
        return gregorianDate.get()?.format(Date(epochMillis)).orEmpty()
    }

    fun parseFlexibleDate(raw: String): Long? {
        val cleaned = DigitUtils.toAsciiDigits(raw.trim())
        if (cleaned.isEmpty()) return null
        val normalized = cleaned.replace('/', '-')
        val patterns = listOf("yyyy-MM-dd HH:mm", "yyyy-MM-dd")
        for (pattern in patterns) {
            try {
                val sdf = SimpleDateFormat(pattern, Locale.US).apply { isLenient = false }
                val date = sdf.parse(normalized)
                if (date != null) return date.time
            } catch (_: Exception) {
                // try next pattern
            }
        }
        return cleaned.toLongOrNull()?.takeIf { it > 0L }
    }

    fun startOfDay(epochMillis: Long): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = epochMillis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    fun endOfDay(epochMillis: Long): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = epochMillis
            set(Calendar.HOUR_OF_DAY, 23)
            set(Calendar.MINUTE, 59)
            set(Calendar.SECOND, 59)
            set(Calendar.MILLISECOND, 999)
        }
        return cal.timeInMillis
    }

    /**
     * Converts Gregorian epoch millis to Jalali (year, month, day).
     * Standard Kazimierz M. Borkowski algorithm.
     */
    fun toJalaliDate(epochMillis: Long): Triple<Int, Int, Int> {
        val cal = Calendar.getInstance().apply { timeInMillis = epochMillis }
        val gy = cal.get(Calendar.YEAR)
        val gm = cal.get(Calendar.MONTH) + 1
        val gd = cal.get(Calendar.DAY_OF_MONTH)
        return gregorianToJalali(gy, gm, gd)
    }

    private data class JalaliDateTime(val y: Int, val m: Int, val d: Int, val h: Int, val min: Int)

    private fun toJalaliDateTime(epochMillis: Long): JalaliDateTime {
        val cal = Calendar.getInstance().apply { timeInMillis = epochMillis }
        val (jy, jm, jd) = gregorianToJalali(
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH)
        )
        return JalaliDateTime(jy, jm, jd, cal.get(Calendar.HOUR_OF_DAY), cal.get(Calendar.MINUTE))
    }

    fun gregorianToJalali(gy: Int, gm: Int, gd: Int): Triple<Int, Int, Int> {
        val gDaysInMonth = intArrayOf(0, 31, 59, 90, 120, 151, 181, 212, 243, 273, 304, 334)
        val gy2 = if (gm > 2) gy + 1 else gy
        var days = 355666 + (365 * gy) + ((gy2 + 3) / 4) - ((gy2 + 99) / 100) + ((gy2 + 399) / 400) + gd + gDaysInMonth[gm - 1]
        var jy = -1595 + 33 * (days / 12053)
        days %= 12053
        jy += 4 * (days / 1461)
        days %= 1461
        if (days > 365) {
            jy += (days - 1) / 365
            days = (days - 1) % 365
        }
        val jm = if (days < 186) 1 + days / 31 else 7 + (days - 186) / 30
        val jd = 1 + if (days < 186) days % 31 else (days - 186) % 30
        return Triple(jy, jm, jd)
    }
}
