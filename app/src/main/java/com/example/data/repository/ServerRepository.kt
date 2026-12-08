package com.example.data.repository

import com.example.core.Constants
import com.example.data.local.db.ServerDao
import com.example.data.local.db.ServerEntity
import com.example.data.remote.VpnGateApi
import com.example.data.remote.VpnGateCsvParser
import com.example.domain.model.PublicIpInfo
import com.example.domain.model.VpnServer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.SocketTimeoutException
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ServerRepository @Inject constructor(
    private val vpnGateApi: VpnGateApi,
    private val serverDao: ServerDao
) {
    val allServers: Flow<List<VpnServer>> = serverDao.getAllServers().map { list -> list.map { it.toDomain() } }
    val fastServers: Flow<List<VpnServer>> = serverDao.getFastServers().map { list -> list.map { it.toDomain() } }
    val favoriteServers: Flow<List<VpnServer>> = serverDao.getFavoriteServers().map { list -> list.map { it.toDomain() } }
    val recentServers: Flow<List<VpnServer>> = serverDao.getRecentServers().map { list -> list.map { it.toDomain() } }

    suspend fun getServerByIp(ip: String): VpnServer? = serverDao.getServerByIp(ip)?.toDomain()

    suspend fun getBestServer(): VpnServer? =
        serverDao.getAllServersOnce().firstOrNull()?.toDomain()

    suspend fun refreshServers(): Result<List<VpnServer>> = withContext(Dispatchers.IO) {
        runCatching {
            val csvText = vpnGateApi.fetchVpnGateCsv().use { it.string() }
            val parsed = VpnGateCsvParser.parse(csvText)
            if (parsed.isEmpty()) {
                throw IOException("VPN Gate returned an empty server list.")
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

    suspend fun toggleFavorite(ip: String, currentlyFavorite: Boolean) {
        serverDao.setFavorite(ip, !currentlyFavorite)
    }

    suspend fun recordServerConnected(ip: String) {
        serverDao.updateLastConnected(ip, System.currentTimeMillis())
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
