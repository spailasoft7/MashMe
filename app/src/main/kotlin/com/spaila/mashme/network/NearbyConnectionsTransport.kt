package com.spaila.mashme.network

import android.content.Context
import com.google.android.gms.nearby.Nearby
import com.google.android.gms.nearby.connection.AdvertisingOptions
import com.google.android.gms.nearby.connection.ConnectionInfo
import com.google.android.gms.nearby.connection.ConnectionLifecycleCallback
import com.google.android.gms.nearby.connection.ConnectionResolution
import com.google.android.gms.nearby.connection.ConnectionsClient
import com.google.android.gms.nearby.connection.ConnectionsStatusCodes
import com.google.android.gms.nearby.connection.DiscoveredEndpointInfo
import com.google.android.gms.nearby.connection.DiscoveryOptions
import com.google.android.gms.nearby.connection.EndpointDiscoveryCallback
import com.google.android.gms.nearby.connection.Payload
import com.google.android.gms.nearby.connection.PayloadCallback
import com.google.android.gms.nearby.connection.PayloadTransferUpdate
import com.google.android.gms.nearby.connection.Strategy
import com.spaila.mashme.core.MashmeConstants
import com.spaila.mashme.core.model.PeerConnectionState
import com.spaila.mashme.core.model.PeerDevice
import com.spaila.mashme.core.model.TransportStatus
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/**
 * Encodes/decodes local displayName and stable deviceId inside the Nearby endpoint name.
 */
object EndpointNameCodec {
    private const val SEPARATOR = "|"

    fun encode(displayName: String, deviceId: String): String {
        val cleanName = displayName.replace(SEPARATOR, " ").trim().ifEmpty { "MashMe Peer" }
        return "$cleanName$SEPARATOR$deviceId"
    }

    fun decode(endpointName: String, fallbackId: String): Pair<String, String> {
        val idx = endpointName.lastIndexOf(SEPARATOR)
        return if (idx in 1 until endpointName.lastIndex) {
            val name = endpointName.substring(0, idx)
            val id = endpointName.substring(idx + 1)
            name to id
        } else {
            endpointName to fallbackId
        }
    }
}

