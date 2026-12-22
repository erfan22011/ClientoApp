package com.cliento.crm

import com.cliento.crm.core.util.CustomerValidator
import com.cliento.crm.core.util.ValidationError
import com.cliento.crm.data.local.CustomerFilter
import com.cliento.crm.data.local.CustomerQueryBuilder
import com.cliento.crm.data.local.CustomerSortOption
import com.cliento.crm.data.local.PurchaseStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CustomerValidatorAndQueryTest {

    @Test
    fun detectsValidationErrors() {
        val errs = CustomerValidator.validate("", "12", "-5")
        assertTrue(ValidationError.SUBSCRIPTION_REQUIRED in errs)
        assertTrue(ValidationError.PHONE_INVALID in errs)
        assertTrue(ValidationError.INVALID_AMOUNT in errs)
    }

    @Test
    fun detectsDuplicatePhone() {
        val errs = CustomerValidator.validate("VIP Plan", "09123456789", "1000", isDuplicatePhone = true)
        assertEquals(listOf(ValidationError.PHONE_DUPLICATE), errs)
    }

    @Test
    fun allowsValidSubscriptionAndPhoneWithoutName() {
        val errs = CustomerValidator.validate("Pro-1405", "۰۹۱۲۳۴۵۶۷۸۹", "250000")
        assertTrue(errs.isEmpty())
    }

    @Test
    fun buildsParameterizedQueryWithCombinedFilters() {
        val filter = CustomerFilter(
            query = "علی",
            purchaseStatus = PurchaseStatus.PURCHASED,
            minAmount = 100000L,
            maxAmount = 5000000L,
            groupId = 3L,
            tagIds = setOf(1L, 2L),
            onlyNoMessages = true,
            sort = CustomerSortOption.AMOUNT_DESC
        )
        val q = CustomerQueryBuilder.build(filter)
        assertTrue(q.sql.contains("c.is_deleted = ?"))
        assertTrue(q.sql.contains("c.last_message_at IS NULL"))
        assertTrue(q.sql.contains("ORDER BY c.purchase_amount DESC"))
        assertTrue(q.argCount >= 12)
    }
}
