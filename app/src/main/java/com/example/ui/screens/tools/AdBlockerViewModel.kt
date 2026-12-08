package com.example.ui.screens.tools

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.prefs.UserPreferencesRepository
import com.example.data.repository.UsageRepository
import com.example.domain.model.AdBlockerLevel
import com.example.vpn.engine.VpnEngineManager
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class AdBlockerUiState(
    val level: AdBlockerLevel = AdBlockerLevel.ADS_AND_TRACKERS,
    val sessionBlocked: Long = 0L,
    val lifetimeBlocked: Long = 0L
)

sealed interface AdBlockerEvent {
    data class SelectLevel(val level: AdBlockerLevel) : AdBlockerEvent
}

@HiltViewModel
class AdBlockerViewModel @Inject constructor(
    private val preferencesRepository: UserPreferencesRepository,
    usageRepository: UsageRepository,
    vpnEngineManager: VpnEngineManager
) : ViewModel() {

    val uiState: StateFlow<AdBlockerUiState> = combine(
        preferencesRepository.preferencesFlow,
        usageRepository.totalBlockedAdsFromSessions,
        vpnEngineManager.trafficStats
    ) { prefs, sessionDbTotal, stats ->
        AdBlockerUiState(
            level = prefs.adBlockerLevel,
            sessionBlocked = stats.blockedQueriesSession,
            lifetimeBlocked = maxOf(prefs.totalBlockedAdsEstimate, sessionDbTotal) + stats.blockedQueriesSession
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AdBlockerUiState())

    fun onEvent(event: AdBlockerEvent) {
        when (event) {
            is AdBlockerEvent.SelectLevel -> viewModelScope.launch {
                preferencesRepository.setAdBlockerLevel(event.level)
            }
        }
    }
}
