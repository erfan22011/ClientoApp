package com.cliento.crm.data.local

import androidx.sqlite.db.SimpleSQLiteQuery
import androidx.sqlite.db.SupportSQLiteQuery
import com.cliento.crm.core.util.DateUtils
import com.cliento.crm.core.util.DigitUtils
import com.cliento.crm.core.util.PhoneNormalizer

enum class CustomerSortOption {
    CREATED_DESC,
    UPDATED_DESC,
    NAME_ASC,
    AMOUNT_DESC,
    AMOUNT_ASC,
    LAST_MESSAGE_ASC,
    LAST_MESSAGE_DESC
}

data class CustomerFilter(
    val query: String = "",
    val purchaseStatus: PurchaseStatus? = null,
    val minAmount: Long? = null,
    val maxAmount: Long? = null,
    val subscriptionName: String = "",
    val groupId: Long? = null,
    val tagIds: Set<Long> = emptySet(),
    val lastMessageFrom: Long? = null,
    val lastMessageTo: Long? = null,
    val onlyNoMessages: Boolean = false,
    val onlyDeleted: Boolean = false,
    val onlyWithDebt: Boolean = false,
    val sort: CustomerSortOption = CustomerSortOption.CREATED_DESC
) {
    val activeFilterCount: Int
        get() = listOf(
            purchaseStatus != null,
            minAmount != null,
            maxAmount != null,
            subscriptionName.isNotBlank(),
            groupId != null,
            tagIds.isNotEmpty(),
            lastMessageFrom != null || lastMessageTo != null,
            onlyNoMessages,
            onlyWithDebt
        ).count { it }

    fun clearFilters(): CustomerFilter = copy(
        purchaseStatus = null,
        minAmount = null,
        maxAmount = null,
        subscriptionName = "",
        groupId = null,
        tagIds = emptySet(),
        lastMessageFrom = null,
        lastMessageTo = null,
        onlyNoMessages = false,
        onlyWithDebt = false
    )
}

/**
 * Builds fully parameterized SQLite queries for Room @RawQuery.
 * Prevents SQL injection and avoids loading the full customer table into memory.
 */
object CustomerQueryBuilder {

