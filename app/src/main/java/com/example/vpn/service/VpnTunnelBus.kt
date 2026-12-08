package com.example.vpn.service

import com.example.domain.model.TrafficStats
import com.example.domain.model.VpnConnectionState
import com.example.domain.model.VpnServer
import com.example.vpn.engine.VpnLaunchConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Shared reactive state bus between SafeNetVpnService and injected ViewModels/Engines.
 */
@Singleton
class VpnTunnelBus @Inject constructor() {
    private val _state = MutableStateFlow<VpnConnectionState>(VpnConnectionState.Disconnected)
    val state: StateFlow<VpnConnectionState> = _state.asStateFlow()

    private val _trafficStats = MutableStateFlow(TrafficStats())
    val trafficStats: StateFlow<TrafficStats> = _trafficStats.asStateFlow()

    @Volatile
    var pendingServer: VpnServer? = null

    @Volatile
    var pendingConfig: VpnLaunchConfig? = null

    fun updateState(newState: VpnConnectionState) {
        _state.value = newState
    }

    fun updateTrafficStats(stats: TrafficStats) {
        _trafficStats.value = stats
    }

    fun resetTrafficStats() {
        _trafficStats.value = TrafficStats()
    }
}