class NearbyConnectionsTransport(
    context: Context
) : MeshTransport {

    private val connectionsClient: ConnectionsClient = Nearby.getConnectionsClient(context.applicationContext)

    private val _peers = MutableStateFlow<Map<String, PeerDevice>>(emptyMap())
    private val _peersList = MutableStateFlow<List<PeerDevice>>(emptyList())
    override val peers: StateFlow<List<PeerDevice>> = _peersList.asStateFlow()

    private var isAdvertising = false
    private var isDiscovering = false

    private val _transportStatus = MutableStateFlow(TransportStatus.IDLE)
    override val transportStatus: StateFlow<TransportStatus> = _transportStatus.asStateFlow()

    private val _lastError = MutableStateFlow<String?>(null)
    override val lastError: StateFlow<String?> = _lastError.asStateFlow()

    private val _incomingPayloads = MutableSharedFlow<IncomingPayload>(
        extraBufferCapacity = 64,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )
    override val incomingPayloads: Flow<IncomingPayload> = _incomingPayloads.asSharedFlow()

    private val strategy = Strategy.P2P_CLUSTER

    private val payloadCallback = object : PayloadCallback() {
        override fun onPayloadReceived(endpointId: String, payload: Payload) {
            if (payload.type == Payload.Type.BYTES) {
                val bytes = payload.asBytes() ?: return
                _incomingPayloads.tryEmit(IncomingPayload(fromEndpointId = endpointId, bytes = bytes))
            }
        }

        override fun onPayloadTransferUpdate(endpointId: String, update: PayloadTransferUpdate) {
            // Bytes payloads arrive atomically in onPayloadReceived.
        }
    }

    private val connectionLifecycleCallback = object : ConnectionLifecycleCallback() {
        override fun onConnectionInitiated(endpointId: String, connectionInfo: ConnectionInfo) {
            val (name, deviceId) = EndpointNameCodec.decode(connectionInfo.endpointName, endpointId)
            val nextState = if (connectionInfo.isIncomingConnection) {
                PeerConnectionState.AWAITING_LOCAL_APPROVAL
            } else {
                // Outgoing request: accept locally so remote peer's approval completes the link.
                connectionsClient.acceptConnection(endpointId, payloadCallback)
                PeerConnectionState.REQUESTING_OUTGOING
            }

            upsertPeer(
                PeerDevice(
                    endpointId = endpointId,
                    deviceId = deviceId,
                    displayName = name,
                    connectionState = nextState,
                    authenticationToken = connectionInfo.authenticationDigits
                )
            )
        }

        override fun onConnectionResult(endpointId: String, result: ConnectionResolution) {
            when (result.status.statusCode) {
                ConnectionsStatusCodes.STATUS_OK -> {
                    updatePeerState(endpointId, PeerConnectionState.CONNECTED)
                }
                ConnectionsStatusCodes.STATUS_CONNECTION_REJECTED -> {
                    updatePeerState(endpointId, PeerConnectionState.DISCOVERED)
                    _lastError.value = "Connection rejected by peer."
                }
                else -> {
                    updatePeerState(endpointId, PeerConnectionState.DISCOVERED)
                    _lastError.value = "Connection failed (${result.status.statusMessage ?: result.status.statusCode})."
                }
            }
        }

        override fun onDisconnected(endpointId: String) {
            updatePeerState(endpointId, PeerConnectionState.DISCONNECTED)
        }
    }

    private val endpointDiscoveryCallback = object : EndpointDiscoveryCallback() {
        override fun onEndpointFound(endpointId: String, info: DiscoveredEndpointInfo) {
            val (name, deviceId) = EndpointNameCodec.decode(info.endpointName, endpointId)
            val existing = _peers.value[endpointId]
            val state = if (existing?.connectionState == PeerConnectionState.CONNECTED) {
                PeerConnectionState.CONNECTED
            } else {
                PeerConnectionState.DISCOVERED
            }
            upsertPeer(
                PeerDevice(
                    endpointId = endpointId,
                    deviceId = deviceId,
                    displayName = name,
                    connectionState = state,
                    authenticationToken = existing?.authenticationToken
                )
            )
        }

        override fun onEndpointLost(endpointId: String) {
            val existing = _peers.value[endpointId]
            if (existing != null && existing.connectionState != PeerConnectionState.CONNECTED) {
                removePeer(endpointId)
            }
        }
    }

    override fun startAdvertising(localEndpointName: String) {
        val options = AdvertisingOptions.Builder().setStrategy(strategy).build()
        connectionsClient
            .startAdvertising(
                localEndpointName,
                MashmeConstants.NEARBY_SERVICE_ID,
                connectionLifecycleCallback,
                options
            )
            .addOnSuccessListener {
                isAdvertising = true
                refreshStatus()
            }
            .addOnFailureListener { e ->
                isAdvertising = false
                refreshStatus()
                _lastError.value = "Advertising failed: ${e.localizedMessage ?: "Unknown error"}"
            }
    }

    override fun stopAdvertising() {
        connectionsClient.stopAdvertising()
        isAdvertising = false
        refreshStatus()
    }

    override fun startDiscovery() {
        val options = DiscoveryOptions.Builder().setStrategy(strategy).build()
        connectionsClient
            .startDiscovery(
                MashmeConstants.NEARBY_SERVICE_ID,
                endpointDiscoveryCallback,
                options
            )
            .addOnSuccessListener {
                isDiscovering = true
                refreshStatus()
            }
            .addOnFailureListener { e ->
                isDiscovering = false
                refreshStatus()
                _lastError.value = "Discovery failed: ${e.localizedMessage ?: "Unknown error"}"
            }
    }

    override fun stopDiscovery() {
        connectionsClient.stopDiscovery()
        isDiscovering = false
        refreshStatus()
    }

    override fun stopAll() {
        connectionsClient.stopAdvertising()
        connectionsClient.stopDiscovery()
        connectionsClient.stopAllEndpoints()
        isAdvertising = false
        isDiscovering = false
        _peers.value = emptyMap()
        _peersList.value = emptyList()
        refreshStatus()
    }

    override fun requestConnection(endpointId: String, localEndpointName: String) {
        updatePeerState(endpointId, PeerConnectionState.REQUESTING_OUTGOING)
        connectionsClient
            .requestConnection(localEndpointName, endpointId, connectionLifecycleCallback)
            .addOnFailureListener { e ->
                updatePeerState(endpointId, PeerConnectionState.DISCOVERED)
                _lastError.value = "Could not request connection: ${e.localizedMessage ?: "Unknown error"}"
            }
    }

    override fun acceptConnection(endpointId: String) {
        connectionsClient
            .acceptConnection(endpointId, payloadCallback)
            .addOnFailureListener { e ->
                _lastError.value = "Accept failed: ${e.localizedMessage ?: "Unknown error"}"
            }
    }

    override fun rejectConnection(endpointId: String) {
        connectionsClient.rejectConnection(endpointId)
        updatePeerState(endpointId, PeerConnectionState.DISCOVERED)
    }

    override fun disconnect(endpointId: String) {
        connectionsClient.disconnectFromEndpoint(endpointId)
        updatePeerState(endpointId, PeerConnectionState.DISCONNECTED)
    }

    override suspend fun sendPayload(endpointId: String, bytes: ByteArray): Result<Unit> {
        return suspendCancellableCoroutine { continuation ->
            connectionsClient
                .sendPayload(endpointId, Payload.fromBytes(bytes))
                .addOnSuccessListener {
                    if (continuation.isActive) continuation.resume(Result.success(Unit))
                }
                .addOnFailureListener { e ->
                    if (continuation.isActive) continuation.resume(Result.failure(e))
                }
        }
    }

    override fun clearError() {
        _lastError.value = null
    }

    private fun upsertPeer(peer: PeerDevice) {
        _peers.update { current ->
            val updated = current.toMutableMap()
            updated[peer.endpointId] = peer
            _peersList.value = updated.values.sortedByDescending { it.lastSeenAt }
            updated
        }
    }

    private fun updatePeerState(endpointId: String, state: PeerConnectionState) {
        _peers.update { current ->
            val existing = current[endpointId] ?: return@update current
            val updated = current.toMutableMap()
            updated[endpointId] = existing.copy(
                connectionState = state,
                lastSeenAt = System.currentTimeMillis()
            )
            _peersList.value = updated.values.sortedByDescending { it.lastSeenAt }
            updated
        }
    }

    private fun removePeer(endpointId: String) {
        _peers.update { current ->
            val updated = current.toMutableMap()
            updated.remove(endpointId)
            _peersList.value = updated.values.sortedByDescending { it.lastSeenAt }
            updated
        }
    }

    private fun refreshStatus() {
        _transportStatus.value = when {
            isAdvertising && isDiscovering -> TransportStatus.ACTIVE_BOTH
            isAdvertising -> TransportStatus.ADVERTISING
            isDiscovering -> TransportStatus.DISCOVERING
            else -> TransportStatus.IDLE
        }
    }
}
