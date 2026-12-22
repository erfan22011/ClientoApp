package com.cliento.crm.data.local

import androidx.paging.PagingSource
import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.RawQuery
import androidx.room.Transaction
import androidx.room.Update
import androidx.sqlite.db.SupportSQLiteQuery
import kotlinx.coroutines.flow.Flow

@Dao
interface CustomerDao {

    @Transaction
    @RawQuery(
        observedEntities = [
            CustomerEntity::class,
            CustomerPhoneEntity::class,
            CustomerSubscriptionEntity::class,
            CustomerGroupCrossRef::class,
            CustomerTagCrossRef::class,
            GroupEntity::class,
            TagEntity::class
        ]
    )
    fun pagedCustomers(query: SupportSQLiteQuery): PagingSource<Int, CustomerWithRelations>

    @Transaction
    @RawQuery
    suspend fun queryCustomersList(query: SupportSQLiteQuery): List<CustomerWithRelations>

    @Transaction
    @Query("SELECT * FROM customers WHERE id = :id LIMIT 1")
    fun observeCustomerById(id: Long): Flow<CustomerWithRelations?>

    @Transaction
    @Query("SELECT * FROM customers WHERE id = :id LIMIT 1")
    suspend fun getCustomerById(id: Long): CustomerWithRelations?

    @Query("SELECT * FROM customers WHERE normalized_phone = :normalizedPhone LIMIT 1")
    suspend fun findByNormalizedPhone(normalizedPhone: String): CustomerEntity?

    @Query("SELECT * FROM customer_phones WHERE normalized_phone = :normalizedPhone LIMIT 1")
    suspend fun findExtraPhoneByNormalized(normalizedPhone: String): CustomerPhoneEntity?

    @Query("SELECT * FROM customer_phones ORDER BY id ASC")
    suspend fun getAllExtraPhones(): List<CustomerPhoneEntity>

