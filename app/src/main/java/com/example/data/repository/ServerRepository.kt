package com.example.data.repository

import com.example.core.Constants
import com.example.data.local.db.ServerDao
import com.example.data.local.db.ServerEntity
import com.example.data.remote.VpnGateApi
import com.example.data.remote.VpnGateCsvParser
import com.example.domain.model.PublicIpInfo
import com.example.domain.model.VpnServer
import com.example.vpn.engine.OvpnConfigParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.net.InetSocketAddress
import java.net.Socket
import java.net.SocketTimeoutException
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ServerRepository @Inject constructor(
    private val vpnGateApi: VpnGateApi,
    private val serverDao: ServerDao,
    private val okHttpClient: OkHttpClient
) {
    val allServers: Flow<List<VpnServer>> = serverDao.getAllServers().map { list -> list.map { it.toDomain() } }
    val fastServers: Flow<List<VpnServer>> = serverDao.getFastServers().map { list -> list.map { it.toDomain() } }
    val favoriteServers: Flow<List<VpnServer>> = serverDao.getFavoriteServers().map { list -> list.map { it.toDomain() } }
    val recentServers: Flow<List<VpnServer>> = serverDao.getRecentServers().map { list -> list.map { it.toDomain() } }

    suspend fun getServerByIp(ip: String): VpnServer? = serverDao.getServerByIp(ip)?.toDomain()

    suspend fun getAllServersOnce(): List<VpnServer> =
        serverDao.getAllServersOnce().map { it.toDomain() }

    suspend fun getBestServer(): VpnServer? =
        serverDao.getAllServersOnce().firstOrNull()?.toDomain()

    suspend fun refreshServers(): Result<List<VpnServer>> = withContext(Dispatchers.IO) {
        runCatching {
            val csvText = vpnGateApi.fetchVpnGateCsv().use { it.string() }
            val parsed = VpnGateCsvParser.parse(csvText)
            if (parsed.isEmpty()) {
                throw IOException("VPN Gate returned no servers meeting >=5 Mbps and <=300 ms criteria.")
            }
            serverDao.replaceServersPreservingUserFlags(parsed.map { ServerEntity.fromDomain(it) })
            serverDao.getAllServersOnce().map { it.toDomain() }
        }.recoverCatching { throwable ->
            val friendlyMessage = when (throwable) {
                is SocketTimeoutException -> "Connection to VPN Gate timed out. Pull to retry."
                is IOException -> "Network unavailable while reaching VPN Gate."
                else -> throwable.localizedMessage ?: "Failed to load VPN Gate servers."
            }
            throw IOException(friendlyMessage, throwable)
        }
    }

    /**
     * Ping-tests up to [limit] top servers in parallel by measuring TCP connect latency
     * to each server's OpenVPN endpoint (or port 443 fallback) and returns sorted candidates.
     */
    suspend fun pingTopServersInParallel(limit: Int = 8): List<VpnServer> = withContext(Dispatchers.IO) {
        val candidates = serverDao.getAllServersOnce()
            .map { it.toDomain() }
            .filter { !it.hasNoDataFlag }
            .take(limit)
            .ifEmpty { serverDao.getAllServersOnce().map { it.toDomain() }.take(limit) }

        if (candidates.isEmpty()) return@withContext emptyList()

        coroutineScope {
            candidates.map { server ->
                async {
                    val profile = OvpnConfigParser.parseBase64(server.ovpnConfigBase64, server.ip)
                    val startNs = System.nanoTime()
                    val tcpReachable = runCatching {
                        Socket().use { s ->
                            s.connect(InetSocketAddress(profile.remoteHost, profile.remotePort), 1800)
                        }
                        true
                    }.getOrDefault(false)
                    val latencyMs = ((System.nanoTime() - startNs) / 1_000_000L).toInt().coerceAtLeast(1)
                    if (tcpReachable) {
                        server.copy(pingMs = latencyMs) to latencyMs
                    } else {
                        server to (server.pingMs + 500)
                    }
                }
            }.awaitAll()
        }.sortedWith(
            compareBy<Pair<VpnServer, Int>> { it.second }
                .thenByDescending { it.first.protocol == "UDP" }
                .thenByDescending { it.first.score }
        ).map { it.first }
    }

    /**
     * Runs an HTTP 204 connectivity check within 8 seconds after tunnel startup.
     */
    suspend fun runConnectivityCheck(): Boolean = withContext(Dispatchers.IO) {
        val probeClient = okHttpClient.newBuilder()
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(8, TimeUnit.SECONDS)
            .build()
        runCatching {
            val req = Request.Builder().url(Constants.SPEED_TEST_PING_URL).head().build()
            probeClient.newCall(req).execute().use { resp ->
                resp.isSuccessful || resp.code == 204
            }
        }.getOrDefault(false)
    }

    /**
     * Performs a quick small-file download check (~250 KB) to verify real throughput > 1 Mbps.
     * Returns measured speed in bps, or 0L if failed.
     */
    suspend fun runQuickDownloadProbe(): Long = withContext(Dispatchers.IO) {
        val probeClient = okHttpClient.newBuilder()
            .connectTimeout(6, TimeUnit.SECONDS)
            .readTimeout(8, TimeUnit.SECONDS)
            .build()
        runCatching {
            val req = Request.Builder()
                .url("https://speed.cloudflare.com/__down?bytes=250000")
                .get()
                .build()
            val startNs = System.nanoTime()
            var totalBytes = 0L
            probeClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@runCatching 0L
                val body = resp.body ?: return@runCatching 0L
                val buffer = ByteArray(8192)
                val stream = body.byteStream()
                var read: Int
                while (stream.read(buffer).also { read = it } != -1) {
                    totalBytes += read
                }
            }
            val elapsedSec = ((System.nanoTime() - startNs) / 1_000_000_000.0).coerceAtLeast(0.05)
            ((totalBytes * 8.0) / elapsedSec).toLong()
        }.getOrDefault(0L)
    }

    suspend fun toggleFavorite(ip: String, currentlyFavorite: Boolean) {
        serverDao.setFavorite(ip, !currentlyFavorite)
    }

    suspend fun recordServerConnected(ip: String) {
        serverDao.updateLastConnected(ip, System.currentTimeMillis())
    }

    suspend fun recordServerPerformance(ip: String, measuredSpeedBps: Long, hasNoDataFlag: Boolean) {
        serverDao.updateServerPerformance(ip, measuredSpeedBps, hasNoDataFlag)
    }

    suspend fun clearCachedServers() {
        serverDao.clearNonPinnedServers()
    }

    suspend fun fetchPublicIp(): PublicIpInfo = withContext(Dispatchers.IO) {
        runCatching {
            val res = vpnGateApi.fetchPublicIp(Constants.PUBLIC_IP_LOOKUP_URL)
            PublicIpInfo(
                ip = res.ip?.takeIf { it.isNotBlank() } ?: "Unavailable",
                country = res.country?.takeIf { it.isNotBlank() } ?: "Unknown",
                countryCode = res.countryCode.orEmpty(),
                isp = res.connection?.isp.orEmpty()
            )
        }.getOrElse {
            PublicIpInfo(ip = "Offline", country = "No Network", countryCode = "", isp = "")
        }
    }
}
