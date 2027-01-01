package com.spaila.mashme.presentation.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.spaila.mashme.core.model.ChatMessage
import com.spaila.mashme.core.model.ConversationSummary
import com.spaila.mashme.core.model.PeerConnectionState
import com.spaila.mashme.core.model.PeerDevice
import com.spaila.mashme.core.model.TransportStatus
import com.spaila.mashme.data.repository.MessagingRepository
import com.spaila.mashme.network.EndpointNameCodec
import com.spaila.mashme.network.MeshTransport
import com.spaila.mashme.security.DeviceIdentityProvider
import com.spaila.mashme.security.LocalDeviceIdentity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class MashmeUiState(
    val identity: LocalDeviceIdentity,
    val peers: List<PeerDevice> = emptyList(),
    val transportStatus: TransportStatus = TransportStatus.IDLE,
    val conversations: List<ConversationSummary> = emptyList(),
    val lastError: String? = null,
    val hasNearbyPermissions: Boolean = false
) {
    val nearbyCount: Int get() = peers.size
    val connectedCount: Int get() = peers.count { it.connectionState == PeerConnectionState.CONNECTED }
    val pendingApprovalCount: Int get() = peers.count { it.connectionState == PeerConnectionState.AWAITING_LOCAL_APPROVAL }
}

class MashmeViewModel(
    private val transport: MeshTransport,
    private val repository: MessagingRepository,
    private val identityProvider: DeviceIdentityProvider
) : ViewModel() {

    private val _identity = MutableStateFlow(identityProvider.getOrCreateIdentity())
    private val _hasPermissions = MutableStateFlow(false)

    val uiState: StateFlow<MashmeUiState> = combine(
        _identity,
        transport.peers,
        transport.transportStatus,
        repository.observeConversations(),
        transport.lastError,
        _hasPermissions
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        MashmeUiState(
            identity = values[0] as LocalDeviceIdentity,
            peers = values[1] as List<PeerDevice>,
            transportStatus = values[2] as TransportStatus,
            conversations = values[3] as List<ConversationSummary>,
            lastError = values[4] as String?,
            hasNearbyPermissions = values[5] as Boolean
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = MashmeUiState(identity = _identity.value)
    )

    fun updatePermissionState(granted: Boolean) {
        _hasPermissions.value = granted
    }

    fun toggleMeshRadio() {
        val status = transport.transportStatus.value
        if (status == TransportStatus.IDLE || status == TransportStatus.ERROR) {
            val id = _identity.value
            val endpointName = EndpointNameCodec.encode(id.displayName, id.deviceId)
            transport.startAdvertising(endpointName)
            transport.startDiscovery()
        } else {
            transport.stopAdvertising()
            transport.stopDiscovery()
        }
    }

    fun startAdvertising() {
        val id = _identity.value
        transport.startAdvertising(EndpointNameCodec.encode(id.displayName, id.deviceId))
    }

    fun stopAdvertising() = transport.stopAdvertising()

    fun startDiscovery() = transport.startDiscovery()

    fun stopDiscovery() = transport.stopDiscovery()

    fun requestConnection(peer: PeerDevice) {
        val id = _identity.value
        transport.requestConnection(
            endpointId = peer.endpointId,
            localEndpointName = EndpointNameCodec.encode(id.displayName, id.deviceId)
        )
    }

    fun acceptConnection(peer: PeerDevice) {
        transport.acceptConnection(peer.endpointId)
        viewModelScope.launch {
            repository.ensureConversation(peer)
        }
    }

    fun rejectConnection(peer: PeerDevice) {
        transport.rejectConnection(peer.endpointId)
    }

    fun disconnectPeer(peer: PeerDevice) {
        transport.disconnect(peer.endpointId)
    }

    fun openChatWithPeer(peer: PeerDevice, onReady: (String, String) -> Unit) {
        viewModelScope.launch {
            val conversationId = repository.ensureConversation(peer)
            onReady(conversationId, peer.displayName)
        }
    }

    fun observeMessages(conversationId: String): Flow<List<ChatMessage>> {
        return repository.observeMessages(conversationId)
    }

    fun markConversationRead(conversationId: String) {
        viewModelScope.launch {
            repository.markConversationRead(conversationId)
        }
    }

    fun sendMessage(recipientDeviceId: String, recipientName: String, text: String) {
        viewModelScope.launch {
            repository.sendMessage(recipientDeviceId, recipientName, text)
        }
    }

    fun updateDisplayName(newName: String) {
        _identity.value = identityProvider.updateDisplayName(newName)
    }

    fun clearError() {
        transport.clearError()
    }

    class Factory(
        private val transport: MeshTransport,
        private val repository: MessagingRepository,
        private val identityProvider: DeviceIdentityProvider
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return MashmeViewModel(transport, repository, identityProvider) as T
        }
    }
}
