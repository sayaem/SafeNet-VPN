package com.example.data.remote

import android.util.Base64
import com.example.domain.model.VpnServer
import com.example.vpn.engine.OvpnConfigParser
import java.io.BufferedReader
import java.io.StringReader

/**
 * Parses the VPN Gate CSV feed returned from https://www.vpngate.net/api/iphone/.
 * Filters out slow (< 5 Mbps) or high-latency (> 300 ms) servers, extracts OpenVPN protocol
 * (UDP/TCP), ranks using a weighted score (50% speed, 30% ping, 10% fewer sessions, 10% uptime)
 * with UDP preference, and marks top servers as Fast.
 */
object VpnGateCsvParser {

    private const val MIN_SPEED_BPS = 5_000_000L // 5 Mbps
    private const val MAX_PING_MS = 300

    fun parse(csvContent: String): List<VpnServer> {
        val candidates = mutableListOf<VpnServer>()
        BufferedReader(StringReader(csvContent)).use { reader ->
            var line: String?
            while (reader.readLine().also { line = it } != null) {
                val trimmed = line?.trim().orEmpty()
                if (trimmed.isEmpty() ||
                    trimmed.startsWith("*") ||
                    trimmed.startsWith("#")
                ) {
                    continue
                }

                val cols = trimmed.split(",", limit = 15)
                if (cols.size < 15) continue

                val hostName = cols[0].trim()
                val ip = cols[1].trim()
                val pingMs = cols[3].trim().toIntOrNull()?.takeIf { it > 0 } ?: 999
                val speedBps = cols[4].trim().toLongOrNull() ?: 0L
                val countryLong = cols[5].trim().ifEmpty { "Unknown" }
                val countryShort = cols[6].trim().ifEmpty { "UN" }
                val sessions = cols[7].trim().toIntOrNull() ?: 0
                val uptimeMs = cols[8].trim().toLongOrNull() ?: 0L
                val totalUsers = cols[9].trim().toLongOrNull() ?: 0L
                val totalTraffic = cols[10].trim().toLongOrNull() ?: 0L
                val logType = cols[11].trim().ifEmpty { "2weeks" }
                val operator = cols[12].trim().ifEmpty { "Volunteer" }
                val message = cols[13].trim()
                val base64Config = cols[14].trim()

                if (ip.isEmpty() || base64Config.isEmpty() || !isLikelyValidBase64(base64Config)) {
                    continue
                }

                // Filter out sluggish servers (< 5 Mbps or > 300 ms ping)
                if (speedBps < MIN_SPEED_BPS || pingMs > MAX_PING_MS) {
                    continue
                }

                val parsedOvpn = OvpnConfigParser.parseBase64(base64Config, ip)
                val protocolLabel = if (parsedOvpn.proto.equals("tcp", ignoreCase = true)) "TCP" else "UDP"

                candidates += VpnServer(
                    ip = ip,
                    hostName = hostName.ifEmpty { "vpngate-$ip" },
                    score = 0L,
                    pingMs = pingMs,
                    speedBps = speedBps,
                    countryLong = countryLong,
                    countryShort = countryShort,
                    numVpnSessions = sessions,
                    uptimeMs = uptimeMs,
                    totalUsers = totalUsers,
                    totalTrafficBytes = totalTraffic,
                    logType = logType,
                    operator = operator,
                    message = message,
                    ovpnConfigBase64 = base64Config,
                    protocol = protocolLabel
                )
            }
        }

        if (candidates.isEmpty()) return emptyList()

        val maxSpeed = candidates.maxOf { it.speedBps }.coerceAtLeast(1L).toDouble()
        val maxSessions = candidates.maxOf { it.numVpnSessions }.coerceAtLeast(1).toDouble()
        val maxUptime = candidates.maxOf { it.uptimeMs }.coerceAtLeast(1L).toDouble()

        val scored = candidates.map { server ->
            val speedNorm = (server.speedBps.toDouble() / maxSpeed).coerceIn(0.0, 1.0)
            val pingNorm = (1.0 - (server.pingMs.toDouble() / MAX_PING_MS.toDouble())).coerceIn(0.0, 1.0)
            val sessionsNorm = (1.0 - (server.numVpnSessions.toDouble() / maxSessions)).coerceIn(0.0, 1.0)
            val uptimeNorm = (server.uptimeMs.toDouble() / maxUptime).coerceIn(0.0, 1.0)

            val baseScore = (speedNorm * 0.50) +
                (pingNorm * 0.30) +
                (sessionsNorm * 0.10) +
                (uptimeNorm * 0.10)

            // Prefer UDP configs over TCP
            val udpMultiplier = if (server.protocol == "UDP") 1.15 else 1.0
            val finalScore = (baseScore * udpMultiplier * 10_000.0).toLong()
            server.copy(score = finalScore)
        }

        val sorted = scored.sortedWith(
            compareByDescending<VpnServer> { it.protocol == "UDP" }
                .thenByDescending { it.score }
        )
        val fastCutoffIndex = (sorted.size * 0.25).toInt().coerceAtLeast(1).coerceAtMost(sorted.size)
        return sorted.mapIndexed { index, server ->
            server.copy(isFast = index < fastCutoffIndex)
        }
    }

    private fun isLikelyValidBase64(data: String): Boolean {
        if (data.length < 32) return false
        return runCatching {
            val decoded = Base64.decode(data, Base64.DEFAULT)
            val text = String(decoded, Charsets.UTF_8)
            text.contains("remote ") || text.contains("client")
        }.getOrDefault(false)
    }
}