    @Query("SELECT * FROM customer_subscriptions ORDER BY id ASC")
    suspend fun getAllExtraSubscriptions(): List<CustomerSubscriptionEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertExtraPhones(phones: List<CustomerPhoneEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExtraPhonesReplace(phones: List<CustomerPhoneEntity>)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertExtraSubscriptions(subscriptions: List<CustomerSubscriptionEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExtraSubscriptionsReplace(subscriptions: List<CustomerSubscriptionEntity>)

    @Query("DELETE FROM customer_phones WHERE customer_id = :customerId")
    suspend fun clearExtraPhonesForCustomer(customerId: Long)

    @Query("DELETE FROM customer_subscriptions WHERE customer_id = :customerId")
    suspend fun clearExtraSubscriptionsForCustomer(customerId: Long)

    @Query("DELETE FROM customer_phones")
    suspend fun deleteAllExtraPhones()

    @Query("DELETE FROM customer_subscriptions")
    suspend fun deleteAllExtraSubscriptions()

    @Query("SELECT * FROM customers ORDER BY id ASC")
    suspend fun getAllRaw(): List<CustomerEntity>

    @Transaction
    @Query("SELECT * FROM customers WHERE is_deleted = 0 ORDER BY created_at DESC")
    suspend fun getAllActiveWithRelations(): List<CustomerWithRelations>

    @Transaction
    @Query("SELECT * FROM customers WHERE is_deleted = 0 ORDER BY updated_at DESC")
    fun observeAllActiveWithRelations(): Flow<List<CustomerWithRelations>>

    @Transaction
    @Query("SELECT * FROM customers WHERE is_deleted = 0 AND has_debt = 1 ORDER BY updated_at DESC")
    fun observeDebtCustomers(): Flow<List<CustomerWithRelations>>

    @Transaction
    @Query("SELECT * FROM customers WHERE id IN (:ids)")
    suspend fun getByIdsWithRelations(ids: List<Long>): List<CustomerWithRelations>

    @Query(
        """
        SELECT DISTINCT name FROM (
            SELECT subscription_name AS name FROM customers WHERE is_deleted = 0 AND subscription_name != ''
            UNION
            SELECT cs.subscription_name AS name FROM customer_subscriptions cs
            INNER JOIN customers c ON c.id = cs.customer_id
            WHERE c.is_deleted = 0 AND cs.subscription_name != ''
        )
        ORDER BY name ASC
        """
    )
    fun observeSubscriptionNames(): Flow<List<String>>

    @Query(
        """
        SELECT * FROM customers c
        WHERE c.is_deleted = 0
          AND (
              c.normalized_subscription LIKE '%' || :normQuery || '%'
              OR c.normalized_name LIKE '%' || :normQuery || '%'
              OR c.normalized_phone LIKE '%' || :normQuery || '%'
              OR EXISTS (
                  SELECT 1 FROM customer_phones cp
                  WHERE cp.customer_id = c.id AND cp.normalized_phone LIKE '%' || :normQuery || '%'
              )
              OR EXISTS (
                  SELECT 1 FROM customer_subscriptions cs
                  WHERE cs.customer_id = c.id AND cs.normalized_subscription LIKE '%' || :normQuery || '%'
              )
          )
        ORDER BY
          CASE WHEN c.normalized_subscription = :normQuery THEN 0
               WHEN EXISTS (SELECT 1 FROM customer_subscriptions cs WHERE cs.customer_id = c.id AND cs.normalized_subscription = :normQuery) THEN 0
               WHEN c.normalized_subscription LIKE :normQuery || '%' THEN 1
               ELSE 2 END,
          c.updated_at DESC
        LIMIT 8
        """
    )
    suspend fun searchForSmsRecipient(normQuery: String): List<CustomerEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(customer: CustomerEntity): Long

    @Update
    suspend fun update(customer: CustomerEntity)

    @Query("UPDATE customers SET is_deleted = 1, deleted_at = :deletedAt, updated_at = :deletedAt WHERE id IN (:ids)")
    suspend fun softDeleteByIds(ids: List<Long>, deletedAt: Long)

    @Query("UPDATE customers SET is_deleted = 0, deleted_at = NULL, updated_at = :updatedAt WHERE id IN (:ids)")
    suspend fun restoreByIds(ids: List<Long>, updatedAt: Long)

    @Query("DELETE FROM customers WHERE id IN (:ids)")
    suspend fun permanentDeleteByIds(ids: List<Long>)

    @Query("UPDATE customers SET last_message_at = :timestamp, updated_at = :updatedAt WHERE id IN (:ids)")
    suspend fun updateLastMessageAt(ids: List<Long>, timestamp: Long, updatedAt: Long)

    @Query("DELETE FROM customers")
    suspend fun deleteAll()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllReplace(customers: List<CustomerEntity>)

    @Query(
        """
        SELECT
            COUNT(CASE WHEN is_deleted = 0 THEN 1 END) AS totalCustomers,
            (
                COALESCE(SUM(CASE WHEN is_deleted = 0 AND subscription_name != '' THEN (LENGTH(subscription_name) - LENGTH(REPLACE(subscription_name, '|', '')) + 1) ELSE 0 END), 0) +
                (
                    SELECT COALESCE(SUM(CASE WHEN cs.subscription_name != '' THEN (LENGTH(cs.subscription_name) - LENGTH(REPLACE(cs.subscription_name, '|', '')) + 1) ELSE 0 END), 0)
                    FROM customer_subscriptions cs
                    INNER JOIN customers c2 ON c2.id = cs.customer_id
                    WHERE c2.is_deleted = 0
                )
            ) AS totalSubscriptions,
            COUNT(CASE WHEN is_deleted = 0 AND purchase_status = 'PURCHASED' THEN 1 END) AS purchasedCount,
            COUNT(CASE WHEN is_deleted = 0 AND purchase_status = 'NOT_PURCHASED' THEN 1 END) AS notPurchasedCount,
            COUNT(CASE WHEN is_deleted = 0 AND has_debt = 1 THEN 1 END) AS debtCount,
            COALESCE(SUM(CASE WHEN is_deleted = 0 AND purchase_status = 'PURCHASED' THEN purchase_amount ELSE 0 END), 0) AS totalAmount,
            COUNT(CASE WHEN is_deleted = 0 AND last_message_at IS NULL THEN 1 END) AS noMessageCount,
            COUNT(CASE WHEN is_deleted = 1 THEN 1 END) AS deletedCount,
            COUNT(CASE WHEN is_deleted = 0 AND last_message_at IS NOT NULL AND last_message_at >= :recentSince THEN 1 END) AS recentActiveCount
        FROM customers
        """
    )
    fun observeDashboardStats(recentSince: Long): Flow<DashboardStats>

    @Query("UPDATE customers SET has_debt = :hasDebt, debt_amount = :debtAmount, debt_note = :debtNote, debt_subscriptions = :debtSubscriptions, updated_at = :updatedAt WHERE id = :id")
    suspend fun updateDebtStatus(
        id: Long,
        hasDebt: Boolean,
        debtAmount: Long,
        debtNote: String,
        debtSubscriptions: String,
        updatedAt: Long
    )
}

@Dao
interface GroupDao {
    @Query("SELECT * FROM customer_groups ORDER BY name ASC")
    fun observeAll(): Flow<List<GroupEntity>>

    @Query(
        """
        SELECT g.*,
               COUNT(CASE WHEN c.is_deleted = 0 THEN c.id END) AS customerCount
        FROM customer_groups g
        LEFT JOIN customer_group_cross_ref ref ON ref.group_id = g.id
        LEFT JOIN customers c ON c.id = ref.customer_id
        GROUP BY g.id
        ORDER BY g.name ASC
        """
    )
    fun observeGroupsWithCount(): Flow<List<GroupWithCount>>

    @Query("SELECT * FROM customer_groups ORDER BY id ASC")
    suspend fun getAllRaw(): List<GroupEntity>

    @Query("SELECT * FROM customer_groups WHERE id = :id LIMIT 1")
    suspend fun findById(id: Long): GroupEntity?

    @Query("SELECT * FROM customer_groups WHERE name = :name LIMIT 1")
    suspend fun findByName(name: String): GroupEntity?

    @Query("SELECT * FROM customer_group_cross_ref")
    suspend fun getAllCrossRefs(): List<CustomerGroupCrossRef>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(group: GroupEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllReplace(groups: List<GroupEntity>)

    @Update
    suspend fun update(group: GroupEntity)

    @Delete
    suspend fun delete(group: GroupEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun addCustomerToGroup(ref: CustomerGroupCrossRef)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun addRefs(refs: List<CustomerGroupCrossRef>)

    @Query("DELETE FROM customer_group_cross_ref WHERE customer_id IN (:customerIds) AND group_id = :groupId")
    suspend fun removeCustomersFromGroup(customerIds: List<Long>, groupId: Long)

    @Query("DELETE FROM customer_group_cross_ref WHERE customer_id = :customerId")
    suspend fun clearGroupsForCustomer(customerId: Long)

    @Query("DELETE FROM customer_group_cross_ref")
    suspend fun deleteAllCrossRefs()

    @Query("DELETE FROM customer_groups")
    suspend fun deleteAll()
}

@Dao
interface TagDao {
    @Query("SELECT * FROM tags ORDER BY name ASC")
    fun observeAll(): Flow<List<TagEntity>>

    @Query(
        """
        SELECT t.*,
               COUNT(CASE WHEN c.is_deleted = 0 THEN c.id END) AS customerCount
        FROM tags t
        LEFT JOIN customer_tag_cross_ref ref ON ref.tag_id = t.id
        LEFT JOIN customers c ON c.id = ref.customer_id
        GROUP BY t.id
        ORDER BY t.name ASC
        """
    )
    fun observeTagsWithCount(): Flow<List<TagWithCount>>

    @Query("SELECT * FROM tags ORDER BY id ASC")
    suspend fun getAllRaw(): List<TagEntity>

    @Query("SELECT * FROM tags WHERE id = :id LIMIT 1")
    suspend fun findById(id: Long): TagEntity?

    @Query("SELECT * FROM tags WHERE normalized_name = :normalizedName LIMIT 1")
    suspend fun findByNormalizedName(normalizedName: String): TagEntity?

    @Query("SELECT * FROM customer_tag_cross_ref")
    suspend fun getAllCrossRefs(): List<CustomerTagCrossRef>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(tag: TagEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllReplace(tags: List<TagEntity>)

    @Update
    suspend fun update(tag: TagEntity)

    @Delete
    suspend fun delete(tag: TagEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun addRefs(refs: List<CustomerTagCrossRef>)

    @Query("DELETE FROM customer_tag_cross_ref WHERE customer_id IN (:customerIds) AND tag_id = :tagId")
    suspend fun removeCustomersFromTag(customerIds: List<Long>, tagId: Long)

    @Query("DELETE FROM customer_tag_cross_ref WHERE customer_id = :customerId")
    suspend fun clearTagsForCustomer(customerId: Long)

    @Query("DELETE FROM customer_tag_cross_ref")
    suspend fun deleteAllCrossRefs()

    @Query("DELETE FROM tags")
    suspend fun deleteAll()
}

@Dao
interface SmsTemplateDao {
    @Query("SELECT * FROM sms_templates ORDER BY updated_at DESC")
    fun observeAll(): Flow<List<SmsTemplateEntity>>

    @Query("SELECT * FROM sms_templates WHERE id = :id LIMIT 1")
    suspend fun findById(id: Long): SmsTemplateEntity?

    @Query("SELECT * FROM sms_templates ORDER BY id ASC")
    suspend fun getAllRaw(): List<SmsTemplateEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(template: SmsTemplateEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllReplace(templates: List<SmsTemplateEntity>)

    @Update
    suspend fun update(template: SmsTemplateEntity)

    @Delete
    suspend fun delete(template: SmsTemplateEntity)

    @Query("DELETE FROM sms_templates")
    suspend fun deleteAll()
}

@Dao
interface OperationLogDao {
    @Query("SELECT * FROM operation_logs ORDER BY timestamp DESC, id DESC LIMIT :limit")
    fun observeRecent(limit: Int): Flow<List<OperationLogEntity>>

    @Query(
        """
        SELECT * FROM operation_logs
        WHERE (:query = '' OR title LIKE '%' || :query || '%' OR details LIKE '%' || :query || '%')
          AND (:type IS NULL OR type = :type)
        ORDER BY timestamp DESC, id DESC
        LIMIT 500
        """
    )
    fun observeFiltered(query: String, type: String?): Flow<List<OperationLogEntity>>

    @Query("SELECT * FROM operation_logs ORDER BY timestamp DESC")
    suspend fun getAllRaw(): List<OperationLogEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(log: OperationLogEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllReplace(logs: List<OperationLogEntity>)

    @Query("DELETE FROM operation_logs")
    suspend fun deleteAll()
}

@Dao
interface BankCardDao {
    @Query("SELECT * FROM bank_cards ORDER BY is_default DESC, created_at DESC")
    fun observeAll(): Flow<List<BankCardEntity>>

    @Query("SELECT * FROM bank_cards ORDER BY id ASC")
    suspend fun getAllRaw(): List<BankCardEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(card: BankCardEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllReplace(cards: List<BankCardEntity>)

    @Update
    suspend fun update(card: BankCardEntity)

    @Delete
    suspend fun delete(card: BankCardEntity)

    @Query("UPDATE bank_cards SET is_default = 0")
    suspend fun clearDefaults()

    @Query("UPDATE bank_cards SET is_default = 1 WHERE id = :id")
    suspend fun markDefault(id: Long)

    @Query("DELETE FROM bank_cards")
    suspend fun deleteAll()
}

@Dao
interface InvoiceDao {
    @Query("SELECT * FROM invoices ORDER BY created_at DESC, id DESC")
    fun observeAll(): Flow<List<InvoiceEntity>>

    @Query("SELECT * FROM invoices ORDER BY id ASC")
    suspend fun getAllRaw(): List<InvoiceEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(invoice: InvoiceEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllReplace(invoices: List<InvoiceEntity>)

    @Delete
    suspend fun delete(invoice: InvoiceEntity)

    @Query("DELETE FROM invoices")
    suspend fun deleteAll()
}
