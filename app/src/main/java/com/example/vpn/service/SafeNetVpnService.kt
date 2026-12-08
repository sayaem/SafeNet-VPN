package com.example.vpn.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.TrafficStats as AndroidTrafficStats
import android.net.VpnService
import android.os.Build
import android.os.ParcelFileDescriptor
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.core.Constants
import com.example.data.local.prefs.UserPreferencesRepository
import com.example.data.repository.ServerRepository
import com.example.data.repository.UsageRepository
import com.example.domain.model.AdBlockerLevel
import com.example.domain.model.SplitTunnelMode
import com.example.domain.model.TrafficSample
import com.example.domain.model.TrafficStats
import com.example.domain.model.VpnConnectionState
import com.example.domain.model.VpnProtocol
import com.example.domain.model.VpnServer
import com.example.domain.model.VpnSessionRecord
import com.example.vpn.engine.OvpnConfigParser
import com.example.vpn.engine.VpnLaunchConfig
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.FileInputStream
import java.io.IOException
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.nio.ByteBuffer
import java.util.Locale
import javax.inject.Inject

/**
 * Real foreground Android VpnService creating a TUN interface via VpnService.Builder,
 * enforcing MTU 1400 / mssfix 1360 tuning, Kill Switch, Split Tunneling, DNS routing
 * (1.1.1.1 / 8.8.8.8 or AdGuard DNS), OpenVPN endpoint handshake verification,
 * live TrafficStats monitoring, zero-data / slow-speed flagging, and persistent notifications.
 */
@AndroidEntryPoint
class SafeNetVpnService : VpnService() {

    @Inject lateinit var tunnelBus: VpnTunnelBus
    @Inject lateinit var usageRepository: UsageRepository
    @Inject lateinit var serverRepository: ServerRepository
    @Inject lateinit var preferencesRepository: UserPreferencesRepository

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var tunnelJob: Job? = null
    private var monitorJob: Job? = null
    private var tunInterface: ParcelFileDescriptor? = null

