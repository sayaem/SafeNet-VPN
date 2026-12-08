package com.example.vpn.engine

import android.util.Base64

data class ParsedOvpnProfile(
    val remoteHost: String,
    val remotePort: Int,
    val proto: String,
    val cipher: String,
    val auth: String,
    val hasCaCertificate: Boolean,
    val hasTlsAuth: Boolean,
    val rawConfig: String,
    val optimizedConfig: String
)

/**
 * Parses Base64-encoded OpenVPN (.ovpn) profiles provided by VPN Gate
 * and injects throughput-optimized MTU and socket buffer directives.
 */
object OvpnConfigParser {

    fun parseBase64(base64Config: String, fallbackHost: String): ParsedOvpnProfile {
        val raw = runCatching {
            String(Base64.decode(base64Config, Base64.DEFAULT), Charsets.UTF_8)
        }.getOrDefault("")

        var remoteHost = fallbackHost
        var remotePort = 1194
        var proto = "udp"
        var cipher = "AES-128-CBC"
        var auth = "SHA1"

        val cleanedLines = mutableListOf<String>()
        raw.lineSequence().forEach { line ->
            val trimmed = line.trim()
            if (trimmed.isEmpty() || trimmed.startsWith("#") || trimmed.startsWith(";")) return@forEach
            val parts = trimmed.split(Regex("\\s+"))
            when (val directive = parts.firstOrNull()?.lowercase()) {
                "remote" -> {
                    if (parts.size >= 2) remoteHost = parts[1]
                    if (parts.size >= 3) remotePort = parts[2].toIntOrNull() ?: remotePort
                    cleanedLines += trimmed
                }
                "proto" -> {
                    if (parts.size >= 2) {
                        proto = if (parts[1].lowercase().contains("tcp")) "tcp" else "udp"
                    }
                    cleanedLines += trimmed
                }
                "cipher", "data-ciphers" -> {
                    if (parts.size >= 2) cipher = parts[1]
                    cleanedLines += trimmed
                }
                "auth" -> {
                    if (parts.size >= 2) auth = parts[1]
                    cleanedLines += trimmed
                }
                "tun-mtu", "mssfix", "sndbuf", "rcvbuf" -> {
                    // Replace below with tuned directives for optimal VPN Gate throughput
                }
                else -> cleanedLines += trimmed
            }
        }

        val tuningDirectives = listOf(
            "tun-mtu 1400",
            "mssfix 1360",
            "sndbuf 524288",
            "rcvbuf 524288"
        )
        val optimized = (cleanedLines + tuningDirectives).joinToString(separator = "\n")

        return ParsedOvpnProfile(
            remoteHost = remoteHost,
            remotePort = remotePort,
            proto = proto,
            cipher = cipher,
            auth = auth,
            hasCaCertificate = raw.contains("<ca>"),
            hasTlsAuth = raw.contains("<tls-auth>") || raw.contains("<tls-crypt>"),
            rawConfig = raw,
            optimizedConfig = optimized
        )
    }
}
