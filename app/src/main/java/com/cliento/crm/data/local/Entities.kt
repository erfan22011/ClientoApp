package com.cliento.crm.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

@Serializable
enum class PurchaseStatus {
    PURCHASED,
    NOT_PURCHASED
}

@Serializable
enum class OperationType {
    CUSTOMER_CREATED,
    CUSTOMER_UPDATED,
    CUSTOMER_DELETED,
    CUSTOMER_RESTORED,
    CUSTOMER_PERMANENT_DELETED,
    GROUP_CREATED,
    GROUP_UPDATED,
    GROUP_DELETED,
    GROUP_MEMBERSHIP_CHANGED,
    TAG_CREATED,
    TAG_UPDATED,
    TAG_DELETED,
    TAG_ASSIGNMENT_CHANGED,
    EXCEL_IMPORTED,
    EXCEL_EXPORTED,
    BACKUP_CREATED,
    BACKUP_RESTORED,
    SMS_PREPARED,
    SMS_CONFIRMED
}

@Serializable
@Entity(
    tableName = "customers",
    indices = [
        Index(value = ["normalized_phone"], unique = true),
        Index(value = ["is_deleted"]),
        Index(value = ["purchase_status"]),
        Index(value = ["subscription_name"]),
        Index(value = ["purchase_amount"]),
        Index(value = ["last_message_at"]),
        Index(value = ["created_at"]),
        Index(value = ["updated_at"]),
        Index(value = ["normalized_name"]),
        Index(value = ["has_debt"])
    ]
)
data class CustomerEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    @ColumnInfo(name = "full_name")
    val fullName: String,
    @ColumnInfo(name = "normalized_name")
    val normalizedName: String,
    @ColumnInfo(name = "phone_number")
    val phoneNumber: String,
    @ColumnInfo(name = "normalized_phone")
    val normalizedPhone: String,
    @ColumnInfo(name = "subscription_name")
    val subscriptionName: String = "",
    @ColumnInfo(name = "normalized_subscription")
    val normalizedSubscription: String = "",
    @ColumnInfo(name = "purchase_status")
    val purchaseStatus: PurchaseStatus = PurchaseStatus.PURCHASED,
    @ColumnInfo(name = "purchase_amount")
    val purchaseAmount: Long = 0L,
    @ColumnInfo(name = "notes")
    val notes: String = "",
    @ColumnInfo(name = "normalized_notes")
    val normalizedNotes: String = "",
    @ColumnInfo(name = "last_message_at")
    val lastMessageAt: Long? = null,
    @ColumnInfo(name = "created_at")
    val createdAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "updated_at")
    val updatedAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "is_deleted")
    val isDeleted: Boolean = false,
    @ColumnInfo(name = "deleted_at")
    val deletedAt: Long? = null,
    @ColumnInfo(name = "has_debt")
    val hasDebt: Boolean = false,
    @ColumnInfo(name = "debt_amount")
    val debtAmount: Long = 0L,
    @ColumnInfo(name = "debt_note")
    val debtNote: String = "",
    @ColumnInfo(name = "debt_subscriptions")
    val debtSubscriptions: String = ""
)

