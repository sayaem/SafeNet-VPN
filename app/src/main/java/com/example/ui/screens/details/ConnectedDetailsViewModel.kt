package com.example.ui.screens.details

import android.app.Activity
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ads.AdManager
import com.example.domain.model.TrafficStats
import com.example.domain.model.VpnConnectionState
import com.example.vpn.engine.VpnEngineManager
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ConnectedDetailsUiState(
    val connectionState: VpnConnectionState = VpnConnectionState.Disconnected,
    val trafficStats: TrafficStats = TrafficStats(),
    val elapsedSeconds: Long = 0L
)

sealed interface ConnectedDetailsEvent {
    data object Disconnect : ConnectedDetailsEvent
}

sealed interface ConnectedDetailsEffect {
    data object NavigateBack : ConnectedDetailsEffect
}

@HiltViewModel
class ConnectedDetailsViewModel @Inject constructor(
    private val vpnEngineManager: VpnEngineManager,
    private val adManager: AdManager
) : ViewModel() {

    private val _elapsedSeconds = MutableStateFlow(0L)
    private val _effect = MutableSharedFlow<ConnectedDetailsEffect>()
    val effect: SharedFlow<ConnectedDetailsEffect> = _effect.asSharedFlow()

    val uiState: StateFlow<ConnectedDetailsUiState> = combine(
        vpnEngineManager.state,
        vpnEngineManager.trafficStats,
        _elapsedSeconds
    ) { state, stats, sec ->
        ConnectedDetailsUiState(state, stats, sec)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ConnectedDetailsUiState())

    init {
        viewModelScope.launch {
            while (true) {
                val cur = vpnEngineManager.state.value
                _elapsedSeconds.value = if (cur is VpnConnectionState.Connected) {
                    ((System.currentTimeMillis() - cur.connectedAtMillis) / 1000L).coerceAtLeast(0L)
                } else 0L
                delay(1000L)
            }
        }
    }

    fun onEvent(event: ConnectedDetailsEvent, activity: Activity?) {
        when (event) {
            ConnectedDetailsEvent.Disconnect -> viewModelScope.launch {
                vpnEngineManager.disconnect()
                activity?.let { adManager.maybeShowDisconnectInterstitial(it) }
                _effect.emit(ConnectedDetailsEffect.NavigateBack)
            }
        }
    }
}
