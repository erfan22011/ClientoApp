package com.cliento.crm.data.local

import androidx.room.TypeConverter

class Converters {
    @TypeConverter
    fun fromPurchaseStatus(value: PurchaseStatus): String = value.name

    @TypeConverter
    fun toPurchaseStatus(value: String): PurchaseStatus =
        runCatching { PurchaseStatus.valueOf(value) }.getOrDefault(PurchaseStatus.NOT_PURCHASED)

    @TypeConverter
    fun fromOperationType(value: OperationType): String = value.name

    @TypeConverter
    fun toOperationType(value: String): OperationType =
        runCatching { OperationType.valueOf(value) }.getOrDefault(OperationType.CUSTOMER_UPDATED)
}
