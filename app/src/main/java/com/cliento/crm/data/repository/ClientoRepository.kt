package com.cliento.crm.data.repository

import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import androidx.room.withTransaction
import com.cliento.crm.core.util.DateUtils
import com.cliento.crm.core.util.DigitUtils
import com.cliento.crm.core.util.PhoneNormalizer
import com.cliento.crm.data.io.BackupCodec
import com.cliento.crm.data.io.BackupPayload
import com.cliento.crm.data.io.BackupValidationResult
import com.cliento.crm.data.io.CustomerExcelMapper
import com.cliento.crm.data.io.DuplicateImportStrategy
import com.cliento.crm.data.io.ImportPreview
import com.cliento.crm.data.io.ImportSummary
import com.cliento.crm.data.io.XlsxCodec
import com.cliento.crm.data.local.BankCardEntity
import com.cliento.crm.data.local.ClientoDatabase
import com.cliento.crm.data.local.CustomerEntity
import com.cliento.crm.data.local.CustomerFilter
import com.cliento.crm.data.local.CustomerGroupCrossRef
import com.cliento.crm.data.local.CustomerPhoneEntity
import com.cliento.crm.data.local.CustomerQueryBuilder
import com.cliento.crm.data.local.CustomerSubscriptionEntity
import com.cliento.crm.data.local.CustomerTagCrossRef
import com.cliento.crm.data.local.CustomerWithRelations
import com.cliento.crm.data.local.DashboardStats
import com.cliento.crm.data.local.GroupEntity
import com.cliento.crm.data.local.GroupWithCount
import com.cliento.crm.data.local.InvoiceEntity
import com.cliento.crm.data.local.OperationLogEntity
import com.cliento.crm.data.local.OperationType
import com.cliento.crm.data.local.PurchaseStatus
import com.cliento.crm.data.local.SmsTemplateEntity
import com.cliento.crm.data.local.TagEntity
import com.cliento.crm.data.local.TagWithCount
import com.cliento.crm.data.preferences.PreferencesRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import java.io.InputStream
import java.io.OutputStream

