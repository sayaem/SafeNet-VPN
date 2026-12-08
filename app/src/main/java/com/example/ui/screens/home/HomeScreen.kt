package com.example.ui.screens.home

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.VpnService
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.GppGood
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.core.Formatters
import com.example.domain.model.AdBlockerLevel
import com.example.domain.model.PublicIpInfo
import com.example.domain.model.ThemeMode
import com.example.domain.model.TrafficStats
import com.example.domain.model.VpnConnectionState
import com.example.domain.model.VpnServer
import com.example.ui.components.GlassCard
import com.example.ui.components.GradientStatusBadge
import com.example.ui.components.InlineBadgeChip
import com.example.ui.components.SafeNetBackground
import com.example.ui.theme.LocalSafeNetColors
import com.example.ui.theme.SafeNetVpnTheme

@Composable
fun HomeScreen(
    onOpenServers: () -> Unit,
    onOpenConnectedDetails: () -> Unit,
    onOpenPremium: () -> Unit,
    viewModel: HomeViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val activity = context as? Activity
    val haptic = LocalHapticFeedback.current

    fun hasVpnConsent(): Boolean = VpnService.prepare(context) == null

    fun needsNotificationPermission(): Boolean {
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
    }

    val vpnPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK || hasVpnConsent()) {
            viewModel.onEvent(
                HomeEvent.VpnPermissionGranted,
                hasVpnConsent = true,
                shouldAskNotifPermission = needsNotificationPermission()
            )
        } else {
            viewModel.onEvent(HomeEvent.VpnPermissionDenied)
        }
    }

    val notificationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ -> }

    LaunchedEffect(Unit) {
        viewModel.effect.collect { effect ->
            when (effect) {
                HomeEffect.RequestVpnPermission -> {
                    val prepareIntent: Intent? = VpnService.prepare(context)
                    if (prepareIntent != null) {
                        vpnPermissionLauncher.launch(prepareIntent)
                    } else {
                        viewModel.onEvent(
                            HomeEvent.VpnPermissionGranted,
                            hasVpnConsent = true,
                            shouldAskNotifPermission = needsNotificationPermission()
                        )
                    }
                }
                HomeEffect.RequestNotificationPermission -> {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                }
                HomeEffect.OpenServerList -> onOpenServers()
                HomeEffect.OpenWirelessSettings -> {
                    runCatching {
                        context.startActivity(
                            Intent(Settings.ACTION_WIRELESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        )
                    }
                }
                is HomeEffect.ShowDisconnectAd -> {
                    activity?.let { viewModel.showDisconnectInterstitial(it) }
                }
            }
        }
    }

    HomeScreenContent(
        state = state,
        onOpenServers = onOpenServers,
        onOpenConnectedDetails = onOpenConnectedDetails,
        onOpenPremium = onOpenPremium,
        onConnectClick = {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            viewModel.onEvent(
                HomeEvent.ConnectButtonTapped,
                hasVpnConsent = hasVpnConsent(),
                shouldAskNotifPermission = needsNotificationPermission()
            )
        },
        onEvent = { event ->
            viewModel.onEvent(
                event,
                hasVpnConsent = hasVpnConsent(),
                shouldAskNotifPermission = needsNotificationPermission()
            )
        }
    )
}

