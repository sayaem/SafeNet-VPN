package com.example.data.local.db

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.domain.model.SpeedTestResult
import com.example.domain.model.VpnServer
import com.example.domain.model.VpnSessionRecord

@Entity(tableName = "vpn_servers")
data class ServerEntity(
    @PrimaryKey val ip: String,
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
    fun toDomain(): VpnServer = VpnServer(
        ip = ip,
        hostName = hostName,
        score = score,
        pingMs = pingMs,
        speedBps = speedBps,
        countryLong = countryLong,
        countryShort = countryShort,
        numVpnSessions = numVpnSessions,
        uptimeMs = uptimeMs,
        totalUsers = totalUsers,
        totalTrafficBytes = totalTrafficBytes,
        logType = logType,
        operator = operator,
        message = message,
        ovpnConfigBase64 = ovpnConfigBase64,
        protocol = protocol,
        measuredSpeedBps = measuredSpeedBps,
        hasNoDataFlag = hasNoDataFlag,
        isFast = isFast,
        isFavorite = isFavorite,
        lastConnectedAt = lastConnectedAt
    )

    companion object {
        fun fromDomain(server: VpnServer): ServerEntity = ServerEntity(
            ip = server.ip,
            hostName = server.hostName,
            score = server.score,
            pingMs = server.pingMs,
            speedBps = server.speedBps,
            countryLong = server.countryLong,
            countryShort = server.countryShort,
            numVpnSessions = server.numVpnSessions,
            uptimeMs = server.uptimeMs,
            totalUsers = server.totalUsers,
            totalTrafficBytes = server.totalTrafficBytes,
            logType = server.logType,
            operator = server.operator,
            message = server.message,
            ovpnConfigBase64 = server.ovpnConfigBase64,
            protocol = server.protocol,
            measuredSpeedBps = server.measuredSpeedBps,
            hasNoDataFlag = server.hasNoDataFlag,
            isFast = server.isFast,
            isFavorite = server.isFavorite,
            lastConnectedAt = server.lastConnectedAt
        )
    }
}

@Entity(tableName = "session_history")
data class SessionHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val serverIp: String,
    val serverCountry: String,
    val countryShort: String,
    val protocol: String,
    val startedAtMillis: Long,
    val durationSeconds: Long,
    val downloadBytes: Long,
    val uploadBytes: Long,
    val blockedAdsCount: Long
) {
    fun toDomain(): VpnSessionRecord = VpnSessionRecord(
        id = id,
        serverIp = serverIp,
        serverCountry = serverCountry,
        countryShort = countryShort,
        protocol = protocol,
        startedAtMillis = startedAtMillis,
        durationSeconds = durationSeconds,
        downloadBytes = downloadBytes,
        uploadBytes = uploadBytes,
        blockedAdsCount = blockedAdsCount
    )
}

@Entity(tableName = "speed_tests")
data class SpeedTestEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val timestampMillis: Long,
    val pingMs: Int,
    val downloadMbps: Double,
    val uploadMbps: Double,
    val viaVpn: Boolean,
    val serverLabel: String
) {
    fun toDomain(): SpeedTestResult = SpeedTestResult(
        id = id,
        timestampMillis = timestampMillis,
        pingMs = pingMs,
        downloadMbps = downloadMbps,
        uploadMbps = uploadMbps,
        viaVpn = viaVpn,
        serverLabel = serverLabel
    )
}