@Serializable
@Entity(
    tableName = "customer_phones",
    foreignKeys = [
        ForeignKey(
            entity = CustomerEntity::class,
            parentColumns = ["id"],
            childColumns = ["customer_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["customer_id"]),
        Index(value = ["normalized_phone"], unique = true)
    ]
)
data class CustomerPhoneEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    @ColumnInfo(name = "customer_id")
    val customerId: Long,
    @ColumnInfo(name = "phone_number")
    val phoneNumber: String,
    @ColumnInfo(name = "normalized_phone")
    val normalizedPhone: String
)

@Serializable
@Entity(
    tableName = "customer_subscriptions",
    foreignKeys = [
        ForeignKey(
            entity = CustomerEntity::class,
            parentColumns = ["id"],
            childColumns = ["customer_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["customer_id"]),
        Index(value = ["normalized_subscription"])
    ]
)
data class CustomerSubscriptionEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    @ColumnInfo(name = "customer_id")
    val customerId: Long,
    @ColumnInfo(name = "subscription_name")
    val subscriptionName: String,
    @ColumnInfo(name = "normalized_subscription")
    val normalizedSubscription: String
)

@Serializable
@Entity(
    tableName = "customer_groups",
    indices = [Index(value = ["name"], unique = true)]
)
data class GroupEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    @ColumnInfo(name = "name")
    val name: String,
    @ColumnInfo(name = "description")
    val description: String = "",
    @ColumnInfo(name = "color_hex")
    val colorHex: String = "#0F4C81",
    @ColumnInfo(name = "created_at")
    val createdAt: Long = System.currentTimeMillis()
)

@Serializable
@Entity(
    tableName = "customer_group_cross_ref",
    primaryKeys = ["customer_id", "group_id"],
    foreignKeys = [
        ForeignKey(
            entity = CustomerEntity::class,
            parentColumns = ["id"],
            childColumns = ["customer_id"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = GroupEntity::class,
            parentColumns = ["id"],
            childColumns = ["group_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["group_id"]), Index(value = ["customer_id"])]
)
data class CustomerGroupCrossRef(
    @ColumnInfo(name = "customer_id")
    val customerId: Long,
    @ColumnInfo(name = "group_id")
    val groupId: Long
)

@Serializable
@Entity(
    tableName = "tags",
    indices = [Index(value = ["name"], unique = true)]
)
data class TagEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    @ColumnInfo(name = "name")
    val name: String,
    @ColumnInfo(name = "normalized_name")
    val normalizedName: String,
    @ColumnInfo(name = "color_hex")
    val colorHex: String = "#0D9488",
    @ColumnInfo(name = "created_at")
    val createdAt: Long = System.currentTimeMillis()
)

@Serializable
@Entity(
    tableName = "customer_tag_cross_ref",
    primaryKeys = ["customer_id", "tag_id"],
    foreignKeys = [
        ForeignKey(
            entity = CustomerEntity::class,
            parentColumns = ["id"],
            childColumns = ["customer_id"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = TagEntity::class,
            parentColumns = ["id"],
            childColumns = ["tag_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["tag_id"]), Index(value = ["customer_id"])]
)
data class CustomerTagCrossRef(
    @ColumnInfo(name = "customer_id")
    val customerId: Long,
    @ColumnInfo(name = "tag_id")
    val tagId: Long
)

@Serializable
@Entity(tableName = "sms_templates")
data class SmsTemplateEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    @ColumnInfo(name = "title")
    val title: String,
    @ColumnInfo(name = "body")
    val body: String,
    @ColumnInfo(name = "created_at")
    val createdAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "updated_at")
    val updatedAt: Long = System.currentTimeMillis()
)

@Serializable
@Entity(
    tableName = "operation_logs",
    indices = [
        Index(value = ["timestamp"]),
        Index(value = ["type"])
    ]
)
data class OperationLogEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    @ColumnInfo(name = "type")
    val type: OperationType,
    @ColumnInfo(name = "title")
    val title: String,
    @ColumnInfo(name = "details")
    val details: String = "",
    @ColumnInfo(name = "entity_type")
    val entityType: String = "",
    @ColumnInfo(name = "entity_id")
    val entityId: Long? = null,
    @ColumnInfo(name = "timestamp")
    val timestamp: Long = System.currentTimeMillis()
)

@Serializable
@Entity(tableName = "bank_cards")
data class BankCardEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    @ColumnInfo(name = "card_number")
    val cardNumber: String,
    @ColumnInfo(name = "holder_name")
    val holderName: String = "",
    @ColumnInfo(name = "bank_name")
    val bankName: String = "",
    @ColumnInfo(name = "is_default")
    val isDefault: Boolean = false,
    @ColumnInfo(name = "created_at")
    val createdAt: Long = System.currentTimeMillis()
)

@Serializable
@Entity(
    tableName = "invoices",
    indices = [Index(value = ["created_at"])]
)
data class InvoiceEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    @ColumnInfo(name = "invoice_number")
    val invoiceNumber: String,
    @ColumnInfo(name = "customer_name")
    val customerName: String,
    @ColumnInfo(name = "description")
    val description: String = "",
    @ColumnInfo(name = "amount")
    val amount: Long = 0L,
    @ColumnInfo(name = "currency_label")
    val currencyLabel: String = "تومان",
    @ColumnInfo(name = "card_number")
    val cardNumber: String,
    @ColumnInfo(name = "card_holder")
    val cardHolder: String = "",
    @ColumnInfo(name = "bank_name")
    val bankName: String = "",
    @ColumnInfo(name = "theme_index")
    val themeIndex: Int = 0,
    @ColumnInfo(name = "created_at")
    val createdAt: Long = System.currentTimeMillis()
)
