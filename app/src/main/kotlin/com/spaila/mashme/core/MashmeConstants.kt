package com.spaila.mashme.core

object MashmeConstants {
    /**
     * Service ID used by Google Nearby Connections to discover and advertise MashMe peers.
     * Both devices must use the exact same service ID.
     */
    const val NEARBY_SERVICE_ID = "com.spaila.mashme.MESH_V2"

    const val PROTOCOL_VERSION = 1
    const val DEFAULT_HOP_LIMIT = 4
    const val DEFAULT_MESSAGE_TTL_MS = 24 * 60 * 60 * 1000L // 24 hours
    const val DATABASE_NAME = "mashme_local.db"
}
