package com.example.vpn.engine

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import com.example.data.local.prefs.UserPreferencesRepository
import com.example.data.repository.ServerRepository
import com.example.domain.model.TrafficStats
import com.example.domain.model.VpnConnectionState
import com.example.domain.model.VpnProtocol
import com.example.domain.model.VpnServer
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Coordinates protocol engine selection, launch configuration assembly,
 * and automatic untrusted Wi-Fi protection monitoring.
 */
@Singleton
class VpnEngineManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val openVpnEngine: OpenVpnEngine,
    private val wireGuardEngine: WireGuardEngine,
    private val preferencesRepository: UserPreferencesRepository,
    private val serverRepository: ServerRepository
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val state: StateFlow<VpnConnectionState> = openVpnEngine.state
    val trafficStats: StateFlow<TrafficStats> = openVpnEngine.trafficStats

    init {
        observeWifiForAutoConnect()
    }

    private fun activeEngine(protocol: VpnProtocol): VpnEngine = when (protocol) {
        VpnProtocol.OPENVPN_UDP, VpnProtocol.OPENVPN_TCP -> openVpnEngine
        VpnProtocol.WIREGUARD -> wireGuardEngine
    }

    suspend fun connect(server: VpnServer) {
        val prefs = preferencesRepository.preferencesFlow.first()
        val config = VpnLaunchConfig(
            protocol = prefs.vpnProtocol,
            adBlockerLevel = prefs.adBlockerLevel,
            dnsPreset = prefs.dnsPreset,
            customDnsPrimary = prefs.customDnsPrimary,
            customDnsSecondary = prefs.customDnsSecondary,
            killSwitchEnabled = prefs.killSwitchEnabled,
            autoReconnectEnabled = prefs.autoReconnectEnabled,
            splitTunnelMode = prefs.splitTunnelMode,
            splitTunnelPackages = prefs.splitTunnelPackages
        )
        preferencesRepository.setSelectedServerIp(server.ip)
        activeEngine(prefs.vpnProtocol).connect(server, config)
    }

    suspend fun disconnect() {
        val prefs = preferencesRepository.preferencesFlow.first()
        activeEngine(prefs.vpnProtocol).disconnect()
    }

    private fun observeWifiForAutoConnect() {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
        val request = NetworkRequest.Builder()
            .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
            .build()

        runCatching {
            cm.registerNetworkCallback(
                request,
                object : ConnectivityManager.NetworkCallback() {
                    override fun onAvailable(network: Network) {
                        scope.launch {
                            val prefs = preferencesRepository.preferencesFlow.first()
                            if (!prefs.autoConnectUntrustedWifi || !prefs.privacyNoticeAccepted) return@launch
                            if (state.value !is VpnConnectionState.Disconnected) return@launch
                            if (android.net.VpnService.prepare(context) != null) return@launch
                            val target = prefs.selectedServerIp?.let { serverRepository.getServerByIp(it) }
                                ?: serverRepository.getBestServer()
                                ?: return@launch
                            connect(target)
                        }
                    }
                }
            )
        }
    }
}
