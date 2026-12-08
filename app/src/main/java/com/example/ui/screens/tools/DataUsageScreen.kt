package com.example.ui.screens.tools

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.Formatters
import com.example.domain.model.VpnServer
import com.example.ui.components.GlassCard
import com.example.ui.components.SafeNetBackground
import com.example.ui.theme.LocalSafeNetColors

@Composable
fun DataUsageScreen(
    onBack: () -> Unit,
    viewModel: DataUsageViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val ext = LocalSafeNetColors.current

    SafeNetBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier
                    .widthIn(max = 600.dp)
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }
                    Text(
                        text = "Data Usage",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (state.sessions.isNotEmpty()) {
                    IconButton(onClick = { viewModel.onEvent(DataUsageEvent.ClearHistory) }) {
                        Icon(
                            imageVector = Icons.Filled.DeleteOutline,
                            contentDescription = "Clear usage history",
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Column(
                modifier = Modifier
                    .widthIn(max = 600.dp)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    UsageChartRange.entries.forEachIndexed { idx, range ->
                        SegmentedButton(
                            selected = state.range == range,
                            onClick = { viewModel.onEvent(DataUsageEvent.SelectRange(range)) },
                            shape = SegmentedButtonDefaults.itemShape(idx, UsageChartRange.entries.size),
                            colors = SegmentedButtonDefaults.colors(
                                activeContainerColor = ext.violetGlow,
                                activeContentColor = MaterialTheme.colorScheme.onPrimary,
                                inactiveContainerColor = ext.glassSurface,
                                inactiveContentColor = MaterialTheme.colorScheme.onSurface
                            ),
                            label = {
                                Text(
                                    text = if (range == UsageChartRange.DAILY) "Daily (7d)" else "Weekly (4w)",
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        )
                    }
                }

                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Text(
                            text = "Total Tunnel Traffic: ${Formatters.formatBytes(state.totalBytes)}",
                            style = MaterialTheme.typography.titleMedium,
                            color = ext.cyanGlow
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        UsageBarChart(
                            buckets = state.buckets,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(160.dp)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceAround
                        ) {
                            state.buckets.forEach { b ->
                                Text(
                                    text = b.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                }

                Text(
                    text = "Session History",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )

                if (state.sessions.isEmpty()) {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "No VPN sessions recorded yet. Connect to a server to start tracking data usage.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(18.dp)
                        )
                    }
                } else {
                    state.sessions.forEach { session ->
                        GlassCard(cornerRadius = 18.dp, modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(
                                        text = VpnServer.countryCodeToFlag(session.countryShort),
                                        style = MaterialTheme.typography.headlineMedium,
                                        modifier = Modifier.wrapContentWidth()
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = session.serverCountry,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${Formatters.formatDuration(session.durationSeconds)} · ${session.protocol}",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                Column(
                                    horizontalAlignment = Alignment.End,
                                    modifier = Modifier.wrapContentWidth()
                                ) {
                                    Text(
                                        text = Formatters.formatBytes(session.downloadBytes + session.uploadBytes),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = ext.cyanGlow,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                    Text(
                                        text = "${session.blockedAdsCount} ads blocked",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ext.connected,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun UsageBarChart(
    buckets: List<ChartBucket>,
    modifier: Modifier = Modifier
) {
    val ext = LocalSafeNetColors.current
    Canvas(modifier = modifier) {
        if (buckets.isEmpty()) return@Canvas
        val maxBytes = buckets.maxOf { it.totalBytes }.coerceAtLeast(1024L).toFloat()
        val slotW = size.width / buckets.size
        val barW = (slotW * 0.48f).coerceAtMost(44f)

        buckets.forEachIndexed { idx, bucket ->
            val ratio = (bucket.totalBytes.toFloat() / maxBytes).coerceIn(0.05f, 1f)
            val barH = size.height * ratio
            val x = idx * slotW + (slotW - barW) / 2f
            val y = size.height - barH
            drawRoundRect(
                brush = Brush.verticalGradient(listOf(ext.cyanGlow, ext.violetGlow)),
                topLeft = Offset(x, y),
                size = Size(barW, barH),
                cornerRadius = CornerRadius(12f, 12f)
            )
        }
    }
}
