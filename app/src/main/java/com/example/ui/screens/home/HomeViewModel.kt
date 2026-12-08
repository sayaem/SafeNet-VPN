package com.example.ui.screens.home

import android.app.Activity
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ads.AdManager
import com.example.data.local.prefs.UserPreferences
import com.example.data.local.prefs.UserPreferencesRepository
import com.example.data.repository.ServerRepository
import com.example.domain.model.AdBlockerLevel
import com.example.domain.model.PublicIpInfo
import com.example.domain.model.TrafficStats
import com.example.domain.model.VpnConnectionState
import com.example.domain.model.VpnServer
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
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface HomeDialogState {
    data object None : HomeDialogState
    data object PrivacyNotice : HomeDialogState
    data class PrivateDnsDetected(val serverName: String?) : HomeDialogState
    data object VpnPermissionRationale : HomeDialogState
    data object NotificationPermissionRationale : HomeDialogState
    data class ConnectionError(val title: String, val message: String) : HomeDialogState
}

data class HomeUiState(
    val connectionState: VpnConnectionState = VpnConnectionState.Disconnected,
    val trafficStats: TrafficStats = TrafficStats(),
    val selectedServer: VpnServer? = null,
    val publicIpInfo: PublicIpInfo = PublicIpInfo(),
    val elapsedSeconds: Long = 0L,
    val preferences: UserPreferences = UserPreferences(),
    val isFetchingServers: Boolean = false,
    val dialogState: HomeDialogState = HomeDialogState.None
)

sealed interface HomeEvent {
    data object ConnectButtonTapped : HomeEvent
    data object AcceptPrivacyNotice : HomeEvent
    data object DismissDialog : HomeEvent
    data object OpenPrivateDnsSettings : HomeEvent
    data object ProceedVpnPermission : HomeEvent
    data object VpnPermissionGranted : HomeEvent
    data object VpnPermissionDenied : HomeEvent
    data class ToggleAdBlocker(val enabled: Boolean) : HomeEvent
    data class ToggleKillSwitch(val enabled: Boolean) : HomeEvent
    data object RefreshPublicIp : HomeEvent
    data object RetryConnect : HomeEvent
    data object SwitchSlowServer : HomeEvent
}

