package com.example.data.local.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.core.Constants
import com.example.domain.model.AdBlockerLevel
import com.example.domain.model.DnsPreset
import com.example.domain.model.SplitTunnelMode
import com.example.domain.model.ThemeMode
import com.example.domain.model.VpnProtocol
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "safenet_prefs")

data class UserPreferences(
    val onboardingCompleted: Boolean = false,
    val privacyNoticeAccepted: Boolean = false,
    val selectedServerIp: String? = null,
    val killSwitchEnabled: Boolean = true,
    val autoReconnectEnabled: Boolean = true,
    val autoConnectUntrustedWifi: Boolean = false,
    val vpnProtocol: VpnProtocol = VpnProtocol.OPENVPN_UDP,
    val adBlockerLevel: AdBlockerLevel = AdBlockerLevel.ADS_AND_TRACKERS,
    val dnsPreset: DnsPreset = DnsPreset.ADGUARD_DEFAULT,
    val customDnsPrimary: String = Constants.ADGUARD_DNS_PRIMARY,
    val customDnsSecondary: String = Constants.ADGUARD_DNS_SECONDARY,
    val splitTunnelMode: SplitTunnelMode = SplitTunnelMode.BYPASS_SELECTED,
    val splitTunnelPackages: Set<String> = emptySet(),
    val themeMode: ThemeMode = ThemeMode.DARK,
    val notificationsEnabled: Boolean = true,
    val languageLabel: String = "English (Default)",
    val fastPassUnlockedUntilMillis: Long = 0L,
    val lastInterstitialShownMillis: Long = 0L,
    val totalBlockedAdsEstimate: Long = 0L
) {
    val isFastPassActive: Boolean
        get() = fastPassUnlockedUntilMillis > System.currentTimeMillis()
}

