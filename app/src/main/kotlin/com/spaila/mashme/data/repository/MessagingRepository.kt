package com.spaila.mashme.data.repository

import com.spaila.mashme.core.MashmeConstants
import com.spaila.mashme.core.model.ChatMessage
import com.spaila.mashme.core.model.ConversationSummary
import com.spaila.mashme.core.model.MeshEnvelope
import com.spaila.mashme.core.model.MessageStatus
import com.spaila.mashme.core.model.PeerConnectionState
import com.spaila.mashme.core.model.PeerDevice
import com.spaila.mashme.data.local.ConversationEntity
import com.spaila.mashme.data.local.DeviceEntity
import com.spaila.mashme.data.local.MashmeDao
import com.spaila.mashme.data.local.MessageEntity
import com.spaila.mashme.data.local.MessageReceiptEntity
import com.spaila.mashme.data.local.PendingMessageEntity
import com.spaila.mashme.domain.routing.EnvelopeCodec
import com.spaila.mashme.network.MeshTransport
import com.spaila.mashme.security.DeviceIdentityProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.util.UUID

class MessagingRepository(
    private val dao: MashmeDao,
    private val transport: MeshTransport,
    private val identityProvider: DeviceIdentityProvider
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    init {
        observeIncomingPayloads()
        observeConnectedPeersForSync()
    }

    fun observeConversations(): Flow<List<ConversationSummary>> {
        return combine(
            dao.observeConversations(),
            transport.peers
        ) { conversations, peers ->
            val connectedIds = peers
                .filter { it.connectionState == PeerConnectionState.CONNECTED }
                .map { it.deviceId }
                .toSet()

            conversations.map { entity ->
                ConversationSummary(
                    conversationId = entity.conversationId,
                    peerDeviceId = entity.peerDeviceId,
                    peerName = entity.peerName,
                    lastMessagePreview = entity.lastMessagePreview,
                    lastMessageTime = entity.lastMessageTime,
                    unreadCount = entity.unreadCount,
                    isPeerConnected = entity.peerDeviceId in connectedIds
                )
            }
        }
    }

    fun observeMessages(conversationId: String): Flow<List<ChatMessage>> {
        return dao.observeMessages(conversationId).map { list ->
            list.map { entity ->
                ChatMessage(
                    messageId = entity.messageId,
                    conversationId = entity.conversationId,
                    senderId = entity.senderId,
                    recipientId = entity.recipientId,
                    body = entity.body,
                    timestamp = entity.timestamp,
                    isOutgoing = entity.isOutgoing,
                    status = MessageStatus.entries.firstOrNull { it.name == entity.status }
                        ?: MessageStatus.SENT
                )
            }
        }
    }

    suspend fun markConversationRead(conversationId: String) {
        dao.clearUnreadCount(conversationId)
    }

    suspend fun ensureConversation(peer: PeerDevice): String {
        val conversationId = peer.deviceId
        dao.upsertDevice(
            DeviceEntity(
                deviceId = peer.deviceId,
                lastEndpointId = peer.endpointId,
                displayName = peer.displayName,
                lastSeenAt = peer.lastSeenAt
            )
        )
        dao.upsertConversation(
            ConversationEntity(
                conversationId = conversationId,
                peerDeviceId = peer.deviceId,
                peerName = peer.displayName,
                lastMessagePreview = "Connected via Nearby",
                lastMessageTime = System.currentTimeMillis(),
                unreadCount = 0
            )
        )
        return conversationId
    }

    suspend fun sendMessage(recipientDeviceId: String, recipientName: String, text: String) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return

        val identity = identityProvider.getOrCreateIdentity()
        val now = System.currentTimeMillis()
        val messageId = UUID.randomUUID().toString()
        val conversationId = recipientDeviceId

        val envelope = MeshEnvelope(
            protocolVersion = MashmeConstants.PROTOCOL_VERSION,
            messageId = messageId,
            senderId = identity.deviceId,
            senderName = identity.displayName,
            recipientId = recipientDeviceId,
            payloadText = trimmed,
            timestamp = now,
            expiresAt = now + MashmeConstants.DEFAULT_MESSAGE_TTL_MS,
            hopCount = 0,
            hopLimit = 1,
            isAck = false
        )

        val connectedPeer = transport.peers.value.firstOrNull {
            it.deviceId == recipientDeviceId && it.connectionState == PeerConnectionState.CONNECTED
        }

        val initialStatus = if (connectedPeer != null) MessageStatus.SENT else MessageStatus.PENDING_SYNC

        dao.insertMessage(
            MessageEntity(
                messageId = messageId,
                conversationId = conversationId,
                senderId = identity.deviceId,
                recipientId = recipientDeviceId,
                body = trimmed,
                timestamp = now,
                isOutgoing = true,
                status = initialStatus.name
            )
        )

        dao.upsertConversation(
            ConversationEntity(
                conversationId = conversationId,
                peerDeviceId = recipientDeviceId,
                peerName = recipientName,
                lastMessagePreview = trimmed,
                lastMessageTime = now,
                unreadCount = 0
            )
        )

        if (connectedPeer != null) {
            val result = transport.sendPayload(connectedPeer.endpointId, EnvelopeCodec.encode(envelope))
            if (result.isFailure) {
                queuePending(envelope)
                dao.updateMessageStatus(messageId, MessageStatus.PENDING_SYNC.name)
            }
        } else {
            queuePending(envelope)
        }
    }

    private suspend fun queuePending(envelope: MeshEnvelope) {
        dao.upsertPendingMessage(
            PendingMessageEntity(
                messageId = envelope.messageId,
                recipientId = envelope.recipientId,
                serializedEnvelope = EnvelopeCodec.encodeToString(envelope),
                createdAt = envelope.timestamp,
                expiresAt = envelope.expiresAt
            )
        )
    }

    private fun observeIncomingPayloads() {
        scope.launch {
            transport.incomingPayloads.collect { payload ->
                val envelope = EnvelopeCodec.decode(payload.bytes).getOrNull() ?: return@collect
                val localIdentity = identityProvider.getOrCreateIdentity()

                if (envelope.isAck) {
                    dao.updateMessageStatus(envelope.messageId, MessageStatus.DELIVERED.name)
                    dao.upsertReceipt(
                        MessageReceiptEntity(
                            messageId = envelope.messageId,
                            recipientId = envelope.senderId,
                            status = MessageStatus.DELIVERED.name,
                            updatedAt = System.currentTimeMillis()
                        )
                    )
                    return@collect
                }

                // Duplicate detection
                if (dao.hasMessage(envelope.messageId)) {
                    return@collect
                }

                if (envelope.recipientId == localIdentity.deviceId) {
                    val conversationId = envelope.senderId
                    dao.insertMessage(
                        MessageEntity(
                            messageId = envelope.messageId,
                            conversationId = conversationId,
                            senderId = envelope.senderId,
                            recipientId = envelope.recipientId,
                            body = envelope.payloadText,
                            timestamp = envelope.timestamp,
                            isOutgoing = false,
                            status = MessageStatus.DELIVERED.name
                        )
                    )
                    dao.upsertConversation(
                        ConversationEntity(
                            conversationId = conversationId,
                            peerDeviceId = envelope.senderId,
                            peerName = envelope.senderName,
                            lastMessagePreview = envelope.payloadText,
                            lastMessageTime = envelope.timestamp,
                            unreadCount = 1
                        )
                    )

                    // Send delivery acknowledgement back to direct peer
                    val ack = MeshEnvelope(
                        protocolVersion = MashmeConstants.PROTOCOL_VERSION,
                        messageId = envelope.messageId,
                        senderId = localIdentity.deviceId,
                        senderName = localIdentity.displayName,
                        recipientId = envelope.senderId,
                        payloadText = "",
                        timestamp = System.currentTimeMillis(),
                        expiresAt = System.currentTimeMillis() + 60_000L,
                        hopCount = 0,
                        hopLimit = 1,
                        isAck = true
                    )
                    transport.sendPayload(payload.fromEndpointId, EnvelopeCodec.encode(ack))
                }
                // Phase 2 note: Multi-hop relay forwarding for envelopes where
                // recipientId != localIdentity.deviceId is intentionally pending Phase 2.
            }
        }
    }

    private fun observeConnectedPeersForSync() {
        scope.launch {
            transport.peers.collect { peers ->
                val now = System.currentTimeMillis()
                peers.filter { it.connectionState == PeerConnectionState.CONNECTED }.forEach { peer ->
                    val pending = dao.getPendingMessagesForRecipient(peer.deviceId, now)
                    pending.forEach { item ->
                        val envelope = EnvelopeCodec.decodeFromString(item.serializedEnvelope).getOrNull()
                            ?: return@forEach
                        val sent = transport.sendPayload(peer.endpointId, EnvelopeCodec.encode(envelope))
                        if (sent.isSuccess) {
                            dao.deletePendingMessage(item.messageId)
                            dao.updateMessageStatus(item.messageId, MessageStatus.SENT.name)
                        }
                    }
                }
            }
        }
    }
}
