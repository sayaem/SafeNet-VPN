package com.example.vpn.engine

import com.example.core.Constants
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
    /**
     * Resolves tunnel DNS servers:
     * - AdGuard DNS when Ad Blocker is enabled
     * - 1.1.1.1 and 8.8.8.8 by default when Ad Blocker is Off (or custom DNS if user chose Custom)
     */
    fun resolveDnsServers(): Pair<String, String> {
        val blockerPrimary = adBlockerLevel.primaryDns
        val blockerSecondary = adBlockerLevel.secondaryDns
        if (blockerPrimary != null && blockerSecondary != null) {
            return blockerPrimary to blockerSecondary
        }
        return when (dnsPreset) {
            DnsPreset.CUSTOM -> {
                val p = customDnsPrimary.trim().ifEmpty { Constants.CLOUDFLARE_DNS_PRIMARY }
                val s = customDnsSecondary.trim().ifEmpty { Constants.GOOGLE_DNS_PRIMARY }
                p to s
            }
            DnsPreset.CLOUDFLARE -> Constants.CLOUDFLARE_DNS_PRIMARY to Constants.CLOUDFLARE_DNS_SECONDARY
            DnsPreset.GOOGLE -> Constants.GOOGLE_DNS_PRIMARY to Constants.GOOGLE_DNS_SECONDARY
            else -> Constants.CLOUDFLARE_DNS_PRIMARY to Constants.GOOGLE_DNS_PRIMARY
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
