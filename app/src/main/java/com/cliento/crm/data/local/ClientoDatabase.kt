package com.cliento.crm.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        CustomerEntity::class,
        CustomerPhoneEntity::class,
        CustomerSubscriptionEntity::class,
        GroupEntity::class,
        CustomerGroupCrossRef::class,
        TagEntity::class,
        CustomerTagCrossRef::class,
        SmsTemplateEntity::class,
        OperationLogEntity::class,
        BankCardEntity::class,
        InvoiceEntity::class
    ],
    version = 5,
    exportSchema = true
)
@TypeConverters(Converters::class)
abstract class ClientoDatabase : RoomDatabase() {
    abstract fun customerDao(): CustomerDao
    abstract fun groupDao(): GroupDao
    abstract fun tagDao(): TagDao
    abstract fun smsTemplateDao(): SmsTemplateDao
    abstract fun operationLogDao(): OperationLogDao
    abstract fun bankCardDao(): BankCardDao
    abstract fun invoiceDao(): InvoiceDao

    companion object {
        const val DATABASE_NAME = "cliento.db"

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `customer_phones` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `customer_id` INTEGER NOT NULL,
                        `phone_number` TEXT NOT NULL,
                        `normalized_phone` TEXT NOT NULL,
                        FOREIGN KEY(`customer_id`) REFERENCES `customers`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_customer_phones_customer_id` ON `customer_phones` (`customer_id`)")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_customer_phones_normalized_phone` ON `customer_phones` (`normalized_phone`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `customer_subscriptions` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `customer_id` INTEGER NOT NULL,
                        `subscription_name` TEXT NOT NULL,
                        `normalized_subscription` TEXT NOT NULL,
                        FOREIGN KEY(`customer_id`) REFERENCES `customers`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_customer_subscriptions_customer_id` ON `customer_subscriptions` (`customer_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_customer_subscriptions_normalized_subscription` ON `customer_subscriptions` (`normalized_subscription`)")
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `customers` ADD COLUMN `has_debt` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `customers` ADD COLUMN `debt_amount` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `customers` ADD COLUMN `debt_note` TEXT NOT NULL DEFAULT ''")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_customers_has_debt` ON `customers` (`has_debt`)")
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `customers` ADD COLUMN `debt_subscriptions` TEXT NOT NULL DEFAULT ''")
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `bank_cards` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `card_number` TEXT NOT NULL,
                        `holder_name` TEXT NOT NULL DEFAULT '',
                        `bank_name` TEXT NOT NULL DEFAULT '',
                        `is_default` INTEGER NOT NULL DEFAULT 0,
                        `created_at` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `invoices` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `invoice_number` TEXT NOT NULL,
                        `customer_name` TEXT NOT NULL,
                        `description` TEXT NOT NULL DEFAULT '',
                        `amount` INTEGER NOT NULL DEFAULT 0,
                        `currency_label` TEXT NOT NULL DEFAULT 'تومان',
                        `card_number` TEXT NOT NULL,
                        `card_holder` TEXT NOT NULL DEFAULT '',
                        `bank_name` TEXT NOT NULL DEFAULT '',
                        `theme_index` INTEGER NOT NULL DEFAULT 0,
                        `created_at` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_invoices_created_at` ON `invoices` (`created_at`)")
            }
        }

        @Volatile
        private var instance: ClientoDatabase? = null

        fun getInstance(context: Context): ClientoDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    ClientoDatabase::class.java,
                    DATABASE_NAME
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)
                    // Never use fallbackToDestructiveMigration() to protect user data.
                    .build()
                    .also { instance = it }
            }
        }
    }
}
