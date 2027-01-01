package com.spaila.mashme.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface MashmeDao {

    @Query("SELECT * FROM conversations ORDER BY lastMessageTime DESC")
    fun observeConversations(): Flow<List<ConversationEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertConversation(conversation: ConversationEntity)

    @Query("UPDATE conversations SET unreadCount = 0 WHERE conversationId = :conversationId")
    suspend fun clearUnreadCount(conversationId: String)

    @Query("SELECT * FROM messages WHERE conversationId = :conversationId ORDER BY timestamp ASC")
    fun observeMessages(conversationId: String): Flow<List<MessageEntity>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertMessage(message: MessageEntity): Long

    @Query("UPDATE messages SET status = :status WHERE messageId = :messageId")
    suspend fun updateMessageStatus(messageId: String, status: String)

    @Query("SELECT EXISTS(SELECT 1 FROM messages WHERE messageId = :messageId)")
    suspend fun hasMessage(messageId: String): Boolean

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDevice(device: DeviceEntity)

    @Query("SELECT * FROM devices ORDER BY lastSeenAt DESC")
    fun observeDevices(): Flow<List<DeviceEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPendingMessage(pending: PendingMessageEntity)

    @Query("SELECT * FROM pending_messages WHERE recipientId = :recipientId AND expiresAt > :now ORDER BY createdAt ASC")
    suspend fun getPendingMessagesForRecipient(recipientId: String, now: Long): List<PendingMessageEntity>

    @Query("DELETE FROM pending_messages WHERE messageId = :messageId")
    suspend fun deletePendingMessage(messageId: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertReceipt(receipt: MessageReceiptEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTrustedContact(contact: TrustedContactEntity)

    @Query("SELECT * FROM trusted_contacts ORDER BY verifiedAt DESC")
    fun observeTrustedContacts(): Flow<List<TrustedContactEntity>>
}
