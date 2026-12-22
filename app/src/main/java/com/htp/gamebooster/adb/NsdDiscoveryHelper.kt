package com.htp.gamebooster.adb

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class DiscoveredAdbEndpoint(
    val host: String,
    val port: Int,
    val serviceName: String
)

class NsdDiscoveryHelper(context: Context) {

    private val nsdManager = context.getSystemService(Context.NSD_SERVICE) as NsdManager

    private val _pairingEndpoint = MutableStateFlow<DiscoveredAdbEndpoint?>(null)
    val pairingEndpoint: StateFlow<DiscoveredAdbEndpoint?> = _pairingEndpoint.asStateFlow()

    private val _connectEndpoint = MutableStateFlow<DiscoveredAdbEndpoint?>(null)
    val connectEndpoint: StateFlow<DiscoveredAdbEndpoint?> = _connectEndpoint.asStateFlow()

    private var pairingListener: NsdManager.DiscoveryListener? = null
    private var connectListener: NsdManager.DiscoveryListener? = null

    fun startDiscovery() {
        stopDiscovery()
        pairingListener = createDiscoveryListener(PAIRING_SERVICE) { endpoint ->
            _pairingEndpoint.value = endpoint
        }
        connectListener = createDiscoveryListener(CONNECT_SERVICE) { endpoint ->
            _connectEndpoint.value = endpoint
        }
        runCatching {
            nsdManager.discoverServices(PAIRING_SERVICE, NsdManager.PROTOCOL_DNS_SD, pairingListener)
        }
        runCatching {
            nsdManager.discoverServices(CONNECT_SERVICE, NsdManager.PROTOCOL_DNS_SD, connectListener)
        }
    }

    fun stopDiscovery() {
        pairingListener?.let { listener ->
            runCatching { nsdManager.stopServiceDiscovery(listener) }
        }
        connectListener?.let { listener ->
            runCatching { nsdManager.stopServiceDiscovery(listener) }
        }
        pairingListener = null
        connectListener = null
    }

    private fun createDiscoveryListener(
        serviceType: String,
        onResolved: (DiscoveredAdbEndpoint) -> Unit
    ): NsdManager.DiscoveryListener {
        return object : NsdManager.DiscoveryListener {
            override fun onDiscoveryStarted(regType: String) {}
            override fun onServiceFound(service: NsdServiceInfo) {
                @Suppress("DEPRECATION")
                nsdManager.resolveService(service, object : NsdManager.ResolveListener {
                    override fun onResolveFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {}
                    override fun onServiceResolved(serviceInfo: NsdServiceInfo) {
                        @Suppress("DEPRECATION")
                        val rawHost = serviceInfo.host?.hostAddress ?: "127.0.0.1"
                        // Prefer IPv4; on-device Wireless Debugging always accepts 127.0.0.1
                        val host = if (rawHost.contains(":") || rawHost == "0.0.0.0") {
                            "127.0.0.1"
                        } else {
                            rawHost
                        }
                        val port = serviceInfo.port
                        if (port in 1..65535) {
                            onResolved(
                                DiscoveredAdbEndpoint(
                                    host = host,
                                    port = port,
                                    serviceName = serviceInfo.serviceName ?: serviceType
                                )
                            )
                        }
                    }
                })
            }

            override fun onServiceLost(service: NsdServiceInfo) {}
            override fun onDiscoveryStopped(serviceType: String) {}
            override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) {}
            override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) {}
        }
    }

    companion object {
        private const val PAIRING_SERVICE = "_adb-tls-pairing._tcp."
        private const val CONNECT_SERVICE = "_adb-tls-connect._tcp."
    }
}
