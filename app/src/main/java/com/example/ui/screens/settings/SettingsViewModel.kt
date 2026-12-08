package com.example.ui.screens.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.prefs.UserPreferences
import com.example.data.local.prefs.UserPreferencesRepository
import com.example.data.repository.ServerRepository
import com.example.data.repository.SpeedTestRepository
import com.example.data.repository.UsageRepository
import com.example.domain.model.DnsPreset
import com.example.domain.model.ThemeMode
import com.example.domain.model.VpnProtocol
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface SettingsEvent {
    data class SetKillSwitch(val enabled: Boolean) : SettingsEvent
    data class SetAutoReconnect(val enabled: Boolean) : SettingsEvent
    data class SetAutoConnectWifi(val enabled: Boolean) : SettingsEvent
    data class SetProtocol(val protocol: VpnProtocol) : SettingsEvent
    data class SetDnsPreset(val preset: DnsPreset) : SettingsEvent
    data class SetCustomDns(val primary: String, val secondary: String) : SettingsEvent
    data class SetThemeMode(val mode: ThemeMode) : SettingsEvent
    data class SetNotifications(val enabled: Boolean) : SettingsEvent
    data class SetLanguage(val label: String) : SettingsEvent
    data object ClearCache : SettingsEvent
}

sealed interface SettingsEffect {
    data class ShowMessage(val message: String) : SettingsEffect
}

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val preferencesRepository: UserPreferencesRepository,
    private val serverRepository: ServerRepository,
    private val usageRepository: UsageRepository,
    private val speedTestRepository: SpeedTestRepository
) : ViewModel() {

    val preferences: StateFlow<UserPreferences> = preferencesRepository.preferencesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UserPreferences())

    private val _effect = MutableSharedFlow<SettingsEffect>()
    val effect: SharedFlow<SettingsEffect> = _effect.asSharedFlow()

    fun onEvent(event: SettingsEvent) {
        viewModelScope.launch {
            when (event) {
                is SettingsEvent.SetKillSwitch -> preferencesRepository.setKillSwitch(event.enabled)
                is SettingsEvent.SetAutoReconnect -> preferencesRepository.setAutoReconnect(event.enabled)
                is SettingsEvent.SetAutoConnectWifi -> preferencesRepository.setAutoConnectUntrustedWifi(event.enabled)
                is SettingsEvent.SetProtocol -> preferencesRepository.setProtocol(event.protocol)
                is SettingsEvent.SetDnsPreset -> preferencesRepository.setDnsPreset(event.preset)
                is SettingsEvent.SetCustomDns -> {
                    preferencesRepository.setDnsPreset(DnsPreset.CUSTOM)
                    preferencesRepository.setCustomDns(event.primary, event.secondary)
                }
                is SettingsEvent.SetThemeMode -> preferencesRepository.setThemeMode(event.mode)
                is SettingsEvent.SetNotifications -> preferencesRepository.setNotificationsEnabled(event.enabled)
                is SettingsEvent.SetLanguage -> preferencesRepository.setLanguageLabel(event.label)
                SettingsEvent.ClearCache -> {
                    serverRepository.clearCachedServers()
                    usageRepository.clearHistory()
                    speedTestRepository.clearHistory()
                    _effect.emit(SettingsEffect.ShowMessage("Cache and history cleared."))
                }
            }
        }
    }
}
