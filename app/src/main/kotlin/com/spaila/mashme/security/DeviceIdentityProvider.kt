package com.spaila.mashme.security

import android.content.Context
import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.MessageDigest
import java.util.UUID

data class LocalDeviceIdentity(
    val deviceId: String,
    val displayName: String,
    val keyAlias: String,
    val publicKeyFingerprint: String
)

interface DeviceIdentityProvider {
    fun getOrCreateIdentity(): LocalDeviceIdentity
    fun updateDisplayName(newName: String): LocalDeviceIdentity
}

/**
 * Generates and persists a stable local device identity and backs it with an
 * Android Keystore EC P-256 keypair (used for Phase 3 authenticated E2EE).
 */
class AndroidKeystoreIdentityProvider(
    context: Context
) : DeviceIdentityProvider {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    override fun getOrCreateIdentity(): LocalDeviceIdentity {
        val deviceId = prefs.getString(KEY_DEVICE_ID, null) ?: run {
            val generated = UUID.randomUUID().toString().replace("-", "").take(16)
            prefs.edit().putString(KEY_DEVICE_ID, generated).apply()
            generated
        }

        val displayName = prefs.getString(KEY_DISPLAY_NAME, null) ?: run {
            val defaultName = "${Build.MANUFACTURER.replaceFirstChar { it.uppercase() }} ${Build.MODEL}"
                .take(24)
            prefs.edit().putString(KEY_DISPLAY_NAME, defaultName).apply()
            defaultName
        }

        val fingerprint = ensureKeystoreKeyPair()

        return LocalDeviceIdentity(
            deviceId = deviceId,
            displayName = displayName,
            keyAlias = KEYSTORE_ALIAS,
            publicKeyFingerprint = fingerprint
        )
    }

    override fun updateDisplayName(newName: String): LocalDeviceIdentity {
        val sanitized = newName.trim().ifEmpty { Build.MODEL }.take(24)
        prefs.edit().putString(KEY_DISPLAY_NAME, sanitized).apply()
        return getOrCreateIdentity()
    }

    private fun ensureKeystoreKeyPair(): String {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        if (!keyStore.containsAlias(KEYSTORE_ALIAS)) {
            val generator = KeyPairGenerator.getInstance(
                KeyProperties.KEY_ALGORITHM_EC,
                ANDROID_KEYSTORE
            )
            val spec = KeyGenParameterSpec.Builder(
                KEYSTORE_ALIAS,
                KeyProperties.PURPOSE_SIGN or KeyProperties.PURPOSE_VERIFY
            )
                .setDigests(KeyProperties.DIGEST_SHA256)
                .build()
            generator.initialize(spec)
            generator.generateKeyPair()
        }

        val cert = keyStore.getCertificate(KEYSTORE_ALIAS) ?: return "UNAVAILABLE"
        val digest = MessageDigest.getInstance("SHA-256").digest(cert.publicKey.encoded)
        return digest.take(8).joinToString(":") { "%02X".format(it) }
    }

    private companion object {
        const val PREFS_NAME = "mashme_identity_prefs"
        const val KEY_DEVICE_ID = "local_device_id"
        const val KEY_DISPLAY_NAME = "local_display_name"
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
        const val KEYSTORE_ALIAS = "mashme_device_identity_ec_v1"
    }
}
