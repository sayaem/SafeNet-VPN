package com.example.ui.screens.tools

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.repository.SpeedTestPhase
import com.example.data.repository.SpeedTestRepository
import com.example.domain.model.SpeedTestResult
import com.example.domain.model.VpnConnectionState
import com.example.vpn.engine.VpnEngineManager
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SpeedTestUiState(
    val isRunning: Boolean = false,
    val phase: SpeedTestPhase = SpeedTestPhase.IDLE,
    val liveMbps: Double = 0.0,
    val progressFraction: Float = 0f,
    val pingMs: Int = 0,
    val downloadMbps: Double = 0.0,
    val uploadMbps: Double = 0.0,
    val errorMessage: String? = null,
    val history: List<SpeedTestResult> = emptyList()
)

sealed interface SpeedTestEvent {
    data object StartTest : SpeedTestEvent
    data object ClearHistory : SpeedTestEvent
}

@HiltViewModel
class SpeedTestViewModel @Inject constructor(
    private val speedTestRepository: SpeedTestRepository,
    private val vpnEngineManager: VpnEngineManager
) : ViewModel() {

    private val _running = MutableStateFlow(false)
    private val _phase = MutableStateFlow(SpeedTestPhase.IDLE)
    private val _liveMbps = MutableStateFlow(0.0)
    private val _progress = MutableStateFlow(0f)
    private val _ping = MutableStateFlow(0)
    private val _dl = MutableStateFlow(0.0)
    private val _ul = MutableStateFlow(0.0)
    private val _err = MutableStateFlow<String?>(null)

    val uiState: StateFlow<SpeedTestUiState> = combine(
        combine(_running, _phase, _liveMbps, _progress) { r, ph, mbps, prog -> Tuple4(r, ph, mbps, prog) },
        combine(_ping, _dl, _ul, _err) { p, dl, ul, er -> Tuple4(p, dl, ul, er) },
        speedTestRepository.history
    ) { a, b, history ->
        SpeedTestUiState(
            isRunning = a.first,
            phase = a.second,
            liveMbps = a.third,
            progressFraction = a.fourth,
            pingMs = b.first,
            downloadMbps = b.second,
            uploadMbps = b.third,
            errorMessage = b.fourth,
            history = history
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SpeedTestUiState())

    fun onEvent(event: SpeedTestEvent) {
        when (event) {
            SpeedTestEvent.StartTest -> runTest()
            SpeedTestEvent.ClearHistory -> viewModelScope.launch { speedTestRepository.clearHistory() }
        }
    }

    private fun runTest() {
        if (_running.value) return
        viewModelScope.launch {
            _running.value = true
            _err.value = null
            _dl.value = 0.0
            _ul.value = 0.0
            _ping.value = 0

            val conn = vpnEngineManager.state.value
            val viaVpn = conn is VpnConnectionState.Connected
            val label = if (conn is VpnConnectionState.Connected) conn.server.countryLong else "Direct Network"

            val res = speedTestRepository.runSpeedTest(viaVpn, label) { p ->
                _phase.value = p.phase
                _liveMbps.value = p.liveMbps
                _ping.value = p.pingMs
                _progress.value = p.progressFraction
                if (p.phase == SpeedTestPhase.DOWNLOAD) _dl.value = p.liveMbps
                if (p.phase == SpeedTestPhase.UPLOAD) _ul.value = p.liveMbps
            }

            res.onSuccess { finalResult ->
                _dl.value = finalResult.downloadMbps
                _ul.value = finalResult.uploadMbps
                _ping.value = finalResult.pingMs
                _liveMbps.value = finalResult.downloadMbps
                _phase.value = SpeedTestPhase.COMPLETE
            }.onFailure { err ->
                _err.value = err.localizedMessage ?: "Speed test failed. Verify internet connectivity."
                _phase.value = SpeedTestPhase.IDLE
            }
            _running.value = false
        }
    }
}

private data class Tuple4<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)
