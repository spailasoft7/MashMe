package com.spaila.mashme.domain.routing

import com.spaila.mashme.core.model.MeshEnvelope
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

object EnvelopeCodec {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun encode(envelope: MeshEnvelope): ByteArray {
        return json.encodeToString(envelope).toByteArray(Charsets.UTF_8)
    }

    fun decode(bytes: ByteArray): Result<MeshEnvelope> = runCatching {
        json.decodeFromString<MeshEnvelope>(bytes.toString(Charsets.UTF_8))
    }

    fun encodeToString(envelope: MeshEnvelope): String {
        return json.encodeToString(envelope)
    }

    fun decodeFromString(raw: String): Result<MeshEnvelope> = runCatching {
        json.decodeFromString<MeshEnvelope>(raw)
    }
}
