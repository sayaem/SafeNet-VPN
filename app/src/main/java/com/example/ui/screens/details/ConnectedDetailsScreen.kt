package com.example.ui.screens.details

import android.app.Activity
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.Formatters
import com.example.domain.model.TrafficSample
import com.example.domain.model.VpnConnectionState
import com.example.ui.components.GlassCard
import com.example.ui.components.SafeNetBackground
import com.example.ui.theme.LocalSafeNetColors

@Composable
fun ConnectedDetailsScreen(
    onBack: () -> Unit,
    viewModel: ConnectedDetailsViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val ext = LocalSafeNetColors.current
    val activity = LocalContext.current as? Activity

    LaunchedEffect(Unit) {
        viewModel.effect.collect { effect ->
            if (effect is ConnectedDetailsEffect.NavigateBack) onBack()
        }
    }

    val connected = state.connectionState as? VpnConnectionState.Connected

    SafeNetBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("details_back_button")) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
                Text("Live Tunnel Details", style = MaterialTheme.typography.headlineMedium)
            }

            Spacer(modifier = Modifier.height(14.dp))

            Column(
                modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Header status card
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(20.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = connected?.let { "${it.server.flagEmoji} ${it.server.countryLong}" } ?: "Disconnected",
                                style = MaterialTheme.typography.titleLarge
                            )
                            Text(
                                text = connected?.let { "Server IP: ${it.server.ip}" } ?: "No active tunnel",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = Formatters.formatDuration(state.elapsedSeconds),
                            style = MaterialTheme.typography.headlineMedium,
                            color = ext.connected
                        )
                    }
                }

                // Live Animated Speed Graph (Canvas Line Chart)
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Live Throughput", style = MaterialTheme.typography.titleMedium)
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text("● Down", style = MaterialTheme.typography.labelSmall, color = ext.cyanGlow)
                                Text("● Up", style = MaterialTheme.typography.labelSmall, color = ext.violetGlow)
                            }
                        }
                        Spacer(modifier = Modifier.height(14.dp))
                        LiveSpeedLineChart(
                            samples = state.trafficStats.history,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(160.dp)
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                "↓ ${Formatters.formatSpeedBps(state.trafficStats.downloadSpeedBps)}",
                                style = MaterialTheme.typography.titleMedium,
                                color = ext.cyanGlow
                            )
                            Text(
                                "↑ ${Formatters.formatSpeedBps(state.trafficStats.uploadSpeedBps)}",
                                style = MaterialTheme.typography.titleMedium,
                                color = ext.violetGlow
                            )
                        }
                    }
                }

                // Session Metrics
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        DetailRow("Data Downloaded", Formatters.formatBytes(state.trafficStats.sessionDownloadBytes))
                        DetailRow("Data Uploaded", Formatters.formatBytes(state.trafficStats.sessionUploadBytes))
                        DetailRow(
                            "Total Session Traffic",
                            Formatters.formatBytes(
                                state.trafficStats.sessionDownloadBytes + state.trafficStats.sessionUploadBytes
                            )
                        )
                        DetailRow("Protocol", connected?.protocol?.displayName ?: "OpenVPN (UDP)")
                        DetailRow("DNS Resolver", connected?.resolvedDns ?: "AdGuard DNS")
                        DetailRow("Blocked Queries", "${state.trafficStats.blockedQueriesSession}")
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                Button(
                    onClick = { viewModel.onEvent(ConnectedDetailsEvent.Disconnect, activity) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("details_disconnect_button"),
                    shape = RoundedCornerShape(18.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ext.softError,
                        contentColor = Color.White
                    )
                ) {
                    Icon(Icons.Filled.PowerSettingsNew, contentDescription = null)
                    Spacer(modifier = Modifier.padding(horizontal = 4.dp))
                    Text("Disconnect Tunnel", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                }
            }
        }
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.titleMedium)
    }
}

@Composable
private fun LiveSpeedLineChart(
    samples: List<TrafficSample>,
    modifier: Modifier = Modifier
) {
    val ext = LocalSafeNetColors.current
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        // Subtle horizontal grid lines
        for (i in 1..3) {
            val y = h * (i / 4f)
            drawLine(
                color = ext.glassBorder,
                start = Offset(0f, y),
                end = Offset(w, y),
                strokeWidth = 1.5f
            )
        }

        if (samples.size < 2) {
            drawLine(
                color = ext.cyanGlow.copy(alpha = 0.4f),
                start = Offset(0f, h * 0.85f),
                end = Offset(w, h * 0.85f),
                strokeWidth = 4f,
                cap = StrokeCap.Round
            )
            return@Canvas
        }

        val maxVal = samples.maxOf { maxOf(it.downloadBps, it.uploadBps) }.coerceAtLeast(10_000L).toFloat()

        fun buildLinePath(selector: (TrafficSample) -> Long): Pair<Path, Path> {
            val line = Path()
            val fill = Path()
            val stepX = w / (samples.size - 1).coerceAtLeast(1)
            samples.forEachIndexed { idx, s ->
                val x = idx * stepX
                val ratio = (selector(s).toFloat() / maxVal).coerceIn(0f, 1f)
                val y = h - (ratio * h * 0.85f) - h * 0.08f
                if (idx == 0) {
                    line.moveTo(x, y)
                    fill.moveTo(x, h)
                    fill.lineTo(x, y)
                } else {
                    line.lineTo(x, y)
                    fill.lineTo(x, y)
                }
            }
            fill.lineTo(w, h)
            fill.close()
            return line to fill
        }

        val (dlLine, dlFill) = buildLinePath { it.downloadBps }
        drawPath(
            path = dlFill,
            brush = Brush.verticalGradient(listOf(ext.cyanGlow.copy(alpha = 0.28f), Color.Transparent))
        )
        drawPath(path = dlLine, color = ext.cyanGlow, style = Stroke(width = 5f, cap = StrokeCap.Round))

        val (ulLine, _) = buildLinePath { it.uploadBps }
        drawPath(path = ulLine, color = ext.violetGlow, style = Stroke(width = 4f, cap = StrokeCap.Round))
    }
}
