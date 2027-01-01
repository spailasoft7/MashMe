package com.spaila.mashme.network

import com.spaila.mashme.core.model.PeerDevice
import com.spaila.mashme.core.model.TransportStatus
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

data class IncomingPayload(
    val fromEndpointId: String,
    val bytes: ByteArray
)

/**
 * Transport abstraction decoupling peer-to-peer networking (Nearby Connections,
 * future Wi-Fi Direct, etc.) from domain routing and presentation layers.
 */
interface MeshTransport {
    val peers: StateFlow<List<PeerDevice>>
    val transportStatus: StateFlow<TransportStatus>
    val lastError: StateFlow<String?>
    val incomingPayloads: Flow<IncomingPayload>

    fun startAdvertising(localEndpointName: String)
    fun stopAdvertising()
    fun startDiscovery()
    fun stopDiscovery()
    fun stopAll()

    fun requestConnection(endpointId: String, localEndpointName: String)
    fun acceptConnection(endpointId: String)
    fun rejectConnection(endpointId: String)
    fun disconnect(endpointId: String)

    suspend fun sendPayload(endpointId: String, bytes: ByteArray): Result<Unit>
    fun clearError()
}
