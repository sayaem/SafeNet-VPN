package com.example.vpn.engine

import com.example.domain.model.AdBlockerLevel
import com.example.domain.model.DnsPreset
import com.example.domain.model.SplitTunnelMode
import com.example.domain.model.TrafficStats
import com.example.domain.model.VpnConnectionState
import com.example.domain.model.VpnProtocol
import com.example.domain.model.VpnServer
import kotlinx.coroutines.flow.StateFlow

data class VpnLaunchConfig(
    val protocol: VpnProtocol,
    val adBlockerLevel: AdBlockerLevel,
    val dnsPreset: DnsPreset,
    val customDnsPrimary: String,
    val customDnsSecondary: String,
    val killSwitchEnabled: Boolean,
    val autoReconnectEnabled: Boolean,
    val splitTunnelMode: SplitTunnelMode,
    val splitTunnelPackages: Set<String>
) {
    fun resolveDnsServers(): Pair<String, String> {
        val blockerPrimary = adBlockerLevel.primaryDns
        val blockerSecondary = adBlockerLevel.secondaryDns
        if (blockerPrimary != null && blockerSecondary != null) {
            return blockerPrimary to blockerSecondary
        }
        return when (dnsPreset) {
            DnsPreset.CUSTOM -> {
                val p = customDnsPrimary.trim().ifEmpty { "1.1.1.1" }
                val s = customDnsSecondary.trim().ifEmpty { "1.0.0.1" }
                p to s
            }
            else -> dnsPreset.primary to dnsPreset.secondary
        }
    }
}

/**
 * Protocol-agnostic VPN engine contract so OpenVPN, WireGuard, or future protocols
 * can be swapped without changing UI or ViewModels.
 */
interface VpnEngine {
    val state: StateFlow<VpnConnectionState>
    val trafficStats: StateFlow<TrafficStats>

    suspend fun connect(server: VpnServer, config: VpnLaunchConfig)
    suspend fun disconnect()
    fun getEngineName(): String
}
