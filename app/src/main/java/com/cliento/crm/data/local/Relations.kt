package com.cliento.crm.data.local

import androidx.room.Embedded
import androidx.room.Junction
import androidx.room.Relation

data class CustomerWithRelations(
    @Embedded val customer: CustomerEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "id",
        associateBy = Junction(
            value = CustomerGroupCrossRef::class,
            parentColumn = "customer_id",
            entityColumn = "group_id"
        )
    )
    val groups: List<GroupEntity> = emptyList(),
    @Relation(
        parentColumn = "id",
        entityColumn = "id",
        associateBy = Junction(
            value = CustomerTagCrossRef::class,
            parentColumn = "customer_id",
            entityColumn = "tag_id"
        )
    )
    val tags: List<TagEntity> = emptyList(),
    @Relation(
        parentColumn = "id",
        entityColumn = "customer_id"
    )
    val extraPhones: List<CustomerPhoneEntity> = emptyList(),
    @Relation(
        parentColumn = "id",
        entityColumn = "customer_id"
    )
    val extraSubscriptions: List<CustomerSubscriptionEntity> = emptyList()
) {
    val allPhones: List<String>
        get() = (listOf(customer.phoneNumber) + extraPhones.map { it.phoneNumber })
            .flatMap { it.split('|', '\n') }
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()

    val allSubscriptions: List<String>
        get() = (listOf(customer.subscriptionName) + extraSubscriptions.map { it.subscriptionName })
            .flatMap { it.split('|', '\n') }
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()

    val selectedDebtSubscriptions: List<String>
        get() {
            val saved = customer.debtSubscriptions
                .split("|")
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .distinct()
            return saved.ifEmpty { allSubscriptions }
        }

    fun debtSubscriptionsLabel(): String {
        return selectedDebtSubscriptions.joinToString(" و ")
            .ifBlank { customer.fullName.ifBlank { customer.phoneNumber } }
    }
}

data class GroupWithCount(
    @Embedded val group: GroupEntity,
    val customerCount: Int
)

data class TagWithCount(
    @Embedded val tag: TagEntity,
    val customerCount: Int
)

data class DashboardStats(
    val totalCustomers: Int = 0,
    val totalSubscriptions: Int = 0,
    val purchasedCount: Int = 0,
    val notPurchasedCount: Int = 0,
    val debtCount: Int = 0,
    val totalAmount: Long = 0L,
    val noMessageCount: Int = 0,
    val deletedCount: Int = 0,
    val recentActiveCount: Int = 0
)
