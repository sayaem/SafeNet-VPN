package com.example.ui.screens.servers

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ads.AdaptiveBannerAd
import com.example.core.Formatters
import com.example.domain.model.ThemeMode
import com.example.domain.model.VpnServer
import com.example.ui.components.GlassCard
import com.example.ui.components.InlineBadgeChip
import com.example.ui.components.SafeNetBackground
import com.example.ui.theme.LocalSafeNetColors
import com.example.ui.theme.SafeNetVpnTheme

@Composable
fun ServerListScreen(
    canRequestAds: Boolean,
    onNavigateBackToHome: () -> Unit,
    onNavigateToPremium: () -> Unit,
    viewModel: ServerListViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        viewModel.effect.collect { effect ->
            when (effect) {
                ServerListEffect.NavigateBackToHome -> onNavigateBackToHome()
                ServerListEffect.NavigateToPremium -> onNavigateToPremium()
                is ServerListEffect.ShowMessage -> snackbarHostState.showSnackbar(effect.text)
            }
        }
    }

    ServerListContent(
        state = state,
        canRequestAds = canRequestAds,
        snackbarHostState = snackbarHostState,
        onEvent = viewModel::onEvent
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ServerListContent(
    state: ServerListUiState,
    canRequestAds: Boolean,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
    onEvent: (ServerListEvent) -> Unit
) {
    val ext = LocalSafeNetColors.current

    SafeNetBackground {
        Scaffold(
            containerColor = Color.Transparent,
            contentColor = MaterialTheme.colorScheme.onBackground,
            snackbarHost = { SnackbarHost(snackbarHostState) }
        ) { _ ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Spacer(modifier = Modifier.height(10.dp))

                    // Header Row: Title block gets weight(1f), FAST PASS pill is horizontal with wrapContentWidth
                    Row(
                        modifier = Modifier
                            .widthIn(max = 600.dp)
                            .fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "VPN Gate Relays",
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.onBackground,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Ranked by speed, ping & UDP preference",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (state.isFastPassActive) {
                            Spacer(modifier = Modifier.width(8.dp))
                            Surface(
                                modifier = Modifier.wrapContentWidth(),
                                shape = CircleShape,
                                color = ext.warning.copy(alpha = 0.2f)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Bolt,
                                        contentDescription = null,
                                        tint = ext.warning,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = "FAST PASS",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = ext.warning,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Clip
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    OutlinedTextField(
                        value = state.searchQuery,
                        onValueChange = { onEvent(ServerListEvent.SearchChanged(it)) },
                        placeholder = {
                            Text(
                                "Search country, IP, or operator",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        leadingIcon = {
                            Icon(
                                Icons.Filled.Search,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        trailingIcon = {
                            if (state.searchQuery.isNotEmpty()) {
                                IconButton(onClick = { onEvent(ServerListEvent.SearchChanged("")) }) {
                                    Icon(
                                        Icons.Filled.Close,
                                        contentDescription = "Clear search",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(18.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = MaterialTheme.colorScheme.onSurface,
                            unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                            focusedPlaceholderColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            unfocusedPlaceholderColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            focusedContainerColor = ext.glassSurface,
                            unfocusedContainerColor = ext.glassSurface,
                            focusedBorderColor = ext.cyanGlow,
                            unfocusedBorderColor = ext.glassBorder
                        ),
                        modifier = Modifier
                            .widthIn(max = 600.dp)
                            .fillMaxWidth()
                            .testTag("servers_search_input")
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    // Scrollable Filter Chips row so 5 tabs never wrap letter-by-letter on 360dp screens
                    Row(
                        modifier = Modifier
                            .widthIn(max = 600.dp)
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ServerTab.entries.forEach { tab ->
                            val selected = state.selectedTab == tab
                            FilterChip(
                                selected = selected,
                                onClick = { onEvent(ServerListEvent.SelectTab(tab)) },
                                label = {
                                    Text(
                                        text = tab.label,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Clip
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = ext.glassSurface,
                                    labelColor = MaterialTheme.colorScheme.onSurface,
                                    selectedContainerColor = ext.violetGlow,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = selected,
                                    borderColor = ext.glassBorder,
                                    selectedBorderColor = ext.violetGlow
                                ),
                                modifier = Modifier
                                    .wrapContentWidth()
                                    .testTag("server_tab_${tab.name.lowercase()}")
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    PullToRefreshBox(
                        isRefreshing = state.isRefreshing,
                        onRefresh = { onEvent(ServerListEvent.Refresh) },
                        modifier = Modifier
                            .weight(1f)
                            .widthIn(max = 600.dp)
                            .fillMaxWidth()
                    ) {
                        val bottomListPadding = if (canRequestAds) 172.dp else 108.dp
                        when {
                            state.isLoading -> {
                                ShimmerServerList()
                            }
                            state.errorMessage != null && state.servers.isEmpty() -> {
                                EmptyOrErrorState(
                                    title = "Unable to Reach VPN Gate",
                                    subtitle = state.errorMessage,
                                    showRetry = true,
                                    onRetry = { onEvent(ServerListEvent.Refresh) }
                                )
                            }
                            state.servers.isEmpty() -> {
                                val (title, subtitle) = when (state.selectedTab) {
                                    ServerTab.FAVORITES -> "No Favorite Servers" to "Tap the star icon on any server to pin it here."
                                    ServerTab.RECENT -> "No Recent Connections" to "Servers you connect to will appear here."
                                    ServerTab.NEARBY -> "No Nearby Servers Found" to "Pull down to refresh VPN Gate relays."
                                    else -> "No Matching Servers" to "Try clearing your search filter or pull to refresh."
                                }
                                EmptyOrErrorState(
                                    title = title,
                                    subtitle = subtitle,
                                    showRetry = state.selectedTab == ServerTab.ALL || state.selectedTab == ServerTab.NEARBY,
                                    onRetry = { onEvent(ServerListEvent.Refresh) }
                                )
                            }
                            else -> {
                                LazyColumn(
                                    modifier = Modifier.fillMaxSize(),
                                    contentPadding = PaddingValues(top = 4.dp, bottom = bottomListPadding),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    item(key = "auto_best") {
                                        GlassCard(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("server_auto_best_card"),
                                            borderColor = ext.cyanGlow.copy(alpha = 0.55f),
                                            onClick = { onEvent(ServerListEvent.SelectAutoBest) }
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(16.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(42.dp)
                                                        .clip(CircleShape)
                                                        .background(Brush.linearGradient(listOf(ext.violetGlow, ext.cyanGlow))),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Icon(
                                                        Icons.Filled.AutoAwesome,
                                                        contentDescription = null,
                                                        tint = Color(0xFFFFFFFF)
                                                    )
                                                }
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                    ) {
                                                        Text(
                                                            text = "Auto (Best Server)",
                                                            style = MaterialTheme.typography.titleMedium,
                                                            color = MaterialTheme.colorScheme.onSurface,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis,
                                                            modifier = Modifier.weight(1f, fill = false)
                                                        )
                                                        InlineBadgeChip(
                                                            text = "BEST",
                                                            textColor = ext.cyanGlow,
                                                            backgroundColor = ext.cyanGlow.copy(alpha = 0.18f)
                                                        )
                                                    }
                                                    Spacer(modifier = Modifier.height(2.dp))
                                                    Text(
                                                        text = "Parallel ping top 8 relays & auto-verify speed",
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    items(state.servers, key = { it.ip }) { server ->
                                        ServerItemCard(
                                            server = server,
                                            isSelected = server.ip == state.selectedServerIp,
                                            onClick = { onEvent(ServerListEvent.SelectServer(server)) },
                                            onToggleFavorite = { onEvent(ServerListEvent.ToggleFavorite(server)) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Adaptive Banner Ad anchored cleanly above floating bottom nav bar
                AdaptiveBannerAd(
                    canRequestAds = canRequestAds,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(bottom = 86.dp)
                )
            }
        }
    }
}

@Composable
private fun ServerItemCard(
    server: VpnServer,
    isSelected: Boolean,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit
) {
    val ext = LocalSafeNetColors.current
    val pingColor = when {
        server.pingMs <= 60 -> ext.connected
        server.pingMs <= 150 -> ext.warning
        else -> ext.softError
    }

    GlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("server_item_${server.ip}"),
        cornerRadius = 20.dp,
        borderColor = if (isSelected) ext.cyanGlow else ext.glassBorder,
        onClick = onClick
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = server.flagEmoji,
                style = MaterialTheme.typography.headlineMedium,
                modifier = Modifier.wrapContentWidth()
            )

            // Left text column gets weight(1f)
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = server.countryLong,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (server.isFast) {
                        InlineBadgeChip(
                            text = "FAST",
                            textColor = ext.cyanGlow,
                            backgroundColor = ext.cyanGlow.copy(alpha = 0.18f)
                        )
                    }
                    InlineBadgeChip(
                        text = server.protocol,
                        textColor = ext.violetGlow,
                        backgroundColor = ext.violetGlow.copy(alpha = 0.18f)
                    )
                    if (server.hasNoDataFlag) {
                        InlineBadgeChip(
                            text = "No data",
                            textColor = ext.softError,
                            backgroundColor = ext.softError.copy(alpha = 0.18f)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(2.dp))
                val compactSpeed = Formatters.formatSpeedBps(server.effectiveDisplaySpeedBps)
                val speedSuffix = if (server.measuredSpeedBps > 0L) " · ★ $compactSpeed" else " · $compactSpeed"
                Text(
                    text = "${server.ip}$speedSuffix",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Right fixed-size controls (ping chip, signal bars, star)
            Row(
                modifier = Modifier.wrapContentWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    modifier = Modifier.wrapContentWidth(),
                    shape = RoundedCornerShape(10.dp),
                    color = pingColor.copy(alpha = 0.16f)
                ) {
                    Text(
                        text = "${server.pingMs} ms",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = pingColor,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Clip,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }

                SignalBars(pingMs = server.pingMs)

                IconButton(
                    onClick = onToggleFavorite,
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = if (server.isFavorite) Icons.Filled.Star else Icons.Outlined.StarOutline,
                        contentDescription = if (server.isFavorite) "Remove favorite" else "Add favorite",
                        tint = if (server.isFavorite) ext.warning else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun SignalBars(pingMs: Int) {
    val ext = LocalSafeNetColors.current
    val activeBars = when {
        pingMs <= 50 -> 4
        pingMs <= 110 -> 3
        pingMs <= 200 -> 2
        else -> 1
    }
    val activeColor = when (activeBars) {
        4, 3 -> ext.connected
        2 -> ext.warning
        else -> ext.softError
    }
    Row(
        modifier = Modifier.wrapContentWidth(),
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        for (bar in 1..4) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height((4 + bar * 3).dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(
                        if (bar <= activeBars) activeColor
                        else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.25f)
                    )
            )
        }
    }
}

@Composable
private fun ShimmerServerList() {
    val ext = LocalSafeNetColors.current
    val transition = rememberInfiniteTransition(label = "shimmer")
    val alpha by transition.animateFloat(
        initialValue = 0.35f,
        targetValue = 0.85f,
        animationSpec = infiniteRepeatable(tween(800), RepeatMode.Reverse),
        label = "shimmer_alpha"
    )
    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        items(7) {
            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(72.dp)
                    .alpha(alpha),
                cornerRadius = 20.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(modifier = Modifier.size(36.dp).clip(CircleShape).background(ext.glassBorder))
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Box(modifier = Modifier.width(140.dp).height(14.dp).clip(RoundedCornerShape(4.dp)).background(ext.glassBorder))
                        Box(modifier = Modifier.width(200.dp).height(10.dp).clip(RoundedCornerShape(4.dp)).background(ext.glassBorder))
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyOrErrorState(
    title: String,
    subtitle: String,
    showRetry: Boolean,
    onRetry: () -> Unit
) {
    val ext = LocalSafeNetColors.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.Filled.CloudOff,
            contentDescription = null,
            tint = ext.cyanGlow,
            modifier = Modifier.size(54.dp)
        )
        Spacer(modifier = Modifier.height(14.dp))
        Text(title, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onBackground)
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (showRetry) {
            Spacer(modifier = Modifier.height(16.dp))
            Button(onClick = onRetry) {
                Text("Retry Fetch")
            }
        }
    }
}

private fun previewServersUiState() = ServerListUiState(
    isFastPassActive = true,
    selectedServerIp = "219.100.37.119",
    servers = listOf(
        VpnServer(
            ip = "219.100.37.119",
            hostName = "jp-fast",
            score = 9500,
            pingMs = 28,
            speedBps = 236_000_000L,
            countryLong = "Japan",
            countryShort = "JP",
            numVpnSessions = 12,
            uptimeMs = 100_000L,
            totalUsers = 500,
            totalTrafficBytes = 1000L,
            logType = "2weeks",
            operator = "Vol",
            message = "",
            ovpnConfigBase64 = "",
            protocol = "UDP",
            isFast = true,
            isFavorite = true
        ),
        VpnServer(
            ip = "103.22.14.9",
            hostName = "sg-relay",
            score = 8100,
            pingMs = 52,
            speedBps = 112_000_000L,
            countryLong = "Singapore",
            countryShort = "SG",
            numVpnSessions = 20,
            uptimeMs = 100_000L,
            totalUsers = 300,
            totalTrafficBytes = 1000L,
            logType = "2weeks",
            operator = "Vol",
            message = "",
            ovpnConfigBase64 = "",
            protocol = "TCP",
            measuredSpeedBps = 48_500_000L,
            isFast = false
        )
    )
)

@Preview(name = "Servers Dark", showBackground = true, widthDp = 360)
@Composable
private fun ServersDarkPreview() {
    SafeNetVpnTheme(themeMode = ThemeMode.DARK) {
        ServerListContent(previewServersUiState(), canRequestAds = false, onEvent = {})
    }
}

@Preview(name = "Servers Light", showBackground = true, widthDp = 360)
@Composable
private fun ServersLightPreview() {
    SafeNetVpnTheme(themeMode = ThemeMode.LIGHT) {
        ServerListContent(previewServersUiState(), canRequestAds = false, onEvent = {})
    }
}