    fun build(filter: CustomerFilter): SupportSQLiteQuery {
        val whereClauses = mutableListOf<String>()
        val args = mutableListOf<Any>()

        whereClauses.add("c.is_deleted = ?")
        args.add(if (filter.onlyDeleted) 1 else 0)

        val trimmedQuery = filter.query.trim()
        if (trimmedQuery.isNotEmpty()) {
            val normalizedText = DigitUtils.normalizeForSearch(trimmedQuery)
            val textLike = "%$normalizedText%"
            // Only match against normalized phone digits when the query contains NO letters.
            // Prevents queries like "adriyan92" from stripping letters to "92" and matching unrelated phones!
            val isPhoneLikeQuery = trimmedQuery.none { it.isLetter() } &&
                PhoneNormalizer.normalize(trimmedQuery).isNotEmpty()
            val phoneLike = if (isPhoneLikeQuery) "%${PhoneNormalizer.normalize(trimmedQuery)}%" else null

            val clauses = mutableListOf(
                "c.normalized_name LIKE ?",
                "c.normalized_subscription LIKE ?",
                "c.normalized_notes LIKE ?",
                """EXISTS (
                    SELECT 1 FROM customer_subscriptions cs
                    WHERE cs.customer_id = c.id AND cs.normalized_subscription LIKE ?
                )""",
                """EXISTS (
                    SELECT 1 FROM customer_tag_cross_ref ctr
                    INNER JOIN tags t ON t.id = ctr.tag_id
                    WHERE ctr.customer_id = c.id AND t.normalized_name LIKE ?
                )"""
            )
            args.add(textLike)
            args.add(textLike)
            args.add(textLike)
            args.add(textLike)
            args.add(textLike)

            if (phoneLike != null) {
                clauses.add("c.normalized_phone LIKE ?")
                clauses.add("c.phone_number LIKE ?")
                clauses.add(
                    """EXISTS (
                        SELECT 1 FROM customer_phones cp
                        WHERE cp.customer_id = c.id AND (cp.normalized_phone LIKE ? OR cp.phone_number LIKE ?)
                    )"""
                )
                args.add(phoneLike)
                args.add(textLike)
                args.add(phoneLike)
                args.add(textLike)
            }

            whereClauses.add("(${clauses.joinToString(" OR ")})")
        }

        if (filter.onlyWithDebt) {
            whereClauses.add("c.has_debt = 1")
        }

        filter.purchaseStatus?.let {
            whereClauses.add("c.purchase_status = ?")
            args.add(it.name)
        }

        filter.minAmount?.let {
            whereClauses.add("c.purchase_amount >= ?")
            args.add(it)
        }

        filter.maxAmount?.let {
            whereClauses.add("c.purchase_amount <= ?")
            args.add(it)
        }

        if (filter.subscriptionName.isNotBlank()) {
            val subLike = "%${DigitUtils.normalizeForSearch(filter.subscriptionName)}%"
            whereClauses.add(
                """(
                    c.normalized_subscription LIKE ?
                    OR EXISTS (
                        SELECT 1 FROM customer_subscriptions cs
                        WHERE cs.customer_id = c.id AND cs.normalized_subscription LIKE ?
                    )
                )"""
            )
            args.add(subLike)
            args.add(subLike)
        }

        filter.groupId?.let { gid ->
            whereClauses.add(
                """EXISTS (
                    SELECT 1 FROM customer_group_cross_ref cgr
                    WHERE cgr.customer_id = c.id AND cgr.group_id = ?
                )"""
            )
            args.add(gid)
        }

        if (filter.tagIds.isNotEmpty()) {
            val placeholders = filter.tagIds.joinToString(",") { "?" }
            whereClauses.add(
                """EXISTS (
                    SELECT 1 FROM customer_tag_cross_ref ctr
                    WHERE ctr.customer_id = c.id AND ctr.tag_id IN ($placeholders)
                )"""
            )
            args.addAll(filter.tagIds)
        }

        if (filter.onlyNoMessages) {
            whereClauses.add("c.last_message_at IS NULL")
        } else {
            filter.lastMessageFrom?.let {
                whereClauses.add("c.last_message_at IS NOT NULL AND c.last_message_at >= ?")
                args.add(DateUtils.startOfDay(it))
            }
            filter.lastMessageTo?.let {
                whereClauses.add("c.last_message_at IS NOT NULL AND c.last_message_at <= ?")
                args.add(DateUtils.endOfDay(it))
            }
        }

        val orderBy = when (filter.sort) {
            CustomerSortOption.CREATED_DESC -> "c.created_at DESC, c.id DESC"
            CustomerSortOption.UPDATED_DESC -> "c.updated_at DESC, c.id DESC"
            CustomerSortOption.NAME_ASC -> "c.normalized_name ASC, c.id ASC"
            CustomerSortOption.AMOUNT_DESC -> "c.purchase_amount DESC, c.id DESC"
            CustomerSortOption.AMOUNT_ASC -> "c.purchase_amount ASC, c.id ASC"
            CustomerSortOption.LAST_MESSAGE_ASC -> "CASE WHEN c.last_message_at IS NULL THEN 0 ELSE 1 END, c.last_message_at ASC"
            CustomerSortOption.LAST_MESSAGE_DESC -> "CASE WHEN c.last_message_at IS NULL THEN 1 ELSE 0 END, c.last_message_at DESC"
        }

        val sql = buildString {
            append("SELECT c.* FROM customers c ")
            if (whereClauses.isNotEmpty()) {
                append("WHERE ")
                append(whereClauses.joinToString(" AND "))
                append(" ")
            }
            append("ORDER BY ")
            append(orderBy)
        }

        return SimpleSQLiteQuery(sql, args.toTypedArray())
    }
}