class ClientoRepository(
    private val db: ClientoDatabase,
    private val prefs: PreferencesRepository
) {
    private val customerDao = db.customerDao()
    private val groupDao = db.groupDao()
    private val tagDao = db.tagDao()
    private val templateDao = db.smsTemplateDao()
    private val logDao = db.operationLogDao()
    private val bankCardDao = db.bankCardDao()
    private val invoiceDao = db.invoiceDao()

    fun pagedCustomers(filter: CustomerFilter): Flow<PagingData<CustomerWithRelations>> {
        val query = CustomerQueryBuilder.build(filter)
        return Pager(
            config = PagingConfig(
                pageSize = 30,
                prefetchDistance = 10,
                enablePlaceholders = false
            ),
            pagingSourceFactory = { customerDao.pagedCustomers(query) }
        ).flow
    }

    suspend fun getCustomersByFilter(filter: CustomerFilter): List<CustomerWithRelations> {
        return customerDao.queryCustomersList(CustomerQueryBuilder.build(filter))
    }

    suspend fun getCustomersByIds(ids: Collection<Long>): List<CustomerWithRelations> {
        if (ids.isEmpty()) return emptyList()
        return customerDao.getByIdsWithRelations(ids.toList())
    }

    fun observeCustomer(id: Long): Flow<CustomerWithRelations?> = customerDao.observeCustomerById(id)

    suspend fun getCustomer(id: Long): CustomerWithRelations? = customerDao.getCustomerById(id)

    suspend fun isPhoneTaken(rawPhone: String, excludeCustomerId: Long? = null): Boolean {
        val normalized = PhoneNormalizer.normalize(rawPhone)
        if (normalized.isEmpty()) return false
        val existingPrimary = customerDao.findByNormalizedPhone(normalized)
        if (existingPrimary != null && existingPrimary.id != excludeCustomerId) return true
        val existingExtra = customerDao.findExtraPhoneByNormalized(normalized)
        if (existingExtra != null && existingExtra.customerId != excludeCustomerId) return true
        return false
    }

    fun observeDashboardStats(): Flow<DashboardStats> {
        val thirtyDaysAgo = System.currentTimeMillis() - 30L * 24L * 60L * 60L * 1000L
        return customerDao.observeDashboardStats(thirtyDaysAgo)
    }

    fun observeSubscriptionNames(): Flow<List<String>> = customerDao.observeSubscriptionNames()

    fun observeAllActiveCustomers(): Flow<List<CustomerWithRelations>> = customerDao.observeAllActiveWithRelations()

    fun observeDebtCustomers(): Flow<List<CustomerWithRelations>> = customerDao.observeDebtCustomers()

    fun observeGroupsWithCount(): Flow<List<GroupWithCount>> = groupDao.observeGroupsWithCount()

    fun observeTagsWithCount(): Flow<List<TagWithCount>> = tagDao.observeTagsWithCount()

    fun observeSmsTemplates(): Flow<List<SmsTemplateEntity>> = templateDao.observeAll()

    fun observeRecentLogs(limit: Int = 10): Flow<List<OperationLogEntity>> = logDao.observeRecent(limit)

    fun observeLogs(query: String, type: OperationType?): Flow<List<OperationLogEntity>> {
        return logDao.observeFiltered(query.trim(), type?.name)
    }

    suspend fun searchCustomersForSms(rawQuery: String): List<CustomerEntity> {
        val norm = DigitUtils.normalizeForSearch(rawQuery)
        if (norm.isEmpty()) return emptyList()
        return customerDao.searchForSmsRecipient(norm)
    }

    suspend fun saveCustomer(
        id: Long? = null,
        fullName: String,
        phoneNumber: String,
        subscriptionName: String,
        purchaseStatus: PurchaseStatus,
        purchaseAmount: Long,
        notes: String,
        lastMessageAt: Long?,
        groupIds: Set<Long>,
        tagIds: Set<Long>,
        extraPhones: List<String> = emptyList(),
        extraSubscriptions: List<String> = emptyList(),
        hasDebt: Boolean = false,
        debtAmount: Long = 0L,
        debtNote: String = "",
        debtSubscriptions: String? = null
    ): Result<Long> = runCatching {
        val now = System.currentTimeMillis()
        val trimmedName = fullName.trim()
        val trimmedSub = subscriptionName.trim()
        val normalizedPhone = PhoneNormalizer.normalize(phoneNumber)
        require(trimmedSub.isNotEmpty()) { "Subscription name is required" }
        require(PhoneNormalizer.isValid(phoneNumber)) { "Invalid phone number" }

        val cleanExtraPhones = extraPhones
            .map { PhoneNormalizer.normalize(it) }
            .filter { it.isNotEmpty() }
            .distinct()
        cleanExtraPhones.forEach { ep ->
            if (!PhoneNormalizer.isValid(ep)) throw IllegalArgumentException("INVALID_EXTRA_PHONE")
        }

        val allNormalizedPhones = listOf(normalizedPhone) + cleanExtraPhones
        if (allNormalizedPhones.toSet().size != allNormalizedPhones.size) {
            throw IllegalStateException("DUPLICATE_PHONE")
        }
        for (p in allNormalizedPhones) {
            if (isPhoneTaken(p, excludeCustomerId = id)) {
                throw IllegalStateException("DUPLICATE_PHONE")
            }
        }

        val primarySubNorm = DigitUtils.normalizeForSearch(trimmedSub)
        val cleanExtraSubs = extraSubscriptions
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinctBy { DigitUtils.normalizeForSearch(it) }
            .filter { DigitUtils.normalizeForSearch(it) != primarySubNorm }

        val displayTitle = trimmedName.ifEmpty { trimmedSub }
        val trimmedNotes = notes.trim()

        db.withTransaction {
            val savedId = if (id == null || id == 0L) {
                val entity = CustomerEntity(
                    fullName = trimmedName,
                    normalizedName = DigitUtils.normalizeForSearch(trimmedName),
                    phoneNumber = normalizedPhone,
                    normalizedPhone = normalizedPhone,
                    subscriptionName = trimmedSub,
                    normalizedSubscription = DigitUtils.normalizeForSearch(trimmedSub),
                    purchaseStatus = purchaseStatus,
                    purchaseAmount = purchaseAmount.coerceAtLeast(0L),
                    notes = trimmedNotes,
                    normalizedNotes = DigitUtils.normalizeForSearch(trimmedNotes),
                    lastMessageAt = lastMessageAt,
                    createdAt = now,
                    updatedAt = now,
                    hasDebt = hasDebt,
                    debtAmount = if (hasDebt) debtAmount.coerceAtLeast(0L) else 0L,
                    debtNote = if (hasDebt) debtNote.trim() else "",
                    debtSubscriptions = if (hasDebt) debtSubscriptions.orEmpty().trim() else ""
                )
                val newId = customerDao.insert(entity)
                logDao.insert(
                    OperationLogEntity(
                        type = OperationType.CUSTOMER_CREATED,
                        title = displayTitle,
                        details = normalizedPhone,
                        entityType = "customer",
                        entityId = newId,
                        timestamp = now
                    )
                )
                newId
            } else {
                val current = customerDao.getCustomerById(id)?.customer
                    ?: throw IllegalStateException("Customer not found")
                val updated = current.copy(
                    fullName = trimmedName,
                    normalizedName = DigitUtils.normalizeForSearch(trimmedName),
                    phoneNumber = normalizedPhone,
                    normalizedPhone = normalizedPhone,
                    subscriptionName = trimmedSub,
                    normalizedSubscription = DigitUtils.normalizeForSearch(trimmedSub),
                    purchaseStatus = purchaseStatus,
                    purchaseAmount = purchaseAmount.coerceAtLeast(0L),
                    notes = trimmedNotes,
                    normalizedNotes = DigitUtils.normalizeForSearch(trimmedNotes),
                    lastMessageAt = lastMessageAt,
                    updatedAt = now,
                    hasDebt = hasDebt,
                    debtAmount = if (hasDebt) debtAmount.coerceAtLeast(0L) else 0L,
                    debtNote = if (hasDebt) debtNote.trim() else "",
                    debtSubscriptions = if (hasDebt) (debtSubscriptions ?: current.debtSubscriptions).trim() else ""
                )
                customerDao.update(updated)
                logDao.insert(
                    OperationLogEntity(
                        type = OperationType.CUSTOMER_UPDATED,
                        title = displayTitle,
                        details = normalizedPhone,
                        entityType = "customer",
                        entityId = id,
                        timestamp = now
                    )
                )
                id
            }

            groupDao.clearGroupsForCustomer(savedId)
            if (groupIds.isNotEmpty()) {
                groupDao.addRefs(groupIds.map { CustomerGroupCrossRef(savedId, it) })
            }

            tagDao.clearTagsForCustomer(savedId)
            if (tagIds.isNotEmpty()) {
                tagDao.addRefs(tagIds.map { CustomerTagCrossRef(savedId, it) })
            }

            customerDao.clearExtraPhonesForCustomer(savedId)
            if (cleanExtraPhones.isNotEmpty()) {
                customerDao.insertExtraPhones(
                    cleanExtraPhones.map { ep ->
                        CustomerPhoneEntity(
                            customerId = savedId,
                            phoneNumber = ep,
                            normalizedPhone = ep
                        )
                    }
                )
            }

            customerDao.clearExtraSubscriptionsForCustomer(savedId)
            if (cleanExtraSubs.isNotEmpty()) {
                customerDao.insertExtraSubscriptions(
                    cleanExtraSubs.map { es ->
                        CustomerSubscriptionEntity(
                            customerId = savedId,
                            subscriptionName = es,
                            normalizedSubscription = DigitUtils.normalizeForSearch(es)
                        )
                    }
                )
            }

            savedId
        }
    }

    suspend fun softDeleteCustomers(ids: Collection<Long>) {
        if (ids.isEmpty()) return
        val now = System.currentTimeMillis()
        db.withTransaction {
            customerDao.softDeleteByIds(ids.toList(), now)
            logDao.insert(
                OperationLogEntity(
                    type = OperationType.CUSTOMER_DELETED,
                    title = "${ids.size}",
                    details = "Soft deleted ${ids.size} customer(s)",
                    entityType = "customer",
                    timestamp = now
                )
            )
        }
    }

    suspend fun restoreCustomers(ids: Collection<Long>) {
        if (ids.isEmpty()) return
        val now = System.currentTimeMillis()
        db.withTransaction {
            customerDao.restoreByIds(ids.toList(), now)
            logDao.insert(
                OperationLogEntity(
                    type = OperationType.CUSTOMER_RESTORED,
                    title = "${ids.size}",
                    details = "Restored ${ids.size} customer(s)",
                    entityType = "customer",
                    timestamp = now
                )
            )
        }
    }

    suspend fun permanentDeleteCustomers(ids: Collection<Long>) {
        if (ids.isEmpty()) return
        val now = System.currentTimeMillis()
        db.withTransaction {
            customerDao.permanentDeleteByIds(ids.toList())
            logDao.insert(
                OperationLogEntity(
                    type = OperationType.CUSTOMER_PERMANENT_DELETED,
                    title = "${ids.size}",
                    details = "Permanently deleted ${ids.size} customer(s)",
                    entityType = "customer",
                    timestamp = now
                )
            )
        }
    }

    suspend fun setCustomerDebt(
        customerId: Long,
        debtAmount: Long,
        debtNote: String,
        debtSubscriptions: List<String>
    ) {
        val now = System.currentTimeMillis()
        val encodedSubs = debtSubscriptions
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .joinToString(" | ")
        db.withTransaction {
            customerDao.updateDebtStatus(
                id = customerId,
                hasDebt = true,
                debtAmount = debtAmount.coerceAtLeast(0L),
                debtNote = debtNote.trim(),
                debtSubscriptions = encodedSubs,
                updatedAt = now
            )
            logDao.insert(
                OperationLogEntity(
                    type = OperationType.CUSTOMER_UPDATED,
                    title = "#$customerId",
                    details = "Debt recorded: ${debtAmount.coerceAtLeast(0L)} ($encodedSubs)",
                    entityType = "customer",
                    entityId = customerId,
                    timestamp = now
                )
            )
        }
    }

    suspend fun clearCustomerDebt(customerId: Long) {
        val now = System.currentTimeMillis()
        db.withTransaction {
            customerDao.updateDebtStatus(
                id = customerId,
                hasDebt = false,
                debtAmount = 0L,
                debtNote = "",
                debtSubscriptions = "",
                updatedAt = now
            )
            logDao.insert(
                OperationLogEntity(
                    type = OperationType.CUSTOMER_UPDATED,
                    title = "#$customerId",
                    details = "Debt settled / marked paid",
                    entityType = "customer",
                    entityId = customerId,
                    timestamp = now
                )
            )
        }
    }

    suspend fun recordSmsPrepared(customerCount: Int, details: String) {
        logDao.insert(
            OperationLogEntity(
                type = OperationType.SMS_PREPARED,
                title = "$customerCount",
                details = details,
                entityType = "sms",
                timestamp = System.currentTimeMillis()
            )
        )
    }

    suspend fun confirmManualSmsSent(customerIds: Collection<Long>, previewText: String) {
        if (customerIds.isEmpty()) return
        val now = System.currentTimeMillis()
        db.withTransaction {
            customerDao.updateLastMessageAt(customerIds.toList(), now, now)
            logDao.insert(
                OperationLogEntity(
                    type = OperationType.SMS_CONFIRMED,
                    title = "${customerIds.size}",
                    details = previewText.take(160),
                    entityType = "sms",
                    timestamp = now
                )
            )
        }
    }

    // ---- Groups ----

    suspend fun saveGroup(id: Long? = null, name: String, description: String, colorHex: String): Result<Long> = runCatching {
        val trimmed = name.trim()
        require(trimmed.isNotEmpty()) { "Group name required" }
        val existing = groupDao.findByName(trimmed)
        if (existing != null && existing.id != id) throw IllegalStateException("DUPLICATE_GROUP")
        val now = System.currentTimeMillis()
        db.withTransaction {
            if (id == null || id == 0L) {
                val newId = groupDao.insert(
                    GroupEntity(
                        name = trimmed,
                        description = description.trim(),
                        colorHex = colorHex,
                        createdAt = now
                    )
                )
                logDao.insert(
                    OperationLogEntity(
                        type = OperationType.GROUP_CREATED,
                        title = trimmed,
                        entityType = "group",
                        entityId = newId,
                        timestamp = now
                    )
                )
                newId
            } else {
                val previous = groupDao.findById(id)
                groupDao.update(
                    GroupEntity(
                        id = id,
                        name = trimmed,
                        description = description.trim(),
                        colorHex = colorHex,
                        createdAt = previous?.createdAt ?: now
                    )
                )
                logDao.insert(
                    OperationLogEntity(
                        type = OperationType.GROUP_UPDATED,
                        title = trimmed,
                        entityType = "group",
                        entityId = id,
                        timestamp = now
                    )
                )
                id
            }
        }
    }

    suspend fun deleteGroup(group: GroupEntity) {
        val now = System.currentTimeMillis()
        db.withTransaction {
            groupDao.delete(group)
            logDao.insert(
                OperationLogEntity(
                    type = OperationType.GROUP_DELETED,
                    title = group.name,
                    entityType = "group",
                    entityId = group.id,
                    timestamp = now
                )
            )
        }
    }

    suspend fun bulkAddCustomersToGroup(customerIds: Collection<Long>, groupId: Long) {
        if (customerIds.isEmpty()) return
        val now = System.currentTimeMillis()
        db.withTransaction {
            groupDao.addRefs(customerIds.map { CustomerGroupCrossRef(it, groupId) })
            logDao.insert(
                OperationLogEntity(
                    type = OperationType.GROUP_MEMBERSHIP_CHANGED,
                    title = "+${customerIds.size}",
                    details = "Added ${customerIds.size} customer(s) to group #$groupId",
                    entityType = "group",
                    entityId = groupId,
                    timestamp = now
                )
            )
        }
    }

    suspend fun bulkRemoveCustomersFromGroup(customerIds: Collection<Long>, groupId: Long) {
        if (customerIds.isEmpty()) return
        val now = System.currentTimeMillis()
        db.withTransaction {
            groupDao.removeCustomersFromGroup(customerIds.toList(), groupId)
            logDao.insert(
                OperationLogEntity(
                    type = OperationType.GROUP_MEMBERSHIP_CHANGED,
                    title = "-${customerIds.size}",
                    details = "Removed ${customerIds.size} customer(s) from group #$groupId",
                    entityType = "group",
                    entityId = groupId,
                    timestamp = now
                )
            )
        }
    }

    // ---- Tags ----

    suspend fun saveTag(id: Long? = null, name: String, colorHex: String): Result<Long> = runCatching {
        val trimmed = name.trim()
        require(trimmed.isNotEmpty()) { "Tag name required" }
        val normalized = DigitUtils.normalizeForSearch(trimmed)
        val existing = tagDao.findByNormalizedName(normalized)
        if (existing != null && existing.id != id) throw IllegalStateException("DUPLICATE_TAG")
        val now = System.currentTimeMillis()
        db.withTransaction {
            if (id == null || id == 0L) {
                val newId = tagDao.insert(
                    TagEntity(
                        name = trimmed,
                        normalizedName = normalized,
                        colorHex = colorHex,
                        createdAt = now
                    )
                )
                logDao.insert(
                    OperationLogEntity(
                        type = OperationType.TAG_CREATED,
                        title = trimmed,
                        entityType = "tag",
                        entityId = newId,
                        timestamp = now
                    )
                )
                newId
            } else {
                val previous = tagDao.findById(id)
                tagDao.update(
                    TagEntity(
                        id = id,
                        name = trimmed,
                        normalizedName = normalized,
                        colorHex = colorHex,
                        createdAt = previous?.createdAt ?: now
                    )
                )
                logDao.insert(
                    OperationLogEntity(
                        type = OperationType.TAG_UPDATED,
                        title = trimmed,
                        entityType = "tag",
                        entityId = id,
                        timestamp = now
                    )
                )
                id
            }
        }
    }

    suspend fun deleteTag(tag: TagEntity) {
        val now = System.currentTimeMillis()
        db.withTransaction {
            tagDao.delete(tag)
            logDao.insert(
                OperationLogEntity(
                    type = OperationType.TAG_DELETED,
                    title = tag.name,
                    entityType = "tag",
                    entityId = tag.id,
                    timestamp = now
                )
            )
        }
    }

    suspend fun bulkAddTagToCustomers(customerIds: Collection<Long>, tagId: Long) {
        if (customerIds.isEmpty()) return
        val now = System.currentTimeMillis()
        db.withTransaction {
            tagDao.addRefs(customerIds.map { CustomerTagCrossRef(it, tagId) })
            logDao.insert(
                OperationLogEntity(
                    type = OperationType.TAG_ASSIGNMENT_CHANGED,
                    title = "+${customerIds.size}",
                    details = "Added tag #$tagId to ${customerIds.size} customer(s)",
                    entityType = "tag",
                    entityId = tagId,
                    timestamp = now
                )
            )
        }
    }

    suspend fun bulkRemoveTagFromCustomers(customerIds: Collection<Long>, tagId: Long) {
        if (customerIds.isEmpty()) return
        val now = System.currentTimeMillis()
        db.withTransaction {
            tagDao.removeCustomersFromTag(customerIds.toList(), tagId)
            logDao.insert(
                OperationLogEntity(
                    type = OperationType.TAG_ASSIGNMENT_CHANGED,
                    title = "-${customerIds.size}",
                    details = "Removed tag #$tagId from ${customerIds.size} customer(s)",
                    entityType = "tag",
                    entityId = tagId,
                    timestamp = now
                )
            )
        }
    }

    // ---- SMS Templates ----

    suspend fun saveSmsTemplate(id: Long? = null, title: String, body: String) {
        val now = System.currentTimeMillis()
        val trimmedTitle = title.trim()
        val trimmedBody = body.trim()
        if (trimmedTitle.isEmpty() || trimmedBody.isEmpty()) return
        if (id == null || id == 0L) {
            templateDao.insert(SmsTemplateEntity(title = trimmedTitle, body = trimmedBody, createdAt = now, updatedAt = now))
        } else {
            val previous = templateDao.findById(id)
            templateDao.update(
                SmsTemplateEntity(
                    id = id,
                    title = trimmedTitle,
                    body = trimmedBody,
                    createdAt = previous?.createdAt ?: now,
                    updatedAt = now
                )
            )
        }
    }

    suspend fun deleteSmsTemplate(template: SmsTemplateEntity) {
        templateDao.delete(template)
    }

    // ---- Excel Import / Export ----

    suspend fun previewExcelImport(inputStream: InputStream): Result<ImportPreview> = runCatching {
        val rows = XlsxCodec.read(inputStream)
        val existingPhones = buildSet {
            addAll(customerDao.getAllRaw().map { it.normalizedPhone })
            addAll(customerDao.getAllExtraPhones().map { it.normalizedPhone })
        }
        CustomerExcelMapper.parseRows(rows, existingPhones)
    }

    suspend fun applyExcelImport(
        preview: ImportPreview,
        strategy: DuplicateImportStrategy
    ): ImportSummary {
        var inserted = 0
        var updated = 0
        var skipped = 0
        val now = System.currentTimeMillis()

        db.withTransaction {
            val groupCache = groupDao.getAllRaw().associateBy { it.name }.toMutableMap()
            val tagCache = tagDao.getAllRaw().associateBy { it.normalizedName }.toMutableMap()

            suspend fun ensureGroupId(name: String): Long {
                val existing = groupCache[name]
                if (existing != null) return existing.id
                val entity = GroupEntity(name = name, createdAt = now)
                val id = groupDao.insert(entity)
                groupCache[name] = entity.copy(id = id)
                return id
            }

            suspend fun ensureTagId(name: String): Long {
                val norm = DigitUtils.normalizeForSearch(name)
                val existing = tagCache[norm]
                if (existing != null) return existing.id
                val entity = TagEntity(name = name, normalizedName = norm, createdAt = now)
                val id = tagDao.insert(entity)
                tagCache[norm] = entity.copy(id = id)
                return id
            }

            for (row in preview.validNewRows) {
                val entity = CustomerEntity(
                    fullName = row.fullName,
                    normalizedName = DigitUtils.normalizeForSearch(row.fullName),
                    phoneNumber = row.normalizedPhone,
                    normalizedPhone = row.normalizedPhone,
                    subscriptionName = row.subscriptionName,
                    normalizedSubscription = DigitUtils.normalizeForSearch(row.subscriptionName),
                    purchaseStatus = row.purchaseStatus,
                    purchaseAmount = row.purchaseAmount,
                    notes = row.notes,
                    normalizedNotes = DigitUtils.normalizeForSearch(row.notes),
                    lastMessageAt = row.lastMessageAt,
                    createdAt = now,
                    updatedAt = now,
                    hasDebt = row.hasDebt,
                    debtAmount = if (row.hasDebt) row.debtAmount.coerceAtLeast(0L) else 0L,
                    debtNote = if (row.hasDebt) row.debtNote.trim() else ""
                )
                val cid = customerDao.insert(entity)
                if (row.extraPhones.isNotEmpty()) {
                    customerDao.insertExtraPhonesReplace(
                        row.extraPhones.map { ep ->
                            CustomerPhoneEntity(
                                customerId = cid,
                                phoneNumber = ep,
                                normalizedPhone = ep
                            )
                        }
                    )
                }
                if (row.extraSubscriptions.isNotEmpty()) {
                    customerDao.insertExtraSubscriptionsReplace(
                        row.extraSubscriptions.map { es ->
                            CustomerSubscriptionEntity(
                                customerId = cid,
                                subscriptionName = es,
                                normalizedSubscription = DigitUtils.normalizeForSearch(es)
                            )
                        }
                    )
                }
                if (row.groupNames.isNotEmpty()) {
                    groupDao.addRefs(row.groupNames.map { CustomerGroupCrossRef(cid, ensureGroupId(it)) })
                }
                if (row.tagNames.isNotEmpty()) {
                    tagDao.addRefs(row.tagNames.map { CustomerTagCrossRef(cid, ensureTagId(it)) })
                }
                inserted++
            }

            for (row in preview.duplicateDbRows) {
                if (strategy == DuplicateImportStrategy.SKIP) {
                    skipped++
                    continue
                }
                val existing = customerDao.findByNormalizedPhone(row.normalizedPhone)
                    ?: row.extraPhones.firstNotNullOfOrNull { ep ->
                        customerDao.findByNormalizedPhone(ep)
                            ?: customerDao.findExtraPhoneByNormalized(ep)?.let {
                                customerDao.getCustomerById(it.customerId)?.customer
                            }
                    }
                    ?: customerDao.findExtraPhoneByNormalized(row.normalizedPhone)?.let {
                        customerDao.getCustomerById(it.customerId)?.customer
                    }
                if (existing == null) {
                    skipped++
                    continue
                }
                customerDao.update(
                    existing.copy(
                        fullName = row.fullName,
                        normalizedName = DigitUtils.normalizeForSearch(row.fullName),
                        subscriptionName = row.subscriptionName,
                        normalizedSubscription = DigitUtils.normalizeForSearch(row.subscriptionName),
                        purchaseStatus = row.purchaseStatus,
                        purchaseAmount = row.purchaseAmount,
                        notes = row.notes,
                        normalizedNotes = DigitUtils.normalizeForSearch(row.notes),
                        lastMessageAt = row.lastMessageAt ?: existing.lastMessageAt,
                        isDeleted = false,
                        deletedAt = null,
                        updatedAt = now,
                        hasDebt = if (row.hasDebt) true else existing.hasDebt,
                        debtAmount = if (row.hasDebt) row.debtAmount.coerceAtLeast(0L) else existing.debtAmount,
                        debtNote = if (row.hasDebt && row.debtNote.isNotBlank()) row.debtNote.trim() else existing.debtNote
                    )
                )
                if (row.extraPhones.isNotEmpty()) {
                    customerDao.clearExtraPhonesForCustomer(existing.id)
                    customerDao.insertExtraPhonesReplace(
                        row.extraPhones
                            .filter { it != existing.normalizedPhone }
                            .distinct()
                            .map { ep ->
                                CustomerPhoneEntity(
                                    customerId = existing.id,
                                    phoneNumber = ep,
                                    normalizedPhone = ep
                                )
                            }
                    )
                }
                if (row.extraSubscriptions.isNotEmpty()) {
                    customerDao.clearExtraSubscriptionsForCustomer(existing.id)
                    val primaryNorm = DigitUtils.normalizeForSearch(row.subscriptionName)
                    customerDao.insertExtraSubscriptionsReplace(
                        row.extraSubscriptions
                            .distinctBy { DigitUtils.normalizeForSearch(it) }
                            .filter { DigitUtils.normalizeForSearch(it) != primaryNorm }
                            .map { es ->
                                CustomerSubscriptionEntity(
                                    customerId = existing.id,
                                    subscriptionName = es,
                                    normalizedSubscription = DigitUtils.normalizeForSearch(es)
                                )
                            }
                    )
                }
                if (row.groupNames.isNotEmpty()) {
                    groupDao.addRefs(row.groupNames.map { CustomerGroupCrossRef(existing.id, ensureGroupId(it)) })
                }
                if (row.tagNames.isNotEmpty()) {
                    tagDao.addRefs(row.tagNames.map { CustomerTagCrossRef(existing.id, ensureTagId(it)) })
                }
                updated++
            }

            logDao.insert(
                OperationLogEntity(
                    type = OperationType.EXCEL_IMPORTED,
                    title = "+$inserted / ~$updated",
                    details = "Inserted: $inserted, Updated: $updated, Skipped: $skipped, Errors: ${preview.errorRows.size}",
                    entityType = "excel",
                    timestamp = now
                )
            )
        }

        return ImportSummary(
            insertedCount = inserted,
            updatedCount = updated,
            skippedCount = skipped,
            errorCount = preview.errorRows.size
        )
    }

    suspend fun exportCustomersToExcel(
        customers: List<CustomerWithRelations>,
        outputStream: OutputStream,
        isPersian: Boolean
    ): Result<Int> = runCatching {
        val headers = if (isPersian) CustomerExcelMapper.exportHeadersFa else CustomerExcelMapper.exportHeadersEn
        val rows = customers.map { item ->
            val c = item.customer
            val statusText = when (c.purchaseStatus) {
                PurchaseStatus.PURCHASED -> if (isPersian) "خریداری شده" else "Purchased"
                PurchaseStatus.NOT_PURCHASED -> if (isPersian) "خریداری نشده" else "Not Purchased"
            }
            val debtStatusText = if (c.hasDebt) {
                if (isPersian) "پرداخت نشده (بدهی)" else "Unpaid (Debt)"
            } else {
                if (isPersian) "تسویه شده" else "Paid"
            }
            listOf(
                c.fullName,
                item.allPhones.joinToString(" | "),
                item.allSubscriptions.joinToString(" | "),
                statusText,
                c.purchaseAmount.toString(),
                item.groups.joinToString("، ") { it.name },
                item.tags.joinToString("، ") { it.name },
                c.notes,
                DateUtils.formatExportDate(c.lastMessageAt),
                debtStatusText,
                c.debtAmount.toString(),
                c.debtNote
            )
        }
        XlsxCodec.write(
            outputStream = outputStream,
            headers = headers,
            rows = rows,
            sheetName = if (isPersian) "مشتریان" else "Customers",
            rightToLeft = isPersian,
            titleBanner = if (isPersian) "خروجی برنامه Cliento | کلاینتو" else "Cliento | کلاینتو Export"
        )
        logDao.insert(
            OperationLogEntity(
                type = OperationType.EXCEL_EXPORTED,
                title = "${customers.size}",
                details = "Exported ${customers.size} customer(s) to Excel",
                entityType = "excel",
                timestamp = System.currentTimeMillis()
            )
        )
        customers.size
    }

    // ---- Bank Cards & Invoices ----

    fun observeBankCards(): Flow<List<BankCardEntity>> = bankCardDao.observeAll()

    suspend fun saveBankCard(
        id: Long? = null,
        cardNumber: String,
        holderName: String,
        bankName: String,
        isDefault: Boolean
    ): Result<Long> = runCatching {
        val cleanDigits = DigitUtils.toAsciiDigits(cardNumber).filter { it.isDigit() }
        require(cleanDigits.length in 12..19) { "INVALID_CARD_NUMBER" }
        db.withTransaction {
            val shouldBeDefault = isDefault || bankCardDao.getAllRaw().isEmpty()
            if (shouldBeDefault) bankCardDao.clearDefaults()
            if (id == null || id == 0L) {
                bankCardDao.insert(
                    BankCardEntity(
                        cardNumber = cleanDigits,
                        holderName = holderName.trim(),
                        bankName = bankName.trim(),
                        isDefault = shouldBeDefault,
                        createdAt = System.currentTimeMillis()
                    )
                )
            } else {
                bankCardDao.update(
                    BankCardEntity(
                        id = id,
                        cardNumber = cleanDigits,
                        holderName = holderName.trim(),
                        bankName = bankName.trim(),
                        isDefault = shouldBeDefault
                    )
                )
                id
            }
        }
    }

    suspend fun setDefaultBankCard(cardId: Long) {
        db.withTransaction {
            bankCardDao.clearDefaults()
            bankCardDao.markDefault(cardId)
        }
    }

    suspend fun deleteBankCard(card: BankCardEntity) {
        db.withTransaction {
            bankCardDao.delete(card)
        }
    }

    fun observeInvoices(): Flow<List<InvoiceEntity>> = invoiceDao.observeAll()

    suspend fun saveInvoice(invoice: InvoiceEntity): Long {
        return db.withTransaction {
            val newId = invoiceDao.insert(invoice)
            logDao.insert(
                OperationLogEntity(
                    type = OperationType.CUSTOMER_UPDATED,
                    title = invoice.invoiceNumber,
                    details = "Invoice created for ${invoice.customerName} (${invoice.amount})",
                    entityType = "invoice",
                    entityId = newId,
                    timestamp = System.currentTimeMillis()
                )
            )
            newId
        }
    }

    suspend fun deleteInvoice(invoice: InvoiceEntity) {
        invoiceDao.delete(invoice)
    }

    // ---- Backup & Restore ----

    suspend fun createBackupJson(): String {
        val currentPrefs = prefs.preferences.first()
        val payload = BackupPayload(
            exportedAt = System.currentTimeMillis(),
            customers = customerDao.getAllRaw(),
            customerPhones = customerDao.getAllExtraPhones(),
            customerSubscriptions = customerDao.getAllExtraSubscriptions(),
            groups = groupDao.getAllRaw(),
            customerGroupRefs = groupDao.getAllCrossRefs(),
            tags = tagDao.getAllRaw(),
            customerTagRefs = tagDao.getAllCrossRefs(),
            smsTemplates = templateDao.getAllRaw(),
            operationLogs = logDao.getAllRaw(),
            preferences = currentPrefs,
            bankCards = bankCardDao.getAllRaw(),
            invoices = invoiceDao.getAllRaw()
        )
        val encoded = BackupCodec.encode(payload)
        logDao.insert(
            OperationLogEntity(
                type = OperationType.BACKUP_CREATED,
                title = "${payload.customers.size}",
                details = "Backup created (${payload.customers.size} customers, ${payload.groups.size} groups, ${payload.tags.size} tags, ${payload.bankCards.size} cards, ${payload.invoices.size} invoices)",
                entityType = "backup",
                timestamp = System.currentTimeMillis()
            )
        )
        return encoded
    }

    fun validateBackupJson(rawJson: String): BackupValidationResult {
        return BackupCodec.decodeAndValidate(rawJson)
    }

    suspend fun restoreBackup(payload: BackupPayload) {
        val now = System.currentTimeMillis()
        db.withTransaction {
            groupDao.deleteAllCrossRefs()
            tagDao.deleteAllCrossRefs()
            customerDao.deleteAllExtraPhones()
            customerDao.deleteAllExtraSubscriptions()
            customerDao.deleteAll()
            groupDao.deleteAll()
            tagDao.deleteAll()
            templateDao.deleteAll()
            logDao.deleteAll()
            bankCardDao.deleteAll()
            invoiceDao.deleteAll()

            if (payload.customers.isNotEmpty()) customerDao.insertAllReplace(payload.customers)
            if (payload.customerPhones.isNotEmpty()) customerDao.insertExtraPhonesReplace(payload.customerPhones)
            if (payload.customerSubscriptions.isNotEmpty()) customerDao.insertExtraSubscriptionsReplace(payload.customerSubscriptions)
            if (payload.groups.isNotEmpty()) groupDao.insertAllReplace(payload.groups)
            if (payload.tags.isNotEmpty()) tagDao.insertAllReplace(payload.tags)
            if (payload.customerGroupRefs.isNotEmpty()) groupDao.addRefs(payload.customerGroupRefs)
            if (payload.customerTagRefs.isNotEmpty()) tagDao.addRefs(payload.customerTagRefs)
            if (payload.smsTemplates.isNotEmpty()) templateDao.insertAllReplace(payload.smsTemplates)
            if (payload.operationLogs.isNotEmpty()) logDao.insertAllReplace(payload.operationLogs)
            if (payload.bankCards.isNotEmpty()) bankCardDao.insertAllReplace(payload.bankCards)
            if (payload.invoices.isNotEmpty()) invoiceDao.insertAllReplace(payload.invoices)

            logDao.insert(
                OperationLogEntity(
                    type = OperationType.BACKUP_RESTORED,
                    title = "${payload.customers.size}",
                    details = "Restored backup (${payload.customers.size} customers, ${payload.groups.size} groups, ${payload.tags.size} tags, ${payload.bankCards.size} cards, ${payload.invoices.size} invoices)",
                    entityType = "backup",
                    timestamp = now
                )
            )
        }
        prefs.replaceAll(payload.preferences)
    }
}