@Singleton
class UserPreferencesRepository @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private object Keys {
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val PRIVACY_NOTICE_ACCEPTED = booleanPreferencesKey("privacy_notice_accepted")
        val SELECTED_SERVER_IP = stringPreferencesKey("selected_server_ip")
        val KILL_SWITCH = booleanPreferencesKey("kill_switch")
        val AUTO_RECONNECT = booleanPreferencesKey("auto_reconnect")
        val AUTO_CONNECT_WIFI = booleanPreferencesKey("auto_connect_wifi")
        val VPN_PROTOCOL = stringPreferencesKey("vpn_protocol")
        val AD_BLOCKER_LEVEL = stringPreferencesKey("ad_blocker_level")
        val DNS_PRESET = stringPreferencesKey("dns_preset")
        val CUSTOM_DNS_PRIMARY = stringPreferencesKey("custom_dns_primary")
        val CUSTOM_DNS_SECONDARY = stringPreferencesKey("custom_dns_secondary")
        val SPLIT_TUNNEL_MODE = stringPreferencesKey("split_tunnel_mode")
        val SPLIT_TUNNEL_PACKAGES = stringSetPreferencesKey("split_tunnel_packages")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val NOTIFICATIONS_ENABLED = booleanPreferencesKey("notifications_enabled")
        val LANGUAGE_LABEL = stringPreferencesKey("language_label")
        val FAST_PASS_UNTIL = longPreferencesKey("fast_pass_until")
        val LAST_INTERSTITIAL_MS = longPreferencesKey("last_interstitial_ms")
        val TOTAL_BLOCKED_ADS = longPreferencesKey("total_blocked_ads")
    }

    val preferencesFlow: Flow<UserPreferences> = context.dataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences()) else throw exception
        }
        .map { prefs ->
            UserPreferences(
                onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false,
                privacyNoticeAccepted = prefs[Keys.PRIVACY_NOTICE_ACCEPTED] ?: false,
                selectedServerIp = prefs[Keys.SELECTED_SERVER_IP],
                killSwitchEnabled = prefs[Keys.KILL_SWITCH] ?: true,
                autoReconnectEnabled = prefs[Keys.AUTO_RECONNECT] ?: true,
                autoConnectUntrustedWifi = prefs[Keys.AUTO_CONNECT_WIFI] ?: false,
                vpnProtocol = enumValueOrDefault(prefs[Keys.VPN_PROTOCOL], VpnProtocol.OPENVPN_UDP),
                adBlockerLevel = enumValueOrDefault(prefs[Keys.AD_BLOCKER_LEVEL], AdBlockerLevel.ADS_AND_TRACKERS),
                dnsPreset = enumValueOrDefault(prefs[Keys.DNS_PRESET], DnsPreset.ADGUARD_DEFAULT),
                customDnsPrimary = prefs[Keys.CUSTOM_DNS_PRIMARY] ?: Constants.ADGUARD_DNS_PRIMARY,
                customDnsSecondary = prefs[Keys.CUSTOM_DNS_SECONDARY] ?: Constants.ADGUARD_DNS_SECONDARY,
                splitTunnelMode = enumValueOrDefault(prefs[Keys.SPLIT_TUNNEL_MODE], SplitTunnelMode.BYPASS_SELECTED),
                splitTunnelPackages = prefs[Keys.SPLIT_TUNNEL_PACKAGES] ?: emptySet(),
                themeMode = enumValueOrDefault(prefs[Keys.THEME_MODE], ThemeMode.DARK),
                notificationsEnabled = prefs[Keys.NOTIFICATIONS_ENABLED] ?: true,
                languageLabel = prefs[Keys.LANGUAGE_LABEL] ?: "English (Default)",
                fastPassUnlockedUntilMillis = prefs[Keys.FAST_PASS_UNTIL] ?: 0L,
                lastInterstitialShownMillis = prefs[Keys.LAST_INTERSTITIAL_MS] ?: 0L,
                totalBlockedAdsEstimate = prefs[Keys.TOTAL_BLOCKED_ADS] ?: 0L
            )
        }

    suspend fun setOnboardingCompleted(completed: Boolean) = update { it[Keys.ONBOARDING_COMPLETED] = completed }
    suspend fun setPrivacyNoticeAccepted(accepted: Boolean) = update { it[Keys.PRIVACY_NOTICE_ACCEPTED] = accepted }
    suspend fun setSelectedServerIp(ip: String?) = update {
        if (ip == null) it.remove(Keys.SELECTED_SERVER_IP) else it[Keys.SELECTED_SERVER_IP] = ip
    }
    suspend fun setKillSwitch(enabled: Boolean) = update { it[Keys.KILL_SWITCH] = enabled }
    suspend fun setAutoReconnect(enabled: Boolean) = update { it[Keys.AUTO_RECONNECT] = enabled }
    suspend fun setAutoConnectUntrustedWifi(enabled: Boolean) = update { it[Keys.AUTO_CONNECT_WIFI] = enabled }
    suspend fun setProtocol(protocol: VpnProtocol) = update { it[Keys.VPN_PROTOCOL] = protocol.name }
    suspend fun setAdBlockerLevel(level: AdBlockerLevel) = update { it[Keys.AD_BLOCKER_LEVEL] = level.name }
    suspend fun setDnsPreset(preset: DnsPreset) = update { it[Keys.DNS_PRESET] = preset.name }
    suspend fun setCustomDns(primary: String, secondary: String) = update {
        it[Keys.CUSTOM_DNS_PRIMARY] = primary
        it[Keys.CUSTOM_DNS_SECONDARY] = secondary
    }
    suspend fun setSplitTunnelMode(mode: SplitTunnelMode) = update { it[Keys.SPLIT_TUNNEL_MODE] = mode.name }
    suspend fun setSplitTunnelPackages(packages: Set<String>) = update { it[Keys.SPLIT_TUNNEL_PACKAGES] = packages }
    suspend fun setThemeMode(mode: ThemeMode) = update { it[Keys.THEME_MODE] = mode.name }
    suspend fun setNotificationsEnabled(enabled: Boolean) = update { it[Keys.NOTIFICATIONS_ENABLED] = enabled }
    suspend fun setLanguageLabel(label: String) = update { it[Keys.LANGUAGE_LABEL] = label }
    suspend fun grantFastPass(untilMillis: Long) = update { it[Keys.FAST_PASS_UNTIL] = untilMillis }
    suspend fun recordInterstitialShown(timestampMillis: Long) = update { it[Keys.LAST_INTERSTITIAL_MS] = timestampMillis }
    suspend fun incrementBlockedAds(delta: Long) = update {
        val current = it[Keys.TOTAL_BLOCKED_ADS] ?: 0L
        it[Keys.TOTAL_BLOCKED_ADS] = current + delta
    }

    private suspend inline fun update(crossinline block: (androidx.datastore.preferences.core.MutablePreferences) -> Unit) {
        context.dataStore.edit { block(it) }
    }

    private inline fun <reified T : Enum<T>> enumValueOrDefault(raw: String?, default: T): T {
        if (raw == null) return default
        return runCatching { enumValueOf<T>(raw) }.getOrDefault(default)
    }
}
