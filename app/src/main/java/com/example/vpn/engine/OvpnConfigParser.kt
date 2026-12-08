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
    val rawConfig: String
)

/**
 * Parses Base64-encoded OpenVPN (.ovpn) profiles provided by VPN Gate.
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

        raw.lineSequence().forEach { line ->
            val trimmed = line.trim()
            if (trimmed.isEmpty() || trimmed.startsWith("#") || trimmed.startsWith(";")) return@forEach
            val parts = trimmed.split(Regex("\\s+"))
            when (parts.firstOrNull()?.lowercase()) {
                "remote" -> {
                    if (parts.size >= 2) remoteHost = parts[1]
                    if (parts.size >= 3) remotePort = parts[2].toIntOrNull() ?: remotePort
                }
                "proto" -> {
                    if (parts.size >= 2) proto = parts[1].lowercase()
                }
                "cipher", "data-ciphers" -> {
                    if (parts.size >= 2) cipher = parts[1]
                }
                "auth" -> {
                    if (parts.size >= 2) auth = parts[1]
                }
            }
        }

        return ParsedOvpnProfile(
            remoteHost = remoteHost,
            remotePort = remotePort,
            proto = proto,
            cipher = cipher,
            auth = auth,
            hasCaCertificate = raw.contains("<ca>"),
            hasTlsAuth = raw.contains("<tls-auth>") || raw.contains("<tls-crypt>"),
            rawConfig = raw
        )
    }
}
