package com.example.vpn.engine

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import com.example.data.local.prefs.UserPreferencesRepository
import com.example.data.repository.ServerRepository
import com.example.domain.model.PrivateDnsInfo
import com.example.domain.model.TrafficStats
import com.example.domain.model.VpnConnectionState
import com.example.domain.model.VpnProtocol
import com.example.domain.model.VpnServer
import com.example.vpn.service.SafeNetVpnService
import com.example.vpn.service.VpnTunnelBus
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Coordinates protocol engine selection, Private DNS inspection, parallel Auto-Best
 * selection, post-connect connectivity & download verification with auto-switching,
 * and automatic untrusted Wi-Fi protection monitoring.
 */
@Singleton
class VpnEngineManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val openVpnEngine: OpenVpnEngine,
    private val wireGuardEngine: WireGuardEngine,
    private val preferencesRepository: UserPreferencesRepository,
    private val serverRepository: ServerRepository,
    private val privateDnsChecker: PrivateDnsChecker,
    private val tunnelBus: VpnTunnelBus
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var activeConnectJob: Job? = null

    val state: StateFlow<VpnConnectionState> = openVpnEngine.state
    val trafficStats: StateFlow<TrafficStats> = openVpnEngine.trafficStats

    init {
        observeWifiForAutoConnect()
    }

    fun checkPrivateDns(): PrivateDnsInfo = privateDnsChecker.checkPrivateDns()

    private fun activeEngine(protocol: VpnProtocol): VpnEngine = when (protocol) {
        VpnProtocol.OPENVPN_UDP, VpnProtocol.OPENVPN_TCP -> openVpnEngine
        VpnProtocol.WIREGUARD -> wireGuardEngine
    }

    /**
     * Connects to a specific server and runs an 8-second post-connect connectivity check.
     * If connectivity check fails, automatically switches to the next best server (up to 3 attempts).
     */
    suspend fun connect(server: VpnServer) {
        activeConnectJob?.cancel()
        activeConnectJob = scope.launch {
            val allServers = serverRepository.getAllServersOnce()
            val fallbackQueue = listOf(server) + allServers
                .filter { it.ip != server.ip && !it.hasNoDataFlag }
                .take(2)
            connectAcrossCandidates(
                candidates = fallbackQueue,
                maxAttempts = 3,
                verifyDownloadSpeed = false
            )
        }
    }

    /**
     * "Auto (Best Server)": ping-tests the top 8 servers in parallel, connects to the fastest one,
     * runs connectivity + quick download speed probe, and auto-switches up to 4 attempts if
     * download stays below 1 Mbps or 0 bps for 8 seconds.
     */
    suspend fun connectAutoBest() {
        activeConnectJob?.cancel()
        activeConnectJob = scope.launch {
            val placeholder = serverRepository.getBestServer()
            if (placeholder != null) {
                tunnelBus.updateState(
                    VpnConnectionState.Connecting(
                        server = placeholder,
                        statusDetail = "Ping-testing top 8 servers in parallel..."
                    )
                )
            }
            val rankedCandidates = serverRepository.pingTopServersInParallel(limit = 8)
            if (rankedCandidates.isEmpty()) {
                tunnelBus.updateState(
                    VpnConnectionState.Error("No servers available. Pull down to refresh VPN Gate relays.")
                )
                return@launch
            }
            connectAcrossCandidates(
                candidates = rankedCandidates,
                maxAttempts = 4,
                verifyDownloadSpeed = true
            )
        }
    }

    /**
     * Switches to the next fastest non-slow server (triggered by "Slow server? Try another").
     */
    suspend fun switchToNextBestServer() {
        val currentIp = (state.value as? VpnConnectionState.Connected)?.server?.ip
        val ranked = serverRepository.pingTopServersInParallel(limit = 8)
            .filter { it.ip != currentIp }
        if (ranked.isEmpty()) return
        openVpnEngine.disconnect()
        delay(350L)
        activeConnectJob?.cancel()
        activeConnectJob = scope.launch {
            connectAcrossCandidates(
                candidates = ranked,
                maxAttempts = 3,
                verifyDownloadSpeed = true
            )
        }
    }

    private suspend fun connectAcrossCandidates(
        candidates: List<VpnServer>,
        maxAttempts: Int,
        verifyDownloadSpeed: Boolean
    ) {
        val prefs = preferencesRepository.preferencesFlow.first()
        val attemptsList = candidates.take(maxAttempts)
        var lastError = "Failed to verify internet connectivity through VPN servers."

        for ((idx, candidate) in attemptsList.withIndex()) {
            val config = VpnLaunchConfig(
                protocol = prefs.vpnProtocol,
                adBlockerLevel = prefs.adBlockerLevel,
                dnsPreset = prefs.dnsPreset,
                customDnsPrimary = prefs.customDnsPrimary,
                customDnsSecondary = prefs.customDnsSecondary,
                killSwitchEnabled = prefs.killSwitchEnabled,
                autoReconnectEnabled = prefs.autoReconnectEnabled,
                splitTunnelMode = prefs.splitTunnelMode,
                splitTunnelPackages = prefs.splitTunnelPackages
            )
            preferencesRepository.setSelectedServerIp(candidate.ip)
            activeEngine(prefs.vpnProtocol).connect(candidate, config)

            // Wait up to 8 seconds for Connected or Error
            val connectedState = withTimeoutOrNull(8_000L) {
                state.first { it is VpnConnectionState.Connected || it is VpnConnectionState.Error }
            }

            if (connectedState !is VpnConnectionState.Connected) {
                lastError = (connectedState as? VpnConnectionState.Error)?.message
                    ?: "Handshake timed out on ${candidate.countryLong}."
                if (idx < attemptsList.lastIndex) {
                    activeEngine(prefs.vpnProtocol).disconnect()
                    delay(350L)
                }
                continue
            }

            // Post-connect HTTP 204 connectivity check within 8 seconds
            val reachable = serverRepository.runConnectivityCheck()
            if (!reachable) {
                serverRepository.recordServerPerformance(candidate.ip, 0L, hasNoDataFlag = true)
                lastError = "No internet connectivity through ${candidate.countryLong} (${candidate.ip})."
                if (idx < attemptsList.lastIndex) {
                    activeEngine(prefs.vpnProtocol).disconnect()
                    delay(350L)
                    continue
                } else {
                    activeEngine(prefs.vpnProtocol).disconnect()
                    tunnelBus.updateState(VpnConnectionState.Error(lastError, candidate))
                    return
                }
            }

            if (verifyDownloadSpeed) {
                val probeBps = serverRepository.runQuickDownloadProbe()
                if (probeBps > 0L) {
                    serverRepository.recordServerPerformance(candidate.ip, probeBps, hasNoDataFlag = false)
                }
                if (probeBps < 1_000_000L) {
                    // Wait up to 8s checking live traffic stats before switching
                    val recoveredFast = withTimeoutOrNull(8_000L) {
                        trafficStats.first { it.downloadSpeedBps >= 1_000_000L }
                    } != null
                    if (!recoveredFast && idx < attemptsList.lastIndex) {
                        lastError = "${candidate.countryLong} download speed below 1 Mbps."
                        activeEngine(prefs.vpnProtocol).disconnect()
                        delay(350L)
                        continue
                    }
                }
            }
            return
        }

        activeEngine(prefs.vpnProtocol).disconnect()
        tunnelBus.updateState(VpnConnectionState.Error(lastError))
    }

    suspend fun disconnect() {
        activeConnectJob?.cancel()
        val prefs = preferencesRepository.preferencesFlow.first()
        activeEngine(prefs.vpnProtocol).disconnect()
    }

    private fun observeWifiForAutoConnect() {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
        val request = NetworkRequest.Builder()
            .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
            .build()

        runCatching {
            cm.registerNetworkCallback(
                request,
                object : ConnectivityManager.NetworkCallback() {
                    override fun onAvailable(network: Network) {
                        scope.launch {
                            val prefs = preferencesRepository.preferencesFlow.first()
                            if (!prefs.autoConnectUntrustedWifi || !prefs.privacyNoticeAccepted) return@launch
                            if (state.value !is VpnConnectionState.Disconnected) return@launch
                            if (android.net.VpnService.prepare(context) != null) return@launch
                            if (privateDnsChecker.checkPrivateDns().isStrictMode) return@launch
                            val target = prefs.selectedServerIp?.let { serverRepository.getServerByIp(it) }
                                ?: serverRepository.getBestServer()
                                ?: return@launch
                            connect(target)
                        }
                    }
                }
            )
        }
    }
}
