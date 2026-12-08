package com.example.vpn.engine

import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import com.example.core.Constants
import com.example.domain.model.TrafficStats
import com.example.domain.model.VpnConnectionState
import com.example.domain.model.VpnServer
import com.example.vpn.service.SafeNetVpnService
import com.example.vpn.service.VpnTunnelBus
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.StateFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * OpenVPN engine implementation wired to SafeNetVpnService.
 * Uses parsed VPN Gate .ovpn profiles and Android's VpnService TUN builder;
 * designed to also delegate to external ics-openvpn native binaries when bundled.
 */
@Singleton
class OpenVpnEngine @Inject constructor(
    @ApplicationContext private val context: Context,
    private val tunnelBus: VpnTunnelBus
) : VpnEngine {

    override val state: StateFlow<VpnConnectionState> = tunnelBus.state
    override val trafficStats: StateFlow<TrafficStats> = tunnelBus.trafficStats

    override suspend fun connect(server: VpnServer, config: VpnLaunchConfig) {
        tunnelBus.pendingServer = server
        tunnelBus.pendingConfig = config
        val intent = Intent(context, SafeNetVpnService::class.java).apply {
            action = Constants.ACTION_VPN_CONNECT
        }
        ContextCompat.startForegroundService(context, intent)
    }

    override suspend fun disconnect() {
        val intent = Intent(context, SafeNetVpnService::class.java).apply {
            action = Constants.ACTION_VPN_DISCONNECT
        }
        context.startService(intent)
    }

    override fun getEngineName(): String = "OpenVPN (SafeNet TUN + ics-openvpn compatible)"
}