@Composable
fun HomeScreenContent(
    state: HomeUiState,
    onOpenServers: () -> Unit,
    onOpenConnectedDetails: () -> Unit,
    onOpenPremium: () -> Unit,
    onConnectClick: () -> Unit,
    onEvent: (HomeEvent) -> Unit
) {
    val ext = LocalSafeNetColors.current

    when (val dlg = state.dialogState) {
        HomeDialogState.None -> Unit
        HomeDialogState.PrivacyNotice -> {
            AlertDialog(
                onDismissRequest = { onEvent(HomeEvent.DismissDialog) },
                icon = {
                    Icon(
                        imageVector = Icons.Filled.WarningAmber,
                        contentDescription = null,
                        tint = ext.warning,
                        modifier = Modifier.size(32.dp)
                    )
                },
                title = { Text(stringResource(R.string.privacy_notice_title)) },
                text = { Text(stringResource(R.string.privacy_notice_body)) },
                confirmButton = {
                    Button(
                        onClick = { onEvent(HomeEvent.AcceptPrivacyNotice) },
                        modifier = Modifier.testTag("privacy_accept_button")
                    ) {
                        Text("I Understand & Continue")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { onEvent(HomeEvent.DismissDialog) }) {
                        Text("Cancel")
                    }
                }
            )
        }
        is HomeDialogState.PrivateDnsDetected -> {
            AlertDialog(
                onDismissRequest = { onEvent(HomeEvent.DismissDialog) },
                icon = {
                    Icon(
                        imageVector = Icons.Filled.Dns,
                        contentDescription = null,
                        tint = ext.warning,
                        modifier = Modifier.size(32.dp)
                    )
                },
                title = { Text("Strict Private DNS Detected") },
                text = {
                    val hostText = dlg.serverName?.let { " ($it)" }.orEmpty()
                    Text(
                        "Android Private DNS$hostText is set to strict hostname mode. " +
                            "Please set Private DNS to Off or Automatic while using SafeNet VPN so tunnel DNS routing works properly."
                    )
                },
                confirmButton = {
                    Button(
                        onClick = { onEvent(HomeEvent.OpenPrivateDnsSettings) },
                        modifier = Modifier.testTag("private_dns_settings_button")
                    ) {
                        Text("Open DNS Settings")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { onEvent(HomeEvent.DismissDialog) }) {
                        Text("Cancel")
                    }
                }
            )
        }
        HomeDialogState.VpnPermissionRationale -> {
            AlertDialog(
                onDismissRequest = { onEvent(HomeEvent.DismissDialog) },
                icon = { Icon(Icons.Filled.Security, contentDescription = null, tint = ext.cyanGlow) },
                title = { Text("Enable VPN Tunnel") },
                text = {
                    Text("Android requires your permission to create a secure encrypted VPN interface for routing traffic and blocking ads via AdGuard DNS.")
                },
                confirmButton = {
                    Button(
                        onClick = { onEvent(HomeEvent.ProceedVpnPermission) },
                        modifier = Modifier.testTag("vpn_permission_proceed_button")
                    ) {
                        Text("Allow VPN")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { onEvent(HomeEvent.DismissDialog) }) {
                        Text("Not Now")
                    }
                }
            )
        }
        HomeDialogState.NotificationPermissionRationale -> {
            AlertDialog(
                onDismissRequest = { onEvent(HomeEvent.DismissDialog) },
                title = { Text("Notification Permission") },
                text = { Text("Allow notifications so SafeNet VPN can display live connection speed and a quick Disconnect button.") },
                confirmButton = {
                    Button(onClick = { onEvent(HomeEvent.DismissDialog) }) { Text("Allow") }
                },
                dismissButton = {
                    TextButton(onClick = { onEvent(HomeEvent.DismissDialog) }) { Text("Skip") }
                }
            )
        }
        is HomeDialogState.ConnectionError -> {
            AlertDialog(
                onDismissRequest = { onEvent(HomeEvent.DismissDialog) },
                icon = { Icon(Icons.Filled.WarningAmber, contentDescription = null, tint = ext.softError) },
                title = { Text(dlg.title) },
                text = { Text(dlg.message) },
                confirmButton = {
                    Button(onClick = { onEvent(HomeEvent.RetryConnect) }) {
                        Text("Retry")
                    }
                },
                dismissButton = {
                    TextButton(onClick = {
                        onEvent(HomeEvent.DismissDialog)
                        onOpenServers()
                    }) {
                        Text("Choose Server")
                    }
                }
            )
        }
    }

    SafeNetBackground {
        WorldMapDotsBackground(
            isConnected = state.connectionState is VpnConnectionState.Connected,
            modifier = Modifier.fillMaxSize()
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(top = 12.dp, bottom = 116.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top Header Row: Title gets weight(1f), Pro/Fast pill gets wrapContentWidth
            Row(
                modifier = Modifier
                    .widthIn(max = 600.dp)
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Brush.linearGradient(listOf(ext.violetGlow, ext.cyanGlow))),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Shield,
                            contentDescription = "SafeNet logo",
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "SafeNet VPN",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (state.preferences.isFastPassActive) "Fast Pass Active" else state.preferences.vpnProtocol.displayName,
                            style = MaterialTheme.typography.labelSmall,
                            color = ext.cyanGlow,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                GlassCard(
                    cornerRadius = 18.dp,
                    onClick = onOpenPremium,
                    modifier = Modifier
                        .wrapContentWidth()
                        .testTag("home_premium_chip")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Bolt,
                            contentDescription = "Upgrade or Fast Pass",
                            tint = ext.warning,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = if (state.preferences.isFastPassActive) "FAST" else "PRO",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Clip
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            val (statusLabel, statusColor) = when {
                state.trafficStats.isZeroDataStalled && state.connectionState is VpnConnectionState.Connected ->
                    "No Data Passing" to ext.warning
                state.connectionState is VpnConnectionState.Disconnected -> "Not Protected" to ext.softError
                state.connectionState is VpnConnectionState.Connecting -> "Connecting Tunnel..." to ext.warning
                state.connectionState is VpnConnectionState.Reconnecting -> "Reconnecting..." to ext.warning
                state.connectionState is VpnConnectionState.Connected -> "Encrypted & Protected" to ext.connected
                else -> "Connection Interrupted" to ext.softError
            }

            GradientStatusBadge(
                text = statusLabel,
                dotColor = statusColor
            )

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Public,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = "IP: ${state.publicIpInfo.ip} · ${state.publicIpInfo.country}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                IconButton(
                    onClick = { onEvent(HomeEvent.RefreshPublicIp) },
                    modifier = Modifier.size(28.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Refresh,
                        contentDescription = "Refresh Public IP",
                        tint = ext.cyanGlow,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            GiantConnectOrb(
                connectionState = state.connectionState,
                onClick = onConnectClick
            )

            Spacer(modifier = Modifier.height(14.dp))

            if (state.connectionState is VpnConnectionState.Connected) {
                Text(
                    text = Formatters.formatDuration(state.elapsedSeconds),
                    style = MaterialTheme.typography.headlineMedium,
                    color = ext.connected
                )
                TextButton(
                    onClick = onOpenConnectedDetails,
                    modifier = Modifier.testTag("home_live_details_button")
                ) {
                    Text("View Live Tunnel Details →", color = ext.cyanGlow)
                }
            } else {
                Text(
                    text = when (val cs = state.connectionState) {
                        is VpnConnectionState.Connecting -> cs.statusDetail
                        is VpnConnectionState.Reconnecting -> "Restoring encrypted route..."
                        is VpnConnectionState.Error -> "Tap to retry connection"
                        else -> "Tap orb to secure your connection"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Slow server auto-switch prompt (visible after 15s < 1 Mbps) or Zero-data warning
            AnimatedVisibility(
                visible = state.connectionState is VpnConnectionState.Connected &&
                    (state.trafficStats.isSlowSpeedWarning || state.trafficStats.isZeroDataStalled)
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(top = 6.dp)
                ) {
                    OutlinedButton(
                        onClick = { onEvent(HomeEvent.SwitchSlowServer) },
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.testTag("home_slow_switch_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.SwapHoriz,
                            contentDescription = null,
                            tint = ext.warning,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.size(6.dp))
                        Text(
                            text = if (state.trafficStats.isZeroDataStalled) {
                                "No data received · Try another"
                            } else {
                                "Slow server? Try another"
                            },
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Selected Server Card
            val selected = state.selectedServer
            GlassCard(
                modifier = Modifier
                    .widthIn(max = 600.dp)
                    .fillMaxWidth()
                    .testTag("home_server_card"),
                onClick = {
                    if (state.connectionState is VpnConnectionState.Connected) {
                        onOpenConnectedDetails()
                    } else {
                        onOpenServers()
                    }
                }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(CircleShape)
                            .background(ext.violetGlow.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = selected?.flagEmoji ?: "🌐",
                            style = MaterialTheme.typography.headlineMedium
                        )
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = selected?.countryLong ?: if (state.isFetchingServers) "Loading VPN Gate relays..." else "Auto (Best Server)",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            if (selected != null) {
                                InlineBadgeChip(
                                    text = selected.protocol,
                                    textColor = ext.cyanGlow,
                                    backgroundColor = ext.cyanGlow.copy(alpha = 0.16f)
                                )
                            }
                            if (state.trafficStats.isZeroDataStalled || selected?.hasNoDataFlag == true) {
                                InlineBadgeChip(
                                    text = "No data",
                                    textColor = ext.softError,
                                    backgroundColor = ext.softError.copy(alpha = 0.18f)
                                )
                            }
                        }
                        Text(
                            text = if (selected != null) "${selected.ip} · ${selected.pingMs} ms" else "Tap to choose location",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Row(
                        modifier = Modifier.wrapContentWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = if (state.connectionState is VpnConnectionState.Connected) "Details" else "Change",
                            style = MaterialTheme.typography.labelMedium,
                            color = ext.cyanGlow,
                            maxLines = 1,
                            softWrap = false
                        )
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = "Open server list",
                            tint = ext.cyanGlow
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Live Download / Upload Speed Cards
            Row(
                modifier = Modifier
                    .widthIn(max = 600.dp)
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                GlassCard(modifier = Modifier.weight(1f), cornerRadius = 20.dp) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(ext.cyanGlow.copy(alpha = 0.15f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.ArrowDownward,
                                contentDescription = "Download speed",
                                tint = ext.cyanGlow,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "DOWNLOAD",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                            Text(
                                text = Formatters.formatSpeedBps(state.trafficStats.downloadSpeedBps),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                GlassCard(modifier = Modifier.weight(1f), cornerRadius = 20.dp) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(ext.violetGlow.copy(alpha = 0.15f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.ArrowUpward,
                                contentDescription = "Upload speed",
                                tint = ext.violetGlow,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "UPLOAD",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                            Text(
                                text = Formatters.formatSpeedBps(state.trafficStats.uploadSpeedBps),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Quick Toggles: Ad Blocker & Kill Switch
            GlassCard(
                modifier = Modifier
                    .widthIn(max = 600.dp)
                    .fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.GppGood, contentDescription = null, tint = ext.cyanGlow)
                            Column(modifier = Modifier.weight(1f)) {
                                Text("AdGuard DNS Blocker", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = state.preferences.adBlockerLevel.title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Switch(
                            checked = state.preferences.adBlockerLevel != AdBlockerLevel.OFF,
                            onCheckedChange = { onEvent(HomeEvent.ToggleAdBlocker(it)) },
                            modifier = Modifier.testTag("home_adblocker_switch"),
                            colors = SwitchDefaults.colors(checkedTrackColor = ext.cyanGlow)
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.Lock, contentDescription = null, tint = ext.violetGlow)
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Kill Switch", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = "Block unencrypted bypass traffic",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Switch(
                            checked = state.preferences.killSwitchEnabled,
                            onCheckedChange = { onEvent(HomeEvent.ToggleKillSwitch(it)) },
                            modifier = Modifier.testTag("home_killswitch_switch"),
                            colors = SwitchDefaults.colors(checkedTrackColor = ext.violetGlow)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GiantConnectOrb(
    connectionState: VpnConnectionState,
    onClick: () -> Unit
) {
    val ext = LocalSafeNetColors.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (isPressed) 0.93f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "orb_press"
    )

    val isConnecting = connectionState is VpnConnectionState.Connecting ||
        connectionState is VpnConnectionState.Reconnecting
    val isConnected = connectionState is VpnConnectionState.Connected
    val isError = connectionState is VpnConnectionState.Error

    val primaryColor by animateColorAsState(
        targetValue = when {
            isConnected -> ext.connected
            isConnecting -> ext.warning
            isError -> ext.softError
            else -> ext.violetGlow
        },
        label = "orb_primary"
    )
    val secondaryColor by animateColorAsState(
        targetValue = when {
            isConnected -> ext.cyanGlow
            isConnecting -> ext.cyanGlow
            isError -> Color(0xFFEF4444)
            else -> ext.cyanGlow
        },
        label = "orb_secondary"
    )

    val infiniteTransition = rememberInfiniteTransition(label = "orb_anim")
    val rippleRadius by infiniteTransition.animateFloat(
        initialValue = 0.62f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(2200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "ripple1"
    )
    val rippleAlpha by infiniteTransition.animateFloat(
        initialValue = 0.45f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(2200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "ripple1_alpha"
    )
    val spinAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(2400, easing = LinearEasing)),
        label = "orb_spin"
    )

    Box(
        modifier = Modifier
            .size(216.dp)
            .scale(pressScale),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = size.width / 2f
            val cy = size.height / 2f
            val maxR = size.minDimension / 2f

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(primaryColor.copy(alpha = 0.28f), Color.Transparent),
                    center = Offset(cx, cy),
                    radius = maxR
                )
            )

            drawCircle(
                color = primaryColor.copy(alpha = rippleAlpha),
                radius = maxR * rippleRadius,
                center = Offset(cx, cy),
                style = Stroke(width = 3.5f)
            )

            if (isConnecting || isConnected) {
                rotate(spinAngle, pivot = Offset(cx, cy)) {
                    drawArc(
                        brush = Brush.sweepGradient(listOf(primaryColor, secondaryColor, Color.Transparent)),
                        startAngle = 0f,
                        sweepAngle = 240f,
                        useCenter = false,
                        topLeft = Offset(cx - maxR * 0.74f, cy - maxR * 0.74f),
                        size = androidx.compose.ui.geometry.Size(maxR * 1.48f, maxR * 1.48f),
                        style = Stroke(width = 6f, cap = StrokeCap.Round)
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .size(144.dp)
                .clip(CircleShape)
                .background(Brush.linearGradient(listOf(primaryColor, secondaryColor)))
                .clickable(
                    interactionSource = interactionSource,
                    indication = androidx.compose.material3.ripple(color = MaterialTheme.colorScheme.onPrimary),
                    onClick = onClick
                )
                .testTag("home_connect_button"),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    imageVector = Icons.Filled.PowerSettingsNew,
                    contentDescription = if (isConnected) "Disconnect VPN" else "Connect VPN",
                    tint = Color(0xFFFFFFFF),
                    modifier = Modifier.size(44.dp)
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = when {
                        isConnected -> "CONNECTED"
                        isConnecting -> "LINKING"
                        else -> "CONNECT"
                    },
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = Color(0xFFFFFFFF),
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}

@Composable
private fun WorldMapDotsBackground(
    isConnected: Boolean,
    modifier: Modifier = Modifier
) {
    val ext = LocalSafeNetColors.current
    val transition = rememberInfiniteTransition(label = "map_dots")
    val glowPulse by transition.animateFloat(
        initialValue = 0.4f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(tween(2000), RepeatMode.Reverse),
        label = "dot_pulse"
    )

    val continentDots = remember {
        listOf(
            0.14f to 0.14f, 0.18f to 0.15f, 0.22f to 0.14f, 0.26f to 0.16f, 0.20f to 0.19f, 0.24f to 0.21f,
            0.29f to 0.28f, 0.32f to 0.31f, 0.30f to 0.35f,
            0.46f to 0.13f, 0.50f to 0.12f, 0.53f to 0.15f, 0.48f to 0.16f, 0.52f to 0.18f,
            0.49f to 0.24f, 0.53f to 0.25f, 0.51f to 0.30f, 0.54f to 0.34f,
            0.62f to 0.13f, 0.68f to 0.14f, 0.74f to 0.15f, 0.80f to 0.17f, 0.66f to 0.19f, 0.72f to 0.21f, 0.78f to 0.22f,
            0.85f to 0.18f, 0.84f to 0.21f,
            0.79f to 0.33f, 0.84f to 0.35f
        )
    }
    val featuredNodes = remember { setOf(1, 9, 11, 20, 25, 27) }

    Canvas(modifier = modifier) {
        val baseAlpha = if (ext.isDark) 0.16f else 0.12f
        continentDots.forEachIndexed { idx, (nx, ny) ->
            val pos = Offset(size.width * nx, size.height * ny)
            val isNode = idx in featuredNodes
            if (isNode) {
                val color = if (isConnected) ext.connected else ext.cyanGlow
                drawCircle(color = color.copy(alpha = 0.22f * glowPulse), radius = 18f, center = pos)
                drawCircle(color = color.copy(alpha = 0.75f * glowPulse), radius = 5.5f, center = pos)
            } else {
                drawCircle(color = ext.violetGlow.copy(alpha = baseAlpha), radius = 4f, center = pos)
            }
        }
    }
}

private fun previewHomeState() = HomeUiState(
    connectionState = VpnConnectionState.Disconnected,
    trafficStats = TrafficStats(downloadSpeedBps = 24_500_000L, uploadSpeedBps = 8_200_000L),
    selectedServer = VpnServer(
        ip = "219.100.37.119",
        hostName = "vpn-jp-1",
        score = 9200,
        pingMs = 34,
        speedBps = 236_000_000L,
        countryLong = "Japan",
        countryShort = "JP",
        numVpnSessions = 14,
        uptimeMs = 86_400_000L,
        totalUsers = 500,
        totalTrafficBytes = 1_000_000L,
        logType = "2weeks",
        operator = "Volunteer",
        message = "",
        ovpnConfigBase64 = "",
        protocol = "UDP",
        isFast = true
    ),
    publicIpInfo = PublicIpInfo(ip = "203.0.113.42", country = "Singapore")
)

@Preview(name = "Home Dark", showBackground = true, widthDp = 360)
@Composable
private fun HomeDarkPreview() {
    SafeNetVpnTheme(themeMode = ThemeMode.DARK) {
        HomeScreenContent(previewHomeState(), {}, {}, {}, {}, {})
    }
}

@Preview(name = "Home Light", showBackground = true, widthDp = 360)
@Composable
private fun HomeLightPreview() {
    SafeNetVpnTheme(themeMode = ThemeMode.LIGHT) {
        HomeScreenContent(previewHomeState(), {}, {}, {}, {}, {})
    }
}
