package com.spaila.mashme.core.model

import kotlinx.serialization.Serializable

enum class MessageStatus {
    PENDING_SYNC,
    SENT,
    DELIVERED,
    FAILED
}

data class ChatMessage(
    val messageId: String,
    val conversationId: String,
    val senderId: String,
    val recipientId: String,
    val body: String,
    val timestamp: Long,
    val isOutgoing: Boolean,
    val status: MessageStatus
)

data class ConversationSummary(
    val conversationId: String,
    val peerDeviceId: String,
    val peerName: String,
    val lastMessagePreview: String,
    val lastMessageTime: Long,
    val unreadCount: Int,
    val isPeerConnected: Boolean
)

/**
 * Wire-format envelope for direct and future multi-hop mesh payloads.
 * Phase 1 uses hopCount = 0 and hopLimit = 1 for direct peer-to-peer delivery.
 * Phase 2 will use encryptedPayload and relay forwarding across 3+ devices.
 */
@Serializable
data class MeshEnvelope(
    val protocolVersion: Int,
    val messageId: String,
    val senderId: String,
    val senderName: String,
    val recipientId: String,
    val payloadText: String,
    val timestamp: Long,
    val expiresAt: Long,
    val hopCount: Int = 0,
    val hopLimit: Int = 4,
    val isAck: Boolean = false
)
