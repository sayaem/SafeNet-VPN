package com.example.ui.screens.settings

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Autorenew
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Feedback
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Policy
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.StarRate
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.BuildConfig
import com.example.ads.AdaptiveBannerAd
import com.example.domain.model.DnsPreset
import com.example.domain.model.ThemeMode
import com.example.domain.model.VpnProtocol
import com.example.ui.components.GlassCard
import com.example.ui.components.SafeNetBackground
import com.example.ui.theme.LocalSafeNetColors

private enum class SettingsDialog {
    NONE, PROTOCOL, DNS, THEME, LANGUAGE, PRIVACY_POLICY, TERMS
}

@Composable
fun SettingsScreen(
    canRequestAds: Boolean,
    onOpenPremium: () -> Unit,
    onOpenFeedback: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var activeDialog by remember { mutableStateOf(SettingsDialog.NONE) }
    val context = LocalContext.current
    val ext = LocalSafeNetColors.current

    LaunchedEffect(Unit) {
        viewModel.effect.collect { effect ->
            if (effect is SettingsEffect.ShowMessage) {
                snackbarHostState.showSnackbar(effect.message)
            }
        }
    }

    when (activeDialog) {
        SettingsDialog.NONE -> Unit
        SettingsDialog.PROTOCOL -> {
            AlertDialog(
                onDismissRequest = { activeDialog = SettingsDialog.NONE },
                title = { Text("VPN Protocol") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        VpnProtocol.entries.forEach { proto ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        viewModel.onEvent(SettingsEvent.SetProtocol(proto))
                                        activeDialog = SettingsDialog.NONE
                                    }
                                    .padding(vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(
                                    selected = prefs.vpnProtocol == proto,
                                    onClick = {
                                        viewModel.onEvent(SettingsEvent.SetProtocol(proto))
                                        activeDialog = SettingsDialog.NONE
                                    }
                                )
                                Column {
                                    Text(proto.displayName, style = MaterialTheme.typography.titleMedium)
                                    Text(proto.subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { activeDialog = SettingsDialog.NONE }) { Text("Close") }
                }
            )
        }
        SettingsDialog.DNS -> {
            var customPrimary by remember(prefs.customDnsPrimary) { mutableStateOf(prefs.customDnsPrimary) }
            var customSecondary by remember(prefs.customDnsSecondary) { mutableStateOf(prefs.customDnsSecondary) }
            AlertDialog(
                onDismissRequest = { activeDialog = SettingsDialog.NONE },
                title = { Text("DNS Resolver") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        DnsPreset.entries.forEach { preset ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { viewModel.onEvent(SettingsEvent.SetDnsPreset(preset)) }
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(
                                    selected = prefs.dnsPreset == preset,
                                    onClick = { viewModel.onEvent(SettingsEvent.SetDnsPreset(preset)) }
                                )
                                Column {
                                    Text(preset.title, style = MaterialTheme.typography.titleMedium)
                                    if (preset != DnsPreset.CUSTOM) {
                                        Text("${preset.primary} / ${preset.secondary}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                        if (prefs.dnsPreset == DnsPreset.CUSTOM) {
                            OutlinedTextField(
                                value = customPrimary,
                                onValueChange = { customPrimary = it },
                                label = { Text("Primary DNS") },
                                singleLine = true
                            )
                            OutlinedTextField(
                                value = customSecondary,
                                onValueChange = { customSecondary = it },
                                label = { Text("Secondary DNS") },
                                singleLine = true
                            )
                        }
                    }
                },
                confirmButton = {
                    Button(onClick = {
                        if (prefs.dnsPreset == DnsPreset.CUSTOM) {
                            viewModel.onEvent(SettingsEvent.SetCustomDns(customPrimary, customSecondary))
                        }
                        activeDialog = SettingsDialog.NONE
                    }) { Text("Save") }
                },
                dismissButton = {
                    TextButton(onClick = { activeDialog = SettingsDialog.NONE }) { Text("Cancel") }
                }
            )
        }
        SettingsDialog.THEME -> {
            AlertDialog(
                onDismissRequest = { activeDialog = SettingsDialog.NONE },
                title = { Text("Appearance") },
                text = {
                    Column {
                        ThemeMode.entries.forEach { mode ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        viewModel.onEvent(SettingsEvent.SetThemeMode(mode))
                                        activeDialog = SettingsDialog.NONE
                                    }
                                    .padding(vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(
                                    selected = prefs.themeMode == mode,
                                    onClick = {
                                        viewModel.onEvent(SettingsEvent.SetThemeMode(mode))
                                        activeDialog = SettingsDialog.NONE
                                    }
                                )
                                Text(mode.title, style = MaterialTheme.typography.titleMedium)
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { activeDialog = SettingsDialog.NONE }) { Text("Close") }
                }
            )
        }
        SettingsDialog.LANGUAGE -> {
            val languages = listOf("English (Default)", "Español", "日本語", "Deutsch", "Français")
            AlertDialog(
                onDismissRequest = { activeDialog = SettingsDialog.NONE },
                title = { Text("App Language") },
                text = {
                    Column {
                        languages.forEach { lang ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        viewModel.onEvent(SettingsEvent.SetLanguage(lang))
                                        activeDialog = SettingsDialog.NONE
                                    }
                                    .padding(vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(
                                    selected = prefs.languageLabel == lang,
                                    onClick = {
                                        viewModel.onEvent(SettingsEvent.SetLanguage(lang))
                                        activeDialog = SettingsDialog.NONE
                                    }
                                )
                                Text(lang)
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { activeDialog = SettingsDialog.NONE }) { Text("Done") }
                }
            )
        }
        SettingsDialog.PRIVACY_POLICY -> {
            AlertDialog(
                onDismissRequest = { activeDialog = SettingsDialog.NONE },
                title = { Text("Privacy Policy") },
                text = {
                    Text(
                        "SafeNet VPN stores your preferences, favorite servers, and usage/speed test history strictly on your device using Android DataStore and Room. " +
                            "VPN tunnels connect to public volunteer VPN Gate relays. SafeNet VPN does not operate central user accounts or sell browsing logs. " +
                            "AdMob & Google UMP consent SDK may process device advertising identifiers according to your consent selection."
                    )
                },
                confirmButton = {
                    TextButton(onClick = { activeDialog = SettingsDialog.NONE }) { Text("OK") }
                }
            )
        }
        SettingsDialog.TERMS -> {
            AlertDialog(
                onDismissRequest = { activeDialog = SettingsDialog.NONE },
                title = { Text("Terms of Use") },
                text = {
                    Text(
                        "By using SafeNet VPN, you agree to comply with applicable laws and respect the acceptable use policies of volunteer VPN Gate operators. " +
                            "Service availability and relay throughput depend on third-party public volunteer nodes."
                    )
                },
                confirmButton = {
                    TextButton(onClick = { activeDialog = SettingsDialog.NONE }) { Text("OK") }
                }
            )
        }
    }

    SafeNetBackground {
        Scaffold(
            containerColor = Color.Transparent,
            snackbarHost = { SnackbarHost(snackbarHostState) }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .padding(bottom = innerPadding.calculateBottomPadding())
                    .padding(horizontal = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .widthIn(max = 600.dp)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("Settings", style = MaterialTheme.typography.headlineMedium)

                    // Pro Banner Card
                    GlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        borderColor = ext.warning.copy(alpha = 0.5f),
                        onClick = onOpenPremium
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(Icons.Filled.Bolt, contentDescription = null, tint = ext.warning)
                                Column {
                                    Text("SafeNet Pro & Fast Pass", style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        if (prefs.isFastPassActive) "1-Hour Fast Pass active" else "Watch 1 ad for Fast servers or explore plans",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
                        }
                    }

                    Text("Tunnel & Protection", style = MaterialTheme.typography.labelLarge, color = ext.cyanGlow)
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Column {
                            SettingsToggleRow(
                                icon = Icons.Filled.Lock,
                                title = "Kill Switch",
                                subtitle = "Disallow bypass traffic outside the VPN tunnel",
                                checked = prefs.killSwitchEnabled,
                                onCheckedChange = { viewModel.onEvent(SettingsEvent.SetKillSwitch(it)) }
                            )
                            HorizontalDivider(color = ext.glassBorder)
                            SettingsToggleRow(
                                icon = Icons.Filled.Autorenew,
                                title = "Auto-Reconnect",
                                subtitle = "Automatically restore tunnel on network changes",
                                checked = prefs.autoReconnectEnabled,
                                onCheckedChange = { viewModel.onEvent(SettingsEvent.SetAutoReconnect(it)) }
                            )
                            HorizontalDivider(color = ext.glassBorder)
                            SettingsToggleRow(
                                icon = Icons.Filled.Wifi,
                                title = "Auto-Connect on Wi-Fi",
                                subtitle = "Secure device automatically on untrusted Wi-Fi",
                                checked = prefs.autoConnectUntrustedWifi,
                                onCheckedChange = { viewModel.onEvent(SettingsEvent.SetAutoConnectWifi(it)) }
                            )
                            HorizontalDivider(color = ext.glassBorder)
                            SettingsNavRow(
                                icon = Icons.Filled.Tune,
                                title = "Protocol",
                                subtitle = prefs.vpnProtocol.displayName,
                                onClick = { activeDialog = SettingsDialog.PROTOCOL }
                            )
                            HorizontalDivider(color = ext.glassBorder)
                            SettingsNavRow(
                                icon = Icons.Filled.Dns,
                                title = "DNS Settings",
                                subtitle = "${prefs.dnsPreset.title} (${prefs.adBlockerLevel.title})",
                                onClick = { activeDialog = SettingsDialog.DNS }
                            )
                        }
                    }

                    Text("App Preferences", style = MaterialTheme.typography.labelLarge, color = ext.cyanGlow)
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Column {
                            SettingsNavRow(
                                icon = Icons.Filled.DarkMode,
                                title = "Theme",
                                subtitle = prefs.themeMode.title,
                                onClick = { activeDialog = SettingsDialog.THEME },
                                testTag = "settings_theme_row"
                            )
                            HorizontalDivider(color = ext.glassBorder)
                            SettingsToggleRow(
                                icon = Icons.Filled.Notifications,
                                title = "VPN Notification",
                                subtitle = "Show live speed & Disconnect action in status bar",
                                checked = prefs.notificationsEnabled,
                                onCheckedChange = { viewModel.onEvent(SettingsEvent.SetNotifications(it)) }
                            )
                            HorizontalDivider(color = ext.glassBorder)
                            SettingsNavRow(
                                icon = Icons.Filled.Language,
                                title = "Language",
                                subtitle = prefs.languageLabel,
                                onClick = { activeDialog = SettingsDialog.LANGUAGE }
                            )
                            HorizontalDivider(color = ext.glassBorder)
                            SettingsNavRow(
                                icon = Icons.Filled.CleaningServices,
                                title = "Clear Cache & History",
                                subtitle = "Reset cached servers, usage logs, and speed tests",
                                onClick = { viewModel.onEvent(SettingsEvent.ClearCache) }
                            )
                        }
                    }

                    Text("Support & Legal", style = MaterialTheme.typography.labelLarge, color = ext.cyanGlow)
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Column {
                            SettingsNavRow(
                                icon = Icons.Filled.Feedback,
                                title = "Feedback & Contact",
                                subtitle = "Send bug reports or relay suggestions",
                                onClick = onOpenFeedback
                            )
                            HorizontalDivider(color = ext.glassBorder)
                            SettingsNavRow(
                                icon = Icons.Filled.StarRate,
                                title = "Rate SafeNet VPN",
                                subtitle = "Support us on Google Play",
                                onClick = {
                                    val intent = Intent(
                                        Intent.ACTION_VIEW,
                                        Uri.parse("market://details?id=${context.packageName}")
                                    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    runCatching { context.startActivity(intent) }
                                }
                            )
                            HorizontalDivider(color = ext.glassBorder)
                            SettingsNavRow(
                                icon = Icons.Filled.Share,
                                title = "Share App",
                                subtitle = "Invite friends to browse safely",
                                onClick = {
                                    val share = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(
                                            Intent.EXTRA_TEXT,
                                            "Check out SafeNet VPN — one-tap OpenVPN protection with AdGuard DNS blocking!"
                                        )
                                    }
                                    context.startActivity(Intent.createChooser(share, "Share SafeNet VPN"))
                                }
                            )
                            HorizontalDivider(color = ext.glassBorder)
                            SettingsNavRow(
                                icon = Icons.Filled.Policy,
                                title = "Privacy Policy",
                                subtitle = "Local data handling & volunteer relay disclosure",
                                onClick = { activeDialog = SettingsDialog.PRIVACY_POLICY }
                            )
                            HorizontalDivider(color = ext.glassBorder)
                            SettingsNavRow(
                                icon = Icons.Filled.Description,
                                title = "Terms of Use",
                                subtitle = "Acceptable usage guidelines",
                                onClick = { activeDialog = SettingsDialog.TERMS }
                            )
                            HorizontalDivider(color = ext.glassBorder)
                            SettingsNavRow(
                                icon = Icons.Filled.Info,
                                title = "About SafeNet VPN",
                                subtitle = "Version ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                                onClick = {}
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                }

                // Adaptive Banner Ad (Server List & Settings ONLY)
                AdaptiveBannerAd(
                    canRequestAds = canRequestAds,
                    modifier = Modifier.padding(bottom = 96.dp)
                )
            }
        }
    }
}

@Composable
private fun SettingsToggleRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.weight(1f)
        ) {
            Icon(icon, contentDescription = null, tint = LocalSafeNetColors.current.cyanGlow)
            Column {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun SettingsNavRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    testTag: String? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.weight(1f)
        ) {
            Icon(icon, contentDescription = null, tint = LocalSafeNetColors.current.violetGlow)
            Column {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
