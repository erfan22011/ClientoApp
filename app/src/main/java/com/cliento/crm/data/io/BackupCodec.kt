package com.cliento.crm.data.io

import com.cliento.crm.data.local.BankCardEntity
import com.cliento.crm.data.local.CustomerEntity
import com.cliento.crm.data.local.CustomerGroupCrossRef
import com.cliento.crm.data.local.CustomerPhoneEntity
import com.cliento.crm.data.local.CustomerSubscriptionEntity
import com.cliento.crm.data.local.CustomerTagCrossRef
import com.cliento.crm.data.local.GroupEntity
import com.cliento.crm.data.local.InvoiceEntity
import com.cliento.crm.data.local.OperationLogEntity
import com.cliento.crm.data.local.SmsTemplateEntity
import com.cliento.crm.data.local.TagEntity
import com.cliento.crm.data.preferences.UserPreferences
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.security.MessageDigest

@Serializable
data class BackupPayload(
    val formatVersion: Int = CURRENT_FORMAT_VERSION,
    val appName: String = "Cliento",
    val exportedAt: Long = System.currentTimeMillis(),
    val customers: List<CustomerEntity> = emptyList(),
    val customerPhones: List<CustomerPhoneEntity> = emptyList(),
    val customerSubscriptions: List<CustomerSubscriptionEntity> = emptyList(),
    val groups: List<GroupEntity> = emptyList(),
    val customerGroupRefs: List<CustomerGroupCrossRef> = emptyList(),
    val tags: List<TagEntity> = emptyList(),
    val customerTagRefs: List<CustomerTagCrossRef> = emptyList(),
    val smsTemplates: List<SmsTemplateEntity> = emptyList(),
    val operationLogs: List<OperationLogEntity> = emptyList(),
    val preferences: UserPreferences = UserPreferences(),
    val bankCards: List<BankCardEntity> = emptyList(),
    val invoices: List<InvoiceEntity> = emptyList()
) {
    companion object {
        const val CURRENT_FORMAT_VERSION = 1
    }
}

@Serializable
data class BackupEnvelope(
    val format: String = FORMAT_ID,
    val version: Int = BackupPayload.CURRENT_FORMAT_VERSION,
    val checksumSha256: String,
    val payloadJson: String
) {
    companion object {
        const val FORMAT_ID = "cliento-backup"
    }
}

sealed class BackupValidationResult {
    data class Valid(val payload: BackupPayload) : BackupValidationResult()
    data class Invalid(val reason: String) : BackupValidationResult()
}

object BackupCodec {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = false
    }

    fun encode(payload: BackupPayload): String {
        val payloadJson = json.encodeToString(payload)
        val checksum = sha256Hex(payloadJson)
        val envelope = BackupEnvelope(
            format = BackupEnvelope.FORMAT_ID,
            version = payload.formatVersion,
            checksumSha256 = checksum,
            payloadJson = payloadJson
        )
        return json.encodeToString(envelope)
    }

    fun decodeAndValidate(rawJson: String): BackupValidationResult {
        if (rawJson.isBlank()) {
            return BackupValidationResult.Invalid("Backup file is empty.")
        }
        return try {
            val envelope = json.decodeFromString<BackupEnvelope>(rawJson)
            if (envelope.format != BackupEnvelope.FORMAT_ID) {
                return BackupValidationResult.Invalid("Unsupported backup format: ${envelope.format}")
            }
            if (envelope.version <= 0 || envelope.version > BackupPayload.CURRENT_FORMAT_VERSION) {
                return BackupValidationResult.Invalid("Unsupported backup version: ${envelope.version}")
            }
            val expectedChecksum = sha256Hex(envelope.payloadJson)
            if (!expectedChecksum.equals(envelope.checksumSha256, ignoreCase = true)) {
                return BackupValidationResult.Invalid("Backup checksum mismatch. File may be corrupted or modified.")
            }
            val payload = json.decodeFromString<BackupPayload>(envelope.payloadJson)
            // Relational integrity and uniqueness checks
            val customerIds = mutableSetOf<Long>()
            val customerPhones = mutableSetOf<String>()
            for (c in payload.customers) {
                if (c.normalizedPhone.isBlank()) {
                    return BackupValidationResult.Invalid("Backup contains customer with empty phone.")
                }
                if (c.fullName.isBlank() && c.subscriptionName.isBlank()) {
                    return BackupValidationResult.Invalid("Backup contains customer with empty name and subscription.")
                }
                if (!customerPhones.add(c.normalizedPhone)) {
                    return BackupValidationResult.Invalid("Backup contains duplicate normalized phone: ${c.normalizedPhone}")
                }
                if (!customerIds.add(c.id)) {
                    return BackupValidationResult.Invalid("Backup contains duplicate customer id: ${c.id}")
                }
            }
            val groupIds = mutableSetOf<Long>()
            val groupNames = mutableSetOf<String>()
            for (g in payload.groups) {
                if (g.name.isBlank()) {
                    return BackupValidationResult.Invalid("Backup contains group with empty name.")
                }
                if (!groupNames.add(g.name)) {
                    return BackupValidationResult.Invalid("Backup contains duplicate group name: ${g.name}")
                }
                if (!groupIds.add(g.id)) {
                    return BackupValidationResult.Invalid("Backup contains duplicate group id: ${g.id}")
                }
            }
            val tagIds = mutableSetOf<Long>()
            val tagNames = mutableSetOf<String>()
            for (t in payload.tags) {
                if (t.name.isBlank() || t.normalizedName.isBlank()) {
                    return BackupValidationResult.Invalid("Backup contains tag with empty name.")
                }
                if (!tagNames.add(t.normalizedName)) {
                    return BackupValidationResult.Invalid("Backup contains duplicate tag name: ${t.name}")
                }
                if (!tagIds.add(t.id)) {
                    return BackupValidationResult.Invalid("Backup contains duplicate tag id: ${t.id}")
                }
            }
            for (ref in payload.customerGroupRefs) {
                if (ref.customerId !in customerIds || ref.groupId !in groupIds) {
                    return BackupValidationResult.Invalid("Backup contains invalid customer-group reference.")
                }
            }
            for (ref in payload.customerTagRefs) {
                if (ref.customerId !in customerIds || ref.tagId !in tagIds) {
                    return BackupValidationResult.Invalid("Backup contains invalid customer-tag reference.")
                }
            }
            for (ep in payload.customerPhones) {
                if (ep.customerId !in customerIds) {
                    return BackupValidationResult.Invalid("Backup contains invalid customer extra phone reference.")
                }
                if (ep.normalizedPhone.isBlank() || !customerPhones.add(ep.normalizedPhone)) {
                    return BackupValidationResult.Invalid("Backup contains invalid or duplicate extra phone: ${ep.normalizedPhone}")
                }
            }
            for (es in payload.customerSubscriptions) {
                if (es.customerId !in customerIds) {
                    return BackupValidationResult.Invalid("Backup contains invalid customer extra subscription reference.")
                }
                if (es.subscriptionName.isBlank()) {
                    return BackupValidationResult.Invalid("Backup contains empty extra subscription.")
                }
            }
            BackupValidationResult.Valid(payload)
        } catch (e: Exception) {
            BackupValidationResult.Invalid(e.message ?: "Unable to parse backup file.")
        }
    }

    internal fun sha256Hex(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        val sb = StringBuilder(digest.size * 2)
        for (b in digest) {
            sb.append(String.format("%02x", b))
        }
        return sb.toString()
    }
}
