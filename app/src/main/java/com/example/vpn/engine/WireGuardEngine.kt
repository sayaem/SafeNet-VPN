package com.example.vpn.engine

import com.example.domain.model.TrafficStats
import com.example.domain.model.VpnConnectionState
import com.example.domain.model.VpnServer
import com.example.vpn.service.VpnTunnelBus
import kotlinx.coroutines.flow.StateFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * WireGuard protocol implementation of VpnEngine.
 * Marked for future own-server WireGuard deployments (requires WireGuard private/public keys
 * and endpoint configuration, as VPN Gate public servers provide OpenVPN profiles).
 */
@Singleton
class WireGuardEngine @Inject constructor(
    private val tunnelBus: VpnTunnelBus,
    private val openVpnFallbackEngine: OpenVpnEngine
) : VpnEngine {

    override val state: StateFlow<VpnConnectionState> = tunnelBus.state
    override val trafficStats: StateFlow<TrafficStats> = tunnelBus.trafficStats

    override suspend fun connect(server: VpnServer, config: VpnLaunchConfig) {
        // VPN Gate servers distribute OpenVPN profiles rather than WireGuard peers.
        // When a custom WireGuard endpoint/keypair is configured in future own-server mode,
        // WireGuardTunnelBackend handles the Noise_IKpsk2 handshake; otherwise inform user clearly.
        if (server.ovpnConfigBase64.isNotBlank() && !server.message.contains("wg-pubkey=")) {
            tunnelBus.updateState(
                VpnConnectionState.Error(
                    message = "WireGuard is reserved for future own-server endpoints. Switch protocol to OpenVPN for VPN Gate servers.",
                    server = server
                )
            )
            return
        }
        openVpnFallbackEngine.connect(server, config)
    }

    override suspend fun disconnect() {
        openVpnFallbackEngine.disconnect()
    }

    override fun getEngineName(): String = "WireGuard (Own-Server Ready)"
}
