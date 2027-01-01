package com.spaila.mashme.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "conversations")
data class ConversationEntity(
    @PrimaryKey val conversationId: String,
    val peerDeviceId: String,
    val peerName: String,
    val lastMessagePreview: String,
    val lastMessageTime: Long,
    val unreadCount: Int = 0
)

@Entity(tableName = "messages")
data class MessageEntity(
    @PrimaryKey val messageId: String,
    val conversationId: String,
    val senderId: String,
    val recipientId: String,
    val body: String,
    val timestamp: Long,
    val isOutgoing: Boolean,
    val status: String
)

@Entity(tableName = "devices")
data class DeviceEntity(
    @PrimaryKey val deviceId: String,
    val lastEndpointId: String?,
    val displayName: String,
    val lastSeenAt: Long,
    val isTrusted: Boolean = false
)

@Entity(tableName = "pending_messages")
data class PendingMessageEntity(
    @PrimaryKey val messageId: String,
    val recipientId: String,
    val serializedEnvelope: String,
    val createdAt: Long,
    val expiresAt: Long,
    val attemptCount: Int = 0
)

@Entity(tableName = "message_receipts")
data class MessageReceiptEntity(
    @PrimaryKey val messageId: String,
    val recipientId: String,
    val status: String,
    val updatedAt: Long
)

@Entity(tableName = "trusted_contacts")
data class TrustedContactEntity(
    @PrimaryKey val deviceId: String,
    val displayName: String,
    val publicKeyFingerprint: String,
    val verifiedAt: Long
)