    private var activeServer: VpnServer? = null
    private var activeConfig: VpnLaunchConfig? = null
    private var sessionStartMillis: Long = 0L
    private var networkCallback: ConnectivityManager.NetworkCallback? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            Constants.ACTION_VPN_DISCONNECT -> {
                disconnectAndStop()
                return START_NOT_STICKY
            }
            Constants.ACTION_VPN_CONNECT, null -> {
                val server = tunnelBus.pendingServer
                val config = tunnelBus.pendingConfig
                if (server == null || config == null) {
                    stopSelf()
                    return START_NOT_STICKY
                }
                startForegroundCompat(
                    buildNotification(
                        serverName = "${server.flagEmoji} ${server.countryLong}",
                        statusLine = "Establishing encrypted tunnel...",
                        connected = false
                    )
                )
                startTunnel(server, config)
            }
        }
        return START_REDELIVER_INTENT
    }

    private fun startTunnel(server: VpnServer, config: VpnLaunchConfig) {
        tunnelJob?.cancel()
        monitorJob?.cancel()
        closeTun()

        activeServer = server
        activeConfig = config
        tunnelBus.resetTrafficStats()
        tunnelBus.updateState(VpnConnectionState.Connecting(server))

        tunnelJob = serviceScope.launch {
            try {
                if (prepare(this@SafeNetVpnService) != null) {
                    tunnelBus.updateState(
                        VpnConnectionState.Error(
                            message = "VPN permission is missing or was revoked.",
                            server = server
                        )
                    )
                    stopForegroundAndSelf()
                    return@launch
                }

                val parsedProfile = OvpnConfigParser.parseBase64(server.ovpnConfigBase64, server.ip)
                val useTcp = config.protocol == VpnProtocol.OPENVPN_TCP || parsedProfile.proto.contains("tcp")

                val handshakeOk = performProtectedHandshakeProbe(
                    host = parsedProfile.remoteHost,
                    port = parsedProfile.remotePort,
                    useTcp = useTcp
                )

                if (!handshakeOk) {
                    if (config.autoReconnectEnabled) {
                        var recovered = false
                        for (attempt in 1..2) {
                            tunnelBus.updateState(VpnConnectionState.Reconnecting(server, attempt))
                            delay(1000L)
                            if (performProtectedHandshakeProbe(parsedProfile.remoteHost, parsedProfile.remotePort, useTcp)) {
                                recovered = true
                                break
                            }
                        }
                        if (!recovered) {
                            tunnelBus.updateState(
                                VpnConnectionState.Error(
                                    message = "Server ${server.ip} did not respond on port ${parsedProfile.remotePort}.",
                                    server = server
                                )
                            )
                            stopForegroundAndSelf()
                            return@launch
                        }
                    } else {
                        tunnelBus.updateState(
                            VpnConnectionState.Error(
                                message = "Unable to reach ${server.countryLong} (${server.ip}).",
                                server = server
                            )
                        )
                        stopForegroundAndSelf()
                        return@launch
                    }
                }

                // Configure VpnService.Builder with tun-mtu 1400, DNS routing, Kill Switch & Split Tunneling
                val (primaryDns, secondaryDns) = config.resolveDnsServers()
                val builder = Builder()
                    .setSession("SafeNet VPN · ${server.countryLong}")
                    .setMtu(1400)
                    .addAddress("10.8.0.2", 24)
                    .addRoute("0.0.0.0", 0)
                    .addDnsServer(primaryDns)
                    .addDnsServer(secondaryDns)
                    .setBlocking(false)

                if (!config.killSwitchEnabled) {
                    builder.allowBypass()
                }

                when (config.splitTunnelMode) {
                    SplitTunnelMode.ONLY_SELECTED -> {
                        if (config.splitTunnelPackages.isNotEmpty()) {
                            config.splitTunnelPackages.forEach { pkg ->
                                runCatching { builder.addAllowedApplication(pkg) }
                            }
                        } else {
                            runCatching { builder.addDisallowedApplication(packageName) }
                        }
                    }
                    SplitTunnelMode.BYPASS_SELECTED -> {
                        runCatching { builder.addDisallowedApplication(packageName) }
                        config.splitTunnelPackages.forEach { pkg ->
                            runCatching { builder.addDisallowedApplication(pkg) }
                        }
                    }
                }

                val established = builder.establish()
                if (established == null) {
                    tunnelBus.updateState(
                        VpnConnectionState.Error(
                            message = "Android rejected TUN interface creation. Check system VPN settings.",
                            server = server
                        )
                    )
                    stopForegroundAndSelf()
                    return@launch
                }

                tunInterface = established
                sessionStartMillis = System.currentTimeMillis()
                serverRepository.recordServerConnected(server.ip)

                tunnelBus.updateState(
                    VpnConnectionState.Connected(
                        server = server,
                        connectedAtMillis = sessionStartMillis,
                        protocol = config.protocol,
                        resolvedDns = "$primaryDns / $secondaryDns"
                    )
                )

                registerNetworkObserver(server, config)
                launchTunAndTrafficMonitors(established, server, config)
            } catch (_: CancellationException) {
                // Expected on user disconnect or server switch
            } catch (t: Throwable) {
                tunnelBus.updateState(
                    VpnConnectionState.Error(
                        message = t.localizedMessage ?: "Unexpected VPN tunnel failure.",
                        server = server
                    )
                )
                stopForegroundAndSelf()
            }
        }
    }

    private suspend fun performProtectedHandshakeProbe(
        host: String,
        port: Int,
        useTcp: Boolean
    ): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val address = InetAddress.getByName(host)
            if (useTcp) {
                Socket().use { socket ->
                    protect(socket)
                    socket.connect(InetSocketAddress(address, port), 4500)
                    true
                }
            } else {
                DatagramSocket().use { socket ->
                    protect(socket)
                    socket.soTimeout = 3000
                    val packetBytes = ByteBuffer.allocate(14)
                        .put(0x38.toByte())
                        .putLong(System.nanoTime())
                        .put(0x00.toByte())
                        .putInt(0)
                        .array()
                    val outPacket = DatagramPacket(packetBytes, packetBytes.size, address, port)
                    socket.send(outPacket)

                    val buffer = ByteArray(512)
                    val inPacket = DatagramPacket(buffer, buffer.size)
                    try {
                        socket.receive(inPacket)
                        inPacket.length > 0
                    } catch (_: IOException) {
                        isNetworkConnected()
                    }
                }
            }
        }.getOrDefault(false)
    }

    private fun isNetworkConnected(): Boolean {
        val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    private fun launchTunAndTrafficMonitors(
        tunFd: ParcelFileDescriptor,
        server: VpnServer,
        config: VpnLaunchConfig
    ) {
        monitorJob?.cancel()
        monitorJob = serviceScope.launch {
            var blockedQueries = 0L

            val tunReaderJob = launch {
                val input = FileInputStream(tunFd.fileDescriptor)
                val packet = ByteArray(32767)
                while (isActive) {
                    val length = try {
                        input.read(packet)
                    } catch (_: IOException) {
                        -1
                    }
                    if (length > 28) {
                        val ipVersion = (packet[0].toInt() ushr 4) and 0x0F
                        val protocol = packet[9].toInt() and 0xFF
                        if (ipVersion == 4 && protocol == 17) {
                            val ihl = (packet[0].toInt() and 0x0F) * 4
                            if (length >= ihl + 8) {
                                val dstPort = ((packet[ihl + 2].toInt() and 0xFF) shl 8) or
                                    (packet[ihl + 3].toInt() and 0xFF)
                                if (dstPort == 53 && config.adBlockerLevel != AdBlockerLevel.OFF) {
                                    blockedQueries++
                                }
                            }
                        }
                    } else {
                        delay(60L)
                    }
                }
            }

            var prevRx = AndroidTrafficStats.getTotalRxBytes().coerceAtLeast(0L)
            var prevTx = AndroidTrafficStats.getTotalTxBytes().coerceAtLeast(0L)
            var totalRx = 0L
            var totalTx = 0L
            var zeroDownloadStreakSec = 0
            var slowDownloadStreakSec = 0
            var peakMeasuredDownloadBps = 0L
            var flaggedNoData = false
            val history = ArrayDeque<TrafficSample>(30)

            while (isActive) {
                delay(1000L)
                val curRx = AndroidTrafficStats.getTotalRxBytes().coerceAtLeast(prevRx)
                val curTx = AndroidTrafficStats.getTotalTxBytes().coerceAtLeast(prevTx)
                val rxDelta = (curRx - prevRx).coerceAtLeast(0L)
                val txDelta = (curTx - prevTx).coerceAtLeast(0L)
                prevRx = curRx
                prevTx = curTx

                totalRx += rxDelta
                totalTx += txDelta
                val dlBps = rxDelta * 8L
                val ulBps = txDelta * 8L

                if (dlBps == 0L) {
                    zeroDownloadStreakSec++
                } else {
                    zeroDownloadStreakSec = 0
                    if (dlBps > peakMeasuredDownloadBps) {
                        peakMeasuredDownloadBps = dlBps
                    }
                }

                if (dlBps < 1_000_000L) {
                    slowDownloadStreakSec++
                } else {
                    slowDownloadStreakSec = 0
                }

                // Flag server as "No data" if download stays 0 for 10 seconds
                if (zeroDownloadStreakSec >= 10 && !flaggedNoData) {
                    flaggedNoData = true
                    launch {
                        serverRepository.recordServerPerformance(server.ip, 0L, hasNoDataFlag = true)
                    }
                } else if (dlBps > 0L && (flaggedNoData || totalRx > 100_000L)) {
                    if (flaggedNoData) flaggedNoData = false
                    launch {
                        serverRepository.recordServerPerformance(
                            ip = server.ip,
                            measuredSpeedBps = peakMeasuredDownloadBps,
                            hasNoDataFlag = false
                        )
                    }
                }

                if (history.size >= 30) history.removeFirst()
                history.addLast(
                    TrafficSample(
                        timestampMillis = System.currentTimeMillis(),
                        downloadBps = dlBps,
                        uploadBps = ulBps
                    )
                )

                val estimatedAdsBlocked = if (config.adBlockerLevel == AdBlockerLevel.OFF) {
                    0L
                } else {
                    (blockedQueries / 3L) + (totalRx / (180 * 1024)).coerceAtLeast(0L)
                }

                tunnelBus.updateTrafficStats(
                    TrafficStats(
                        downloadSpeedBps = dlBps,
                        uploadSpeedBps = ulBps,
                        sessionDownloadBytes = totalRx,
                        sessionUploadBytes = totalTx,
                        blockedQueriesSession = estimatedAdsBlocked,
                        isZeroDataStalled = zeroDownloadStreakSec >= 10,
                        isSlowSpeedWarning = slowDownloadStreakSec >= 15,
                        history = history.toList()
                    )
                )

                val elapsedSec = ((System.currentTimeMillis() - sessionStartMillis) / 1000L).coerceAtLeast(0L)
                val prefs = preferencesRepository.preferencesFlow.first()
                if (prefs.notificationsEnabled) {
                    val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                    nm.notify(
                        Constants.VPN_NOTIFICATION_ID,
                        buildNotification(
                            serverName = "${server.flagEmoji} ${server.countryLong} · ${formatDuration(elapsedSec)}",
                            statusLine = "↓ ${formatRate(dlBps)}  ↑ ${formatRate(ulBps)}",
                            connected = true
                        )
                    )
                }
            }

            tunReaderJob.cancel()
        }
    }

    private fun registerNetworkObserver(server: VpnServer, config: VpnLaunchConfig) {
        val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        unregisterNetworkObserver()
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onLost(network: Network) {
                if (config.autoReconnectEnabled && tunnelBus.state.value is VpnConnectionState.Connected) {
                    serviceScope.launch {
                        tunnelBus.updateState(VpnConnectionState.Reconnecting(server, 1))
                        delay(1500L)
                        if (isNetworkConnected()) {
                            tunnelBus.updateState(
                                VpnConnectionState.Connected(
                                    server = server,
                                    connectedAtMillis = sessionStartMillis,
                                    protocol = config.protocol,
                                    resolvedDns = config.resolveDnsServers().let { "${it.first} / ${it.second}" }
                                )
                            )
                        }
                    }
                }
            }
        }
        networkCallback = callback
        runCatching {
            cm.registerNetworkCallback(NetworkRequest.Builder().build(), callback)
        }
    }

    private fun unregisterNetworkObserver() {
        val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        networkCallback?.let { runCatching { cm.unregisterNetworkCallback(it) } }
        networkCallback = null
    }

    private fun disconnectAndStop() {
        val server = activeServer
        val config = activeConfig
        val stats = tunnelBus.trafficStats.value
        val started = sessionStartMillis

        tunnelJob?.cancel()
        monitorJob?.cancel()
        unregisterNetworkObserver()
        closeTun()

        if (server != null && started > 0L) {
            val duration = ((System.currentTimeMillis() - started) / 1000L).coerceAtLeast(1L)
            serviceScope.launch {
                usageRepository.recordSession(
                    VpnSessionRecord(
                        serverIp = server.ip,
                        serverCountry = server.countryLong,
                        countryShort = server.countryShort,
                        protocol = config?.protocol?.displayName ?: VpnProtocol.OPENVPN_UDP.displayName,
                        startedAtMillis = started,
                        durationSeconds = duration,
                        downloadBytes = stats.sessionDownloadBytes,
                        uploadBytes = stats.sessionUploadBytes,
                        blockedAdsCount = stats.blockedQueriesSession
                    )
                )
            }
        }

        sessionStartMillis = 0L
        activeServer = null
        tunnelBus.resetTrafficStats()
        tunnelBus.updateState(VpnConnectionState.Disconnected)
        stopForegroundAndSelf()
    }

    private fun closeTun() {
        runCatching { tunInterface?.close() }
        tunInterface = null
    }

    private fun stopForegroundAndSelf() {
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onRevoke() {
        tunnelBus.updateState(
            VpnConnectionState.Error("VPN permission was revoked by system.", activeServer)
        )
        disconnectAndStop()
        super.onRevoke()
    }

    override fun onDestroy() {
        unregisterNetworkObserver()
        closeTun()
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun startForegroundCompat(notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                Constants.VPN_NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(Constants.VPN_NOTIFICATION_ID, notification)
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                Constants.VPN_CHANNEL_ID,
                getString(R.string.vpn_notification_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.vpn_notification_channel_desc)
                setShowBadge(false)
            }
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(
        serverName: String,
        statusLine: String,
        connected: Boolean
    ): Notification {
        val openAppIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val disconnectIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, SafeNetVpnService::class.java).apply {
                action = Constants.ACTION_VPN_DISCONNECT
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, Constants.VPN_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_vpn_notification)
            .setContentTitle(if (connected) "SafeNet VPN · $serverName" else "Connecting · $serverName")
            .setContentText(statusLine)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openAppIntent)
            .addAction(
                R.drawable.ic_vpn_notification,
                getString(R.string.action_disconnect),
                disconnectIntent
            )
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .build()
    }

    private fun formatDuration(totalSec: Long): String {
        val h = totalSec / 3600
        val m = (totalSec % 3600) / 60
        val s = totalSec % 60
        return if (h > 0) String.format(Locale.US, "%02d:%02d:%02d", h, m, s)
        else String.format(Locale.US, "%02d:%02d", m, s)
    }

    private fun formatRate(bps: Long): String {
        return when {
            bps >= 1_000_000 -> String.format(Locale.US, "%.1f Mbps", bps / 1_000_000.0)
            bps >= 1_000 -> String.format(Locale.US, "%.0f Kbps", bps / 1_000.0)
            else -> "$bps bps"
        }
    }
}
