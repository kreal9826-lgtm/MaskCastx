package com.maskcast.core

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo

const val SERVER_TYPE = "_maskcast._tcp."
const val TV_TYPE = "_maskcasttv._tcp."

class Discovery(context: Context) {
    private val nsd = context.getSystemService(Context.NSD_SERVICE) as NsdManager
    private var registration: NsdManager.RegistrationListener? = null
    private var search: NsdManager.DiscoveryListener? = null

    fun advertise(type: String, name: String, port: Int) {
        val info = NsdServiceInfo().apply { serviceType = type; serviceName = name; setPort(port) }
        registration = object : NsdManager.RegistrationListener {
            override fun onServiceRegistered(i: NsdServiceInfo) {}
            override fun onRegistrationFailed(i: NsdServiceInfo, code: Int) {}
            override fun onServiceUnregistered(i: NsdServiceInfo) {}
            override fun onUnregistrationFailed(i: NsdServiceInfo, code: Int) {}
        }.also { nsd.registerService(info, NsdManager.PROTOCOL_DNS_SD, it) }
    }

    @Suppress("DEPRECATION")
    fun find(type: String, onLost: (String) -> Unit = {}, onFound: (name: String, host: String, port: Int) -> Unit) {
        search = object : NsdManager.DiscoveryListener {
            override fun onDiscoveryStarted(t: String) {}
            override fun onDiscoveryStopped(t: String) {}
            override fun onStartDiscoveryFailed(t: String, code: Int) {}
            override fun onStopDiscoveryFailed(t: String, code: Int) {}
            override fun onServiceLost(i: NsdServiceInfo) = onLost(i.serviceName)
            override fun onServiceFound(i: NsdServiceInfo) {
                nsd.resolveService(i, object : NsdManager.ResolveListener {
                    override fun onResolveFailed(s: NsdServiceInfo, code: Int) {}
                    override fun onServiceResolved(s: NsdServiceInfo) {
                        s.host?.hostAddress?.let { onFound(s.serviceName, it, s.port) }
                    }
                })
            }
        }.also { nsd.discoverServices(type, NsdManager.PROTOCOL_DNS_SD, it) }
    }

    fun stop() {
        registration?.let { runCatching { nsd.unregisterService(it) } }
        search?.let { runCatching { nsd.stopServiceDiscovery(it) } }
        registration = null
        search = null
    }
}
