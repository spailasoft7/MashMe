package com.spaila.mashme.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.spaila.mashme.core.MashmeConstants

@Database(
    entities = [
        ConversationEntity::class,
        MessageEntity::class,
        DeviceEntity::class,
        PendingMessageEntity::class,
        MessageReceiptEntity::class,
        TrustedContactEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class MashmeDatabase : RoomDatabase() {
    abstract fun mashmeDao(): MashmeDao

    companion object {
        @Volatile
        private var instance: MashmeDatabase? = null

        fun getInstance(context: Context): MashmeDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    MashmeDatabase::class.java,
                    MashmeConstants.DATABASE_NAME
                ).build().also { instance = it }
            }
        }
    }
}
