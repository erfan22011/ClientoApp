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
    val tags: List<TagEntity> = emptyList()
)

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
    val purchasedCount: Int = 0,
    val notPurchasedCount: Int = 0,
    val totalAmount: Long = 0L,
    val noMessageCount: Int = 0,
    val deletedCount: Int = 0,
    val recentActiveCount: Int = 0
)
