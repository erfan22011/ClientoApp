package com.cliento.crm.data.io

import com.cliento.crm.core.util.CurrencyFormatter
import com.cliento.crm.core.util.DateUtils
import com.cliento.crm.core.util.DigitUtils
import com.cliento.crm.core.util.PhoneNormalizer
import com.cliento.crm.data.local.PurchaseStatus

enum class DuplicateImportStrategy {
    SKIP,
    UPDATE
}

data class ParsedImportRow(
    val rowNumber: Int,
    val fullName: String,
    val phoneNumber: String,
    val normalizedPhone: String,
    val subscriptionName: String,
    val purchaseStatus: PurchaseStatus,
    val purchaseAmount: Long,
    val groupNames: List<String>,
    val tagNames: List<String>,
    val notes: String,
    val lastMessageAt: Long?,
    val isDuplicateInFile: Boolean = false,
    val isExistingInDb: Boolean = false,
    val error: String? = null
)

data class ImportPreview(
    val totalRows: Int,
    val validNewRows: List<ParsedImportRow>,
    val duplicateDbRows: List<ParsedImportRow>,
    val errorRows: List<ParsedImportRow>
)

data class ImportSummary(
    val insertedCount: Int,
    val updatedCount: Int,
    val skippedCount: Int,
    val errorCount: Int
)

object CustomerExcelMapper {

    val exportHeadersFa = listOf(
        "نام و نام خانوادگی",
        "شماره تماس",
        "نام اشتراک / محصول",
        "وضعیت خرید",
        "مبلغ خرید",
        "گروه‌ها",
        "برچسب‌ها",
        "یادداشت",
        "تاریخ آخرین پیام",
        "وضعیت پرداخت",
        "مبلغ بدهی",
        "یادداشت بدهی"
    )

    val exportHeadersEn = listOf(
        "Full Name",
        "Phone Number",
        "Subscription",
        "Purchase Status",
        "Purchase Amount",
        "Groups",
        "Tags",
        "Notes",
        "Last Message Date",
        "Payment Status",
        "Debt Amount",
        "Debt Note"
    )

