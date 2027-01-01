package com.spaila.mashme

import android.app.Application
import com.spaila.mashme.data.local.MashmeDatabase
import com.spaila.mashme.data.repository.MessagingRepository
import com.spaila.mashme.network.MeshTransport
import com.spaila.mashme.network.NearbyConnectionsTransport
import com.spaila.mashme.security.AndroidKeystoreIdentityProvider
import com.spaila.mashme.security.DeviceIdentityProvider

class MashmeApplication : Application() {

    lateinit var identityProvider: DeviceIdentityProvider
        private set
    lateinit var transport: MeshTransport
        private set
    lateinit var repository: MessagingRepository
        private set

    override fun onCreate() {
        super.onCreate()
        val database = MashmeDatabase.getInstance(this)
        identityProvider = AndroidKeystoreIdentityProvider(this)
        transport = NearbyConnectionsTransport(this)
        repository = MessagingRepository(
            dao = database.mashmeDao(),
            transport = transport,
            identityProvider = identityProvider
        )
    }
}
