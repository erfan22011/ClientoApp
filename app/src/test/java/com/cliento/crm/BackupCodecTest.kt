package com.cliento.crm

import com.cliento.crm.data.io.BackupCodec
import com.cliento.crm.data.io.BackupPayload
import com.cliento.crm.data.io.BackupValidationResult
import com.cliento.crm.data.local.CustomerEntity
import com.cliento.crm.data.local.GroupEntity
import com.cliento.crm.data.local.OperationLogEntity
import com.cliento.crm.data.local.OperationType
import com.cliento.crm.data.local.PurchaseStatus
import com.cliento.crm.data.preferences.AppLanguage
import com.cliento.crm.data.preferences.CurrencyUnit
import com.cliento.crm.data.preferences.ThemeMode
import com.cliento.crm.data.preferences.UserPreferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupCodecTest {

    @Test
    fun encodesAndValidatesBackupRoundTrip() {
        val payload = BackupPayload(
            customers = listOf(
                CustomerEntity(
                    id = 1,
                    fullName = "محمد حسینی",
                    normalizedName = "محمد حسینی",
                    phoneNumber = "09123456789",
                    normalizedPhone = "09123456789",
                    purchaseStatus = PurchaseStatus.PURCHASED,
                    purchaseAmount = 2500000L
                )
            ),
            groups = listOf(GroupEntity(id = 1, name = "VIP")),
            operationLogs = listOf(OperationLogEntity(id = 1, type = OperationType.CUSTOMER_CREATED, title = "محمد حسینی")),
            preferences = UserPreferences(
                language = AppLanguage.PERSIAN,
                themeMode = ThemeMode.DARK,
                currency = CurrencyUnit.RIAL
            )
        )

        val encoded = BackupCodec.encode(payload)
        val result = BackupCodec.decodeAndValidate(encoded)
        assertTrue(result is BackupValidationResult.Valid)
        val restored = (result as BackupValidationResult.Valid).payload
        assertEquals(1, restored.customers.size)
        assertEquals("محمد حسینی", restored.customers.first().fullName)
        assertEquals(CurrencyUnit.RIAL, restored.preferences.currency)
    }

    @Test
    fun rejectsTamperedBackupChecksum() {
        val encoded = BackupCodec.encode(BackupPayload())
        val tampered = encoded.replace("Cliento", "Tampered")
        val result = BackupCodec.decodeAndValidate(tampered)
        assertTrue(result is BackupValidationResult.Invalid)
    }
}
