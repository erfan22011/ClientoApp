package com.cliento.crm.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

@Database(
    entities = [
        CustomerEntity::class,
        GroupEntity::class,
        CustomerGroupCrossRef::class,
        TagEntity::class,
        CustomerTagCrossRef::class,
        SmsTemplateEntity::class,
        OperationLogEntity::class
    ],
    version = 1,
    exportSchema = true
)
@TypeConverters(Converters::class)
abstract class ClientoDatabase : RoomDatabase() {
    abstract fun customerDao(): CustomerDao
    abstract fun groupDao(): GroupDao
    abstract fun tagDao(): TagDao
    abstract fun smsTemplateDao(): SmsTemplateDao
    abstract fun operationLogDao(): OperationLogDao

    companion object {
        const val DATABASE_NAME = "cliento.db"

        @Volatile
        private var instance: ClientoDatabase? = null

        fun getInstance(context: Context): ClientoDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    ClientoDatabase::class.java,
                    DATABASE_NAME
                )
                    // Never use fallbackToDestructiveMigration() to protect user data.
                    .build()
                    .also { instance = it }
            }
        }
    }
}
