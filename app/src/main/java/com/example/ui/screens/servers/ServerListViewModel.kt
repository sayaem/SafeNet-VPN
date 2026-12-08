package com.example.ui.screens.servers

import android.content.Context
import android.net.VpnService
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.prefs.UserPreferences
import com.example.data.local.prefs.UserPreferencesRepository
import com.example.data.repository.ServerRepository
import com.example.domain.model.VpnServer
import com.example.vpn.engine.VpnEngineManager
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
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

enum class ServerTab(val label: String) {
    ALL("All"),
    FAST("Fast"),
    NEARBY("Nearby"),
    FAVORITES("Favorites"),
    RECENT("Recent")
}

data class ServerListUiState(
    val servers: List<VpnServer> = emptyList(),
    val selectedTab: ServerTab = ServerTab.ALL,
    val searchQuery: String = "",
    val selectedServerIp: String? = null,
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val errorMessage: String? = null,
    val isFastPassActive: Boolean = false
)

sealed interface ServerListEvent {
    data class SelectTab(val tab: ServerTab) : ServerListEvent
    data class SearchChanged(val query: String) : ServerListEvent
    data object Refresh : ServerListEvent
    data class ToggleFavorite(val server: VpnServer) : ServerListEvent
    data class SelectServer(val server: VpnServer) : ServerListEvent
    data object SelectAutoBest : ServerListEvent
}

sealed interface ServerListEffect {
    data object NavigateBackToHome : ServerListEffect
    data object NavigateToPremium : ServerListEffect
    data class ShowMessage(val text: String) : ServerListEffect
}

@HiltViewModel
class ServerListViewModel @Inject constructor(
    @ApplicationContext private val appContext: Context,
    private val serverRepository: ServerRepository,
    private val preferencesRepository: UserPreferencesRepository,
    private val vpnEngineManager: VpnEngineManager
) : ViewModel() {

    private val _selectedTab = MutableStateFlow(ServerTab.ALL)
    private val _searchQuery = MutableStateFlow("")
    private val _isLoading = MutableStateFlow(false)
    private val _isRefreshing = MutableStateFlow(false)
    private val _errorMessage = MutableStateFlow<String?>(null)

    private val _effect = MutableSharedFlow<ServerListEffect>()
    val effect: SharedFlow<ServerListEffect> = _effect.asSharedFlow()

    val uiState: StateFlow<ServerListUiState> = combine(
        serverRepository.allServers,
        serverRepository.fastServers,
        serverRepository.favoriteServers,
        serverRepository.recentServers,
        combine(_selectedTab, _searchQuery, _isLoading, _isRefreshing, _errorMessage) { tab, q, load, ref, err ->
            Tuple5(tab, q, load, ref, err)
        },
        preferencesRepository.preferencesFlow
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val all = values[0] as List<VpnServer>
        @Suppress("UNCHECKED_CAST")
        val fast = values[1] as List<VpnServer>
        @Suppress("UNCHECKED_CAST")
        val favs = values[2] as List<VpnServer>
        @Suppress("UNCHECKED_CAST")
        val recent = values[3] as List<VpnServer>
        @Suppress("UNCHECKED_CAST")
        val uiTuple = values[4] as Tuple5<ServerTab, String, Boolean, Boolean, String?>
        val prefs = values[5] as UserPreferences

        val nearby = all.sortedWith(
            compareByDescending<VpnServer> { it.countryShort.uppercase() in VpnServer.ASIA_NEARBY_CODES }
                .thenBy { it.pingMs }
                .thenByDescending { it.score }
        )

        val baseList = when (uiTuple.first) {
            ServerTab.ALL -> all
            ServerTab.FAST -> fast
            ServerTab.NEARBY -> nearby
            ServerTab.FAVORITES -> favs
            ServerTab.RECENT -> recent
        }
        val query = uiTuple.second.trim().lowercase()
        val filtered = if (query.isEmpty()) {
            baseList
        } else {
            baseList.filter {
                it.countryLong.lowercase().contains(query) ||
                    it.countryShort.lowercase().contains(query) ||
                    it.ip.contains(query) ||
                    it.operator.lowercase().contains(query)
            }
        }

        ServerListUiState(
            servers = filtered,
            selectedTab = uiTuple.first,
            searchQuery = uiTuple.second,
            selectedServerIp = prefs.selectedServerIp,
            isLoading = uiTuple.third && all.isEmpty(),
            isRefreshing = uiTuple.fourth,
            errorMessage = if (all.isEmpty()) uiTuple.fifth else null,
            isFastPassActive = prefs.isFastPassActive
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = ServerListUiState(isLoading = true)
    )

    init {
        viewModelScope.launch {
            val cached = serverRepository.allServers.first()
            if (cached.isEmpty()) {
                refreshInternal(isInitialLoad = true)
            }
        }
    }

    fun onEvent(event: ServerListEvent) {
        when (event) {
            is ServerListEvent.SelectTab -> _selectedTab.value = event.tab
            is ServerListEvent.SearchChanged -> _searchQuery.value = event.query
            ServerListEvent.Refresh -> viewModelScope.launch { refreshInternal(isInitialLoad = false) }
            is ServerListEvent.ToggleFavorite -> viewModelScope.launch {
                serverRepository.toggleFavorite(event.server.ip, event.server.isFavorite)
            }
            is ServerListEvent.SelectServer -> viewModelScope.launch {
                preferencesRepository.setSelectedServerIp(event.server.ip)
                val prefs = preferencesRepository.preferencesFlow.first()
                if (prefs.privacyNoticeAccepted &&
                    !vpnEngineManager.checkPrivateDns().isStrictMode &&
                    VpnService.prepare(appContext) == null
                ) {
                    vpnEngineManager.connect(event.server)
                }
                _effect.emit(ServerListEffect.NavigateBackToHome)
            }
            ServerListEvent.SelectAutoBest -> viewModelScope.launch {
                val prefs = preferencesRepository.preferencesFlow.first()
                if (!prefs.privacyNoticeAccepted || VpnService.prepare(appContext) != null) {
                    val best = serverRepository.getBestServer()
                    if (best != null) {
                        preferencesRepository.setSelectedServerIp(best.ip)
                        _effect.emit(ServerListEffect.NavigateBackToHome)
                    } else {
                        _effect.emit(ServerListEffect.ShowMessage("Pull to refresh servers first."))
                    }
                    return@launch
                }
                if (vpnEngineManager.checkPrivateDns().isStrictMode) {
                    _effect.emit(ServerListEffect.NavigateBackToHome)
                    return@launch
                }
                vpnEngineManager.connectAutoBest()
                _effect.emit(ServerListEffect.NavigateBackToHome)
            }
        }
    }

    private suspend fun refreshInternal(isInitialLoad: Boolean) {
        if (isInitialLoad) _isLoading.value = true else _isRefreshing.value = true
        _errorMessage.value = null
        val res = serverRepository.refreshServers()
        if (res.isFailure) {
            val msg = res.exceptionOrNull()?.localizedMessage ?: "Failed to fetch VPN Gate relays."
            _errorMessage.value = msg
            _effect.emit(ServerListEffect.ShowMessage(msg))
        }
        _isLoading.value = false
        _isRefreshing.value = false
    }
}

private data class Tuple5<A, B, C, D, E>(
    val first: A,
    val second: B,
    val third: C,
    val fourth: D,
    val fifth: E
)