sealed interface HomeEffect {
    data object RequestVpnPermission : HomeEffect
    data object RequestNotificationPermission : HomeEffect
    data object OpenServerList : HomeEffect
    data object OpenWirelessSettings : HomeEffect
    data class ShowDisconnectAd(val placeholder: Boolean = false) : HomeEffect
}

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val vpnEngineManager: VpnEngineManager,
    private val serverRepository: ServerRepository,
    private val preferencesRepository: UserPreferencesRepository,
    private val adManager: AdManager
) : ViewModel() {

    private val _publicIpInfo = MutableStateFlow(PublicIpInfo())
    private val _elapsedSeconds = MutableStateFlow(0L)
    private val _isFetchingServers = MutableStateFlow(false)
    private val _dialogState = MutableStateFlow<HomeDialogState>(HomeDialogState.None)

    private val _effect = MutableSharedFlow<HomeEffect>()
    val effect: SharedFlow<HomeEffect> = _effect.asSharedFlow()

    val uiState: StateFlow<HomeUiState> = combine(
        vpnEngineManager.state,
        vpnEngineManager.trafficStats,
        serverRepository.allServers,
        preferencesRepository.preferencesFlow,
        combine(_publicIpInfo, _elapsedSeconds, _isFetchingServers, _dialogState) { ip, sec, fetching, dlg ->
            Quadruple(ip, sec, fetching, dlg)
        }
    ) { connState, stats, servers, prefs, extras ->
        val chosen = prefs.selectedServerIp?.let { ip -> servers.firstOrNull { it.ip == ip } }
            ?: servers.firstOrNull()
        HomeUiState(
            connectionState = connState,
            trafficStats = stats,
            selectedServer = chosen,
            publicIpInfo = extras.first,
            elapsedSeconds = extras.second,
            preferences = prefs,
            isFetchingServers = extras.third,
            dialogState = extras.fourth
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = HomeUiState()
    )

    init {
        refreshIpAndBootstrapServers()
        observeConnectionTimerAndIp()
    }

    private fun refreshIpAndBootstrapServers() {
        viewModelScope.launch {
            _publicIpInfo.value = serverRepository.fetchPublicIp()
            val cached = serverRepository.allServers.first()
            if (cached.isEmpty()) {
                _isFetchingServers.value = true
                serverRepository.refreshServers()
                _isFetchingServers.value = false
            }
        }
    }

    private fun observeConnectionTimerAndIp() {
        viewModelScope.launch {
            vpnEngineManager.state.collect { state ->
                when (state) {
                    is VpnConnectionState.Connected -> {
                        launch {
                            delay(800L)
                            _publicIpInfo.value = serverRepository.fetchPublicIp()
                        }
                        while (vpnEngineManager.state.value is VpnConnectionState.Connected) {
                            val current = vpnEngineManager.state.value as? VpnConnectionState.Connected ?: break
                            _elapsedSeconds.value = ((System.currentTimeMillis() - current.connectedAtMillis) / 1000L).coerceAtLeast(0L)
                            delay(1000L)
                        }
                    }
                    is VpnConnectionState.Disconnected -> {
                        _elapsedSeconds.value = 0L
                        _publicIpInfo.value = serverRepository.fetchPublicIp()
                    }
                    is VpnConnectionState.Error -> {
                        _elapsedSeconds.value = 0L
                        _dialogState.value = HomeDialogState.ConnectionError(
                            title = "Connection Failed",
                            message = state.message
                        )
                    }
                    else -> Unit
                }
            }
        }
    }

    fun onEvent(event: HomeEvent, hasVpnConsent: Boolean = false, shouldAskNotifPermission: Boolean = false) {
        when (event) {
            HomeEvent.ConnectButtonTapped -> handleConnectTap(hasVpnConsent, shouldAskNotifPermission)
            HomeEvent.AcceptPrivacyNotice -> viewModelScope.launch {
                preferencesRepository.setPrivacyNoticeAccepted(true)
                _dialogState.value = HomeDialogState.None
                val privateDns = vpnEngineManager.checkPrivateDns()
                if (privateDns.isStrictMode) {
                    _dialogState.value = HomeDialogState.PrivateDnsDetected(privateDns.serverName)
                } else if (!hasVpnConsent) {
                    _dialogState.value = HomeDialogState.VpnPermissionRationale
                } else {
                    startConnectFlow()
                }
            }
            HomeEvent.DismissDialog -> _dialogState.value = HomeDialogState.None
            HomeEvent.OpenPrivateDnsSettings -> viewModelScope.launch {
                _dialogState.value = HomeDialogState.None
                _effect.emit(HomeEffect.OpenWirelessSettings)
            }
            HomeEvent.ProceedVpnPermission -> viewModelScope.launch {
                _dialogState.value = HomeDialogState.None
                _effect.emit(HomeEffect.RequestVpnPermission)
            }
            HomeEvent.VpnPermissionGranted -> viewModelScope.launch {
                if (shouldAskNotifPermission) {
                    _effect.emit(HomeEffect.RequestNotificationPermission)
                }
                startConnectFlow()
            }
            HomeEvent.VpnPermissionDenied -> {
                _dialogState.value = HomeDialogState.ConnectionError(
                    title = "VPN Permission Required",
                    message = "SafeNet VPN needs Android VPN permission to create an encrypted network tunnel."
                )
            }
            is HomeEvent.ToggleAdBlocker -> viewModelScope.launch {
                val next = if (event.enabled) AdBlockerLevel.ADS_AND_TRACKERS else AdBlockerLevel.OFF
                preferencesRepository.setAdBlockerLevel(next)
            }
            is HomeEvent.ToggleKillSwitch -> viewModelScope.launch {
                preferencesRepository.setKillSwitch(event.enabled)
            }
            HomeEvent.RefreshPublicIp -> viewModelScope.launch {
                _publicIpInfo.value = serverRepository.fetchPublicIp()
            }
            HomeEvent.RetryConnect -> viewModelScope.launch {
                _dialogState.value = HomeDialogState.None
                startConnectFlow()
            }
            HomeEvent.SwitchSlowServer -> viewModelScope.launch {
                vpnEngineManager.switchToNextBestServer()
            }
        }
    }

    private fun handleConnectTap(hasVpnConsent: Boolean, shouldAskNotifPermission: Boolean) {
        viewModelScope.launch {
            val currentState = vpnEngineManager.state.value
            if (currentState is VpnConnectionState.Connected ||
                currentState is VpnConnectionState.Connecting ||
                currentState is VpnConnectionState.Reconnecting
            ) {
                vpnEngineManager.disconnect()
                _effect.emit(HomeEffect.ShowDisconnectAd())
                return@launch
            }

            val prefs = preferencesRepository.preferencesFlow.first()
            if (!prefs.privacyNoticeAccepted) {
                _dialogState.value = HomeDialogState.PrivacyNotice
                return@launch
            }

            val privateDns = vpnEngineManager.checkPrivateDns()
            if (privateDns.isStrictMode) {
                _dialogState.value = HomeDialogState.PrivateDnsDetected(privateDns.serverName)
                return@launch
            }

            if (!hasVpnConsent) {
                _dialogState.value = HomeDialogState.VpnPermissionRationale
                return@launch
            }

            if (shouldAskNotifPermission) {
                _effect.emit(HomeEffect.RequestNotificationPermission)
            }
            startConnectFlow()
        }
    }

    private suspend fun startConnectFlow() {
        var target = uiState.value.selectedServer
        if (target == null) {
            _isFetchingServers.value = true
            val result = serverRepository.refreshServers()
            _isFetchingServers.value = false
            target = result.getOrNull()?.firstOrNull()
            if (target == null) {
                _dialogState.value = HomeDialogState.ConnectionError(
                    title = "No Servers Available",
                    message = result.exceptionOrNull()?.localizedMessage
                        ?: "Check your internet connection and pull down on the Server List to load relays."
                )
                return
            }
        }
        vpnEngineManager.connect(target)
    }

    fun showDisconnectInterstitial(activity: Activity) {
        adManager.maybeShowDisconnectInterstitial(activity)
    }
}

private data class Quadruple<A, B, C, D>(
    val first: A,
    val second: B,
    val third: C,
    val fourth: D
)
