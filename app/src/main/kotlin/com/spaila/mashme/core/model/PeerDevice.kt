package com.spaila.mashme.core.model

enum class PeerConnectionState {
    DISCOVERED,
    REQUESTING_OUTGOING,
    AWAITING_LOCAL_APPROVAL,
    CONNECTED,
    DISCONNECTED
}

data class PeerDevice(
    val endpointId: String,
    val deviceId: String,
    val displayName: String,
    val connectionState: PeerConnectionState,
    val authenticationToken: String? = null,
    val lastSeenAt: Long = System.currentTimeMillis()
)

enum class TransportStatus {
    IDLE,
    ADVERTISING,
    DISCOVERING,
    ACTIVE_BOTH,
    ERROR
}
