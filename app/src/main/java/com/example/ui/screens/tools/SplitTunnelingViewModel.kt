package com.example.ui.screens.tools

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.prefs.UserPreferencesRepository
import com.example.data.repository.InstalledAppsRepository
import com.example.domain.model.AppInfoItem
import com.example.domain.model.SplitTunnelMode
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SplitTunnelingUiState(
    val apps: List<AppInfoItem> = emptyList(),
    val mode: SplitTunnelMode = SplitTunnelMode.BYPASS_SELECTED,
    val searchQuery: String = "",
    val isLoading: Boolean = true
)

sealed interface SplitTunnelingEvent {
    data class SearchChanged(val query: String) : SplitTunnelingEvent
    data class ModeChanged(val mode: SplitTunnelMode) : SplitTunnelingEvent
    data class ToggleApp(val packageName: String) : SplitTunnelingEvent
    data object SelectAll : SplitTunnelingEvent
    data object ClearAll : SplitTunnelingEvent
}

@HiltViewModel
class SplitTunnelingViewModel @Inject constructor(
    private val installedAppsRepository: InstalledAppsRepository,
    private val preferencesRepository: UserPreferencesRepository
) : ViewModel() {

    private val _rawApps = MutableStateFlow<List<AppInfoItem>>(emptyList())
    private val _searchQuery = MutableStateFlow("")
    private val _isLoading = MutableStateFlow(true)

    val uiState: StateFlow<SplitTunnelingUiState> = combine(
        _rawApps,
        _searchQuery,
        _isLoading,
        preferencesRepository.preferencesFlow
    ) { rawApps, query, loading, prefs ->
        val selected = prefs.splitTunnelPackages
        val mapped = rawApps.map { it.copy(isSelected = selected.contains(it.packageName)) }
        val filtered = if (query.isBlank()) mapped else {
            val q = query.trim().lowercase()
            mapped.filter { it.appName.lowercase().contains(q) || it.packageName.lowercase().contains(q) }
        }
        SplitTunnelingUiState(
            apps = filtered,
            mode = prefs.splitTunnelMode,
            searchQuery = query,
            isLoading = loading
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SplitTunnelingUiState())

    init {
        viewModelScope.launch {
            val prefs = preferencesRepository.preferencesFlow.first()
            _rawApps.value = installedAppsRepository.loadLauncherApps(prefs.splitTunnelPackages)
            _isLoading.value = false
        }
    }

    fun onEvent(event: SplitTunnelingEvent) {
        when (event) {
            is SplitTunnelingEvent.SearchChanged -> _searchQuery.value = event.query
            is SplitTunnelingEvent.ModeChanged -> viewModelScope.launch {
                preferencesRepository.setSplitTunnelMode(event.mode)
            }
            is SplitTunnelingEvent.ToggleApp -> viewModelScope.launch {
                val current = preferencesRepository.preferencesFlow.first().splitTunnelPackages.toMutableSet()
                if (!current.add(event.packageName)) {
                    current.remove(event.packageName)
                }
                preferencesRepository.setSplitTunnelPackages(current)
            }
            SplitTunnelingEvent.SelectAll -> viewModelScope.launch {
                val all = _rawApps.value.map { it.packageName }.toSet()
                preferencesRepository.setSplitTunnelPackages(all)
            }
            SplitTunnelingEvent.ClearAll -> viewModelScope.launch {
                preferencesRepository.setSplitTunnelPackages(emptySet())
            }
        }
    }
}
