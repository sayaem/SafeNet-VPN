package com.example.ui.screens.servers

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ads.AdaptiveBannerAd
import com.example.core.Formatters
import com.example.domain.model.VpnServer
import com.example.ui.components.GlassCard
import com.example.ui.components.SafeNetBackground
import com.example.ui.theme.LocalSafeNetColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ServerListScreen(
    canRequestAds: Boolean,
    onNavigateBackToHome: () -> Unit,
    onNavigateToPremium: () -> Unit,
    viewModel: ServerListViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val ext = LocalSafeNetColors.current

    LaunchedEffect(Unit) {
        viewModel.effect.collect { effect ->
            when (effect) {
                ServerListEffect.NavigateBackToHome -> onNavigateBackToHome()
                ServerListEffect.NavigateToPremium -> onNavigateToPremium()
                is ServerListEffect.ShowMessage -> snackbarHostState.showSnackbar(effect.text)
            }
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
                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier
                        .widthIn(max = 600.dp)
                        .fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "VPN Gate Relays",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "Live volunteer OpenVPN servers sorted by score",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (state.isFastPassActive) {
                        Surface(
                            shape = CircleShape,
                            color = ext.warning.copy(alpha = 0.2f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Filled.Bolt, contentDescription = null, tint = ext.warning, modifier = Modifier.size(14.dp))
                                Text("FAST PASS", style = MaterialTheme.typography.labelSmall, color = ext.warning)
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = state.searchQuery,
                    onValueChange = { viewModel.onEvent(ServerListEvent.SearchChanged(it)) },
                    placeholder = { Text("Search country, IP, or operator") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    trailingIcon = {
                        if (state.searchQuery.isNotEmpty()) {
                            IconButton(onClick = { viewModel.onEvent(ServerListEvent.SearchChanged("")) }) {
                                Icon(Icons.Filled.Close, contentDescription = "Clear search")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(18.dp),
                    colors = OutlinedTextFieldDefaults.colors(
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

                Row(
                    modifier = Modifier
                        .widthIn(max = 600.dp)
                        .fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ServerTab.entries.forEach { tab ->
                        val selected = state.selectedTab == tab
                        FilterChip(
                            selected = selected,
                            onClick = { viewModel.onEvent(ServerListEvent.SelectTab(tab)) },
                            label = { Text(tab.label, maxLines = 1) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ext.violetGlow,
                                selectedLabelColor = Color.White
                            ),
                            modifier = Modifier.testTag("server_tab_${tab.name.lowercase()}")
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                PullToRefreshBox(
                    isRefreshing = state.isRefreshing,
                    onRefresh = { viewModel.onEvent(ServerListEvent.Refresh) },
                    modifier = Modifier
                        .weight(1f)
                        .widthIn(max = 600.dp)
                        .fillMaxWidth()
                ) {
                    when {
                        state.isLoading -> {
                            ShimmerServerList()
                        }
                        state.errorMessage != null && state.servers.isEmpty() -> {
                            EmptyOrErrorState(
                                title = "Unable to Reach VPN Gate",
                                subtitle = state.errorMessage ?: "Please check your internet connection.",
                                showRetry = true,
                                onRetry = { viewModel.onEvent(ServerListEvent.Refresh) }
                            )
                        }
                        state.servers.isEmpty() -> {
                            val (title, subtitle) = when (state.selectedTab) {
                                ServerTab.FAVORITES -> "No Favorite Servers" to "Tap the star icon on any server to pin it here."
                                ServerTab.RECENT -> "No Recent Connections" to "Servers you connect to will appear here."
                                else -> "No Matching Servers" to "Try clearing your search filter or pull to refresh."
                            }
                            EmptyOrErrorState(
                                title = title,
                                subtitle = subtitle,
                                showRetry = state.selectedTab == ServerTab.ALL,
                                onRetry = { viewModel.onEvent(ServerListEvent.Refresh) }
                            )
                        }
                        else -> {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(top = 4.dp, bottom = 16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                item(key = "auto_best") {
                                    GlassCard(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("server_auto_best_card"),
                                        borderColor = ext.cyanGlow.copy(alpha = 0.55f),
                                        onClick = { viewModel.onEvent(ServerListEvent.SelectAutoBest) }
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(16.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Row(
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
                                                    Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = Color.White)
                                                }
                                                Column {
                                                    Text("Auto (Best Server)", style = MaterialTheme.typography.titleMedium)
                                                    Text(
                                                        "Lowest latency & highest VPN Gate score",
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                            }
                                            Text("BEST", style = MaterialTheme.typography.labelMedium, color = ext.cyanGlow)
                                        }
                                    }
                                }

                                items(state.servers, key = { it.ip }) { server ->
                                    ServerItemCard(
                                        server = server,
                                        isSelected = server.ip == state.selectedServerIp,
                                        onClick = { viewModel.onEvent(ServerListEvent.SelectServer(server)) },
                                        onToggleFavorite = { viewModel.onEvent(ServerListEvent.ToggleFavorite(server)) }
                                    )
                                }
                            }
                        }
                    }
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
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = server.flagEmoji,
                    style = MaterialTheme.typography.headlineMedium
                )
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = server.countryLong,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (server.isFast) {
                            Surface(
                                shape = CircleShape,
                                color = ext.cyanGlow.copy(alpha = 0.18f)
                            ) {
                                Text(
                                    text = "FAST",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = ext.cyanGlow,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    Text(
                        text = "${server.ip} · ${Formatters.formatSpeedBps(server.speedBps)} · Up ${Formatters.formatUptime(server.uptimeMs)}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = pingColor.copy(alpha = 0.16f)
                ) {
                    Text(
                        text = "${server.pingMs} ms",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = pingColor,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }

                SignalBars(pingMs = server.pingMs)

                IconButton(onClick = onToggleFavorite) {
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
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        for (bar in 1..4) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height((4 + bar * 3).dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(if (bar <= activeBars) activeColor else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.25f))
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
            GlassCard(modifier = Modifier.fillMaxWidth().height(72.dp).alpha(alpha), cornerRadius = 20.dp) {
                Row(
                    modifier = Modifier.fillMaxSize().padding(16.dp),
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
        Text(title, style = MaterialTheme.typography.titleLarge)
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