    fun parseRows(
        rawRows: List<List<String>>,
        existingNormalizedPhones: Set<String>
    ): ImportPreview {
        if (rawRows.isEmpty()) {
            return ImportPreview(0, emptyList(), emptyList(), emptyList())
        }

        // Skip optional branded banner row ("خروجی برنامه Cliento | کلاینتو")
        val firstNonBlankIdx = rawRows.indexOfFirst { row -> row.any { it.isNotBlank() } }
        if (firstNonBlankIdx == -1) {
            return ImportPreview(0, emptyList(), emptyList(), emptyList())
        }
        val afterBanner = rawRows.drop(firstNonBlankIdx).let { list ->
            val topText = DigitUtils.normalizeForSearch(list.first().joinToString(" "))
            if (topText.contains("cliento") || topText.contains("کلاینتو") || topText.contains("خروجی برنامه")) {
                list.drop(1)
            } else {
                list
            }
        }
        if (afterBanner.isEmpty()) {
            return ImportPreview(0, emptyList(), emptyList(), emptyList())
        }

        // Detect header row by checking first remaining row for common keywords
        val firstRow = afterBanner.first()
        val hasHeader = firstRow.any { cell ->
            val norm = DigitUtils.normalizeForSearch(cell)
            norm.contains("name") || norm.contains("phone") || norm.contains("نام") || norm.contains("شماره") || norm.contains("موبایل") || norm.contains("تلفن")
        }

        val dataRows = if (hasHeader) afterBanner.drop(1) else afterBanner
        val seenPhones = mutableSetOf<String>()
        val validNew = mutableListOf<ParsedImportRow>()
        val duplicatesDb = mutableListOf<ParsedImportRow>()
        val errors = mutableListOf<ParsedImportRow>()

        dataRows.forEachIndexed { idx, row ->
            val rowNumber = if (hasHeader) idx + 2 else idx + 1
            if (row.all { it.isBlank() }) return@forEachIndexed

            val name = row.getOrNull(0)?.trim().orEmpty()
            val phoneRaw = row.getOrNull(1)?.trim().orEmpty()
            val subscription = row.getOrNull(2)?.trim().orEmpty()
            val statusRaw = row.getOrNull(3)?.trim().orEmpty()
            val amountRaw = row.getOrNull(4)?.trim().orEmpty()
            val groupsRaw = row.getOrNull(5)?.trim().orEmpty()
            val tagsRaw = row.getOrNull(6)?.trim().orEmpty()
            val notes = row.getOrNull(7)?.trim().orEmpty()
            val lastMsgRaw = row.getOrNull(8)?.trim().orEmpty()

            val normalizedPhone = PhoneNormalizer.normalize(phoneRaw)
            val parsedAmount = if (amountRaw.isBlank()) 0L else CurrencyFormatter.parseAmount(amountRaw)
            val status = parseStatus(statusRaw)
            val lastMsgAt = DateUtils.parseFlexibleDate(lastMsgRaw)
            val groups = splitList(groupsRaw)
            val tags = splitList(tagsRaw)

            val error = when {
                phoneRaw.isBlank() -> "Phone is required / شماره الزامی است"
                !PhoneNormalizer.isValid(phoneRaw) -> "Invalid phone / شماره نامعتبر"
                subscription.isBlank() -> "Subscription is required / نام اشتراک الزامی است"
                parsedAmount == null -> "Invalid amount / مبلغ نامعتبر"
                normalizedPhone in seenPhones -> "Duplicate in file / شماره تکراری در فایل"
                else -> null
            }

            if (error != null) {
                errors.add(
                    ParsedImportRow(
                        rowNumber = rowNumber,
                        fullName = name,
                        phoneNumber = phoneRaw,
                        normalizedPhone = normalizedPhone,
                        subscriptionName = subscription,
                        purchaseStatus = status,
                        purchaseAmount = parsedAmount ?: 0L,
                        groupNames = groups,
                        tagNames = tags,
                        notes = notes,
                        lastMessageAt = lastMsgAt,
                        isDuplicateInFile = normalizedPhone in seenPhones,
                        error = error
                    )
                )
            } else {
                seenPhones.add(normalizedPhone)
                val parsed = ParsedImportRow(
                    rowNumber = rowNumber,
                    fullName = name,
                    phoneNumber = normalizedPhone,
                    normalizedPhone = normalizedPhone,
                    subscriptionName = subscription,
                    purchaseStatus = status,
                    purchaseAmount = parsedAmount ?: 0L,
                    groupNames = groups,
                    tagNames = tags,
                    notes = notes,
                    lastMessageAt = lastMsgAt,
                    isExistingInDb = normalizedPhone in existingNormalizedPhones
                )
                if (parsed.isExistingInDb) {
                    duplicatesDb.add(parsed)
                } else {
                    validNew.add(parsed)
                }
            }
        }

        return ImportPreview(
            totalRows = validNew.size + duplicatesDb.size + errors.size,
            validNewRows = validNew,
            duplicateDbRows = duplicatesDb,
            errorRows = errors
        )
    }

    private fun parseStatus(raw: String): PurchaseStatus {
        val norm = DigitUtils.normalizeForSearch(raw)
        return when {
            norm.contains("خریداری نشده") || norm.contains("نخریده") || norm.contains("not") || norm == "0" || norm == "no" ->
                PurchaseStatus.NOT_PURCHASED
            norm.contains("خریداری شده") || norm.contains("خریده") || norm.contains("purchased") || norm == "1" || norm == "yes" || norm == "paid" ->
                PurchaseStatus.PURCHASED
            else -> PurchaseStatus.NOT_PURCHASED
        }
    }

    private fun splitList(raw: String): List<String> {
        if (raw.isBlank()) return emptyList()
        return raw.split(',', '،', ';', '؛', '|')
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
    }
}
