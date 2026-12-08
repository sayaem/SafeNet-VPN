package com.example.domain.model

import android.graphics.drawable.Drawable

enum class VpnProtocol(val displayName: String, val subtitle: String) {
    OPENVPN_UDP("OpenVPN (UDP)", "Balanced speed & low latency"),
    OPENVPN_TCP("OpenVPN (TCP)", "Reliable over restrictive networks"),
    WIREGUARD("WireGuard (Own Server)", "Modern cryptographic tunnel (future custom endpoints)")
}

enum class AdBlockerLevel(
    val title: String,
    val description: String,
    val primaryDns: String?,
    val secondaryDns: String?
) {
    OFF(
        title = "Off",
        description = "Standard DNS (1.1.1.1 / 8.8.8.8) without ad filtering",
        primaryDns = null,
        secondaryDns = null
    ),
    ADS_AND_TRACKERS(
        title = "Ads & Trackers",
        description = "AdGuard DNS (94.140.14.14 / 94.140.15.15)",
        primaryDns = "94.140.14.14",
        secondaryDns = "94.140.15.15"
    ),
    ADS_MALWARE_ADULT(
        title = "Ads + Malware + Adult",
        description = "AdGuard Family Shield (94.140.14.15 / 94.140.15.16)",
        primaryDns = "94.140.14.15",
        secondaryDns = "94.140.15.16"
    )
}

enum class SplitTunnelMode(val title: String, val description: String) {
    BYPASS_SELECTED(
        title = "Selected apps bypass VPN",
        description = "All apps use VPN except the ones toggled on below"
    ),
    ONLY_SELECTED(
        title = "Only selected apps use VPN",
        description = "Only the toggled apps route through the encrypted tunnel"
    )
}

enum class ThemeMode(val title: String) {
    DARK("Dark"),
    LIGHT("Light"),
    SYSTEM("System")
}

enum class DnsPreset(val title: String, val primary: String, val secondary: String) {
    DEFAULT_FAST("Cloudflare + Google", "1.1.1.1", "8.8.8.8"),
    ADGUARD_DEFAULT("AdGuard DNS", "94.140.14.14", "94.140.15.15"),
    CLOUDFLARE("Cloudflare", "1.1.1.1", "1.0.0.1"),
    GOOGLE("Google DNS", "8.8.8.8", "8.8.4.4"),
    CUSTOM("Custom DNS", "1.1.1.1", "8.8.8.8")
}

data class VpnServer(
    val ip: String,
    val hostName: String,
    val score: Long,
    val pingMs: Int,
    val speedBps: Long,
    val countryLong: String,
    val countryShort: String,
    val numVpnSessions: Int,
    val uptimeMs: Long,
    val totalUsers: Long,
    val totalTrafficBytes: Long,
    val logType: String,
    val operator: String,
    val message: String,
    val ovpnConfigBase64: String,
    val protocol: String = "UDP",
    val measuredSpeedBps: Long = 0L,
    val hasNoDataFlag: Boolean = false,
    val isFast: Boolean = false,
    val isFavorite: Boolean = false,
    val lastConnectedAt: Long = 0L
) {
    val flagEmoji: String
        get() = countryCodeToFlag(countryShort)

    val speedMbps: Double
        get() = speedBps / 1_000_000.0

    val effectiveDisplaySpeedBps: Long
        get() = if (measuredSpeedBps > 0L) measuredSpeedBps else speedBps

    companion object {
        fun countryCodeToFlag(code: String): String {
            val clean = code.trim().uppercase()
            if (clean.length != 2 || !clean.all { it in 'A'..'Z' }) return "🌐"
            val first = Character.codePointAt(clean, 0) - 'A'.code + 0x1F1E6
            val second = Character.codePointAt(clean, 1) - 'A'.code + 0x1F1E6
            return String(Character.toChars(first)) + String(Character.toChars(second))
        }

        val ASIA_NEARBY_CODES = setOf("SG", "JP", "KR", "IN", "HK")
    }
}

sealed class VpnConnectionState {
    data object Disconnected : VpnConnectionState()
    data class Connecting(val server: VpnServer, val statusDetail: String = "Negotiating OpenVPN handshake...") : VpnConnectionState()
    data class Reconnecting(val server: VpnServer, val attempt: Int) : VpnConnectionState()
    data class Connected(
        val server: VpnServer,
        val connectedAtMillis: Long,
        val protocol: VpnProtocol,
        val resolvedDns: String
    ) : VpnConnectionState()
    data class Error(val message: String, val server: VpnServer? = null) : VpnConnectionState()
}

data class TrafficSample(
    val timestampMillis: Long,
    val downloadBps: Long,
    val uploadBps: Long
)

data class TrafficStats(
    val downloadSpeedBps: Long = 0L,
    val uploadSpeedBps: Long = 0L,
    val sessionDownloadBytes: Long = 0L,
    val sessionUploadBytes: Long = 0L,
    val blockedQueriesSession: Long = 0L,
    val isZeroDataStalled: Boolean = false,
    val isSlowSpeedWarning: Boolean = false,
    val history: List<TrafficSample> = emptyList()
)

data class PublicIpInfo(
    val ip: String = "Checking...",
    val country: String = "Detecting",
    val countryCode: String = "",
    val isp: String = ""
)

data class PrivateDnsInfo(
    val isStrictMode: Boolean = false,
    val serverName: String? = null
)

data class VpnSessionRecord(
    val id: Long = 0L,
    val serverIp: String,
    val serverCountry: String,
    val countryShort: String,
    val protocol: String,
    val startedAtMillis: Long,
    val durationSeconds: Long,
    val downloadBytes: Long,
    val uploadBytes: Long,
    val blockedAdsCount: Long
)

data class SpeedTestResult(
    val id: Long = 0L,
    val timestampMillis: Long,
    val pingMs: Int,
    val downloadMbps: Double,
    val uploadMbps: Double,
    val viaVpn: Boolean,
    val serverLabel: String
)

data class AppInfoItem(
    val packageName: String,
    val appName: String,
    val icon: Drawable?,
    val isSelected: Boolean
)
