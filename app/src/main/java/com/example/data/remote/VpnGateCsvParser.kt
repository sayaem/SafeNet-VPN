package com.example.data.remote

import android.util.Base64
import com.example.domain.model.VpnServer
import java.io.BufferedReader
import java.io.StringReader

/**
 * Parses the VPN Gate CSV feed returned from https://www.vpngate.net/api/iphone/.
 * Format:
 * *vpn_servers
 * #HostName,IP,Score,Ping,Speed,CountryLong,CountryShort,NumVpnSessions,Uptime,TotalUsers,TotalTraffic,LogType,Operator,Message,OpenVPN_ConfigData_Base64
 * ...
 * *
 */
object VpnGateCsvParser {

    fun parse(csvContent: String): List<VpnServer> {
        val rawServers = mutableListOf<VpnServer>()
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

                // VPN Gate rows contain 15 comma-separated fields; base64 data has no commas
                val cols = trimmed.split(",", limit = 15)
                if (cols.size < 15) continue

                val hostName = cols[0].trim()
                val ip = cols[1].trim()
                val score = cols[2].trim().toLongOrNull() ?: 0L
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

                rawServers += VpnServer(
                    ip = ip,
                    hostName = hostName.ifEmpty { "vpngate-$ip" },
                    score = score,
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
                    ovpnConfigBase64 = base64Config
                )
            }
        }

        if (rawServers.isEmpty()) return emptyList()

        val sorted = rawServers.sortedByDescending { it.score }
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
