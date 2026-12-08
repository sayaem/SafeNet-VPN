package com.example.ui.screens.tools

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.Formatters
import com.example.data.repository.SpeedTestPhase
import com.example.ui.components.GlassCard
import com.example.ui.components.SafeNetBackground
import com.example.ui.theme.LocalSafeNetColors
import java.util.Locale

@Composable
fun SpeedTestScreen(
    onBack: () -> Unit,
    viewModel: SpeedTestViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val ext = LocalSafeNetColors.current

    val animatedGauge by animateFloatAsState(
        targetValue = (state.liveMbps / 150.0).toFloat().coerceIn(0f, 1f),
        animationSpec = tween(250),
        label = "speed_gauge"
    )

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
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                    Text("Speed Test", style = MaterialTheme.typography.headlineMedium)
                }
                if (state.history.isNotEmpty()) {
                    IconButton(onClick = { viewModel.onEvent(SpeedTestEvent.ClearHistory) }) {
                        Icon(Icons.Filled.DeleteOutline, contentDescription = "Clear speed test history")
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Animated Radial Speedometer Gauge
            Box(
                modifier = Modifier.size(230.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val stroke = 20f
                    val arcSize = Size(size.width - stroke * 2, size.height - stroke * 2)
                    val topLeft = Offset(stroke, stroke)
                    drawArc(
                        color = ext.glassBorder,
                        startAngle = 140f,
                        sweepAngle = 260f,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = stroke, cap = StrokeCap.Round)
                    )
                    drawArc(
                        brush = Brush.linearGradient(listOf(ext.violetGlow, ext.cyanGlow)),
                        startAngle = 140f,
                        sweepAngle = 260f * animatedGauge,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = stroke, cap = StrokeCap.Round)
                    )
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = String.format(Locale.US, "%.1f", state.liveMbps),
                        style = MaterialTheme.typography.displayLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Mbps",
                        style = MaterialTheme.typography.titleMedium,
                        color = ext.cyanGlow
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = when (state.phase) {
                            SpeedTestPhase.IDLE -> "Ready"
                            SpeedTestPhase.PING -> "Measuring Ping..."
                            SpeedTestPhase.DOWNLOAD -> "Testing Download..."
                            SpeedTestPhase.UPLOAD -> "Testing Upload..."
                            SpeedTestPhase.COMPLETE -> "Test Complete"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            state.errorMessage?.let { err ->
                Text(err, color = ext.softError, style = MaterialTheme.typography.bodyMedium)
                Spacer(modifier = Modifier.height(8.dp))
            }

            Row(
                modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MetricBox("PING", "${state.pingMs} ms", ext.warning, Modifier.weight(1f))
                MetricBox("DOWNLOAD", String.format(Locale.US, "%.1f Mbps", state.downloadMbps), ext.cyanGlow, Modifier.weight(1f))
                MetricBox("UPLOAD", String.format(Locale.US, "%.1f Mbps", state.uploadMbps), ext.violetGlow, Modifier.weight(1f))
            }

            Spacer(modifier = Modifier.height(16.dp))

            Button(
                onClick = { viewModel.onEvent(SpeedTestEvent.StartTest) },
                enabled = !state.isRunning,
                modifier = Modifier
                    .widthIn(max = 600.dp)
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("speed_test_start_button"),
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.buttonColors(containerColor = ext.violetGlow, contentColor = Color.White)
            ) {
                Text(if (state.isRunning) "Testing..." else "Run Speed Test")
            }

            Spacer(modifier = Modifier.height(20.dp))

            Column(
                modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Recent Results", style = MaterialTheme.typography.titleLarge)
                if (state.history.isEmpty()) {
                    Text(
                        "No speed tests recorded yet. Tap Run Speed Test above.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    state.history.forEach { item ->
                        GlassCard(cornerRadius = 18.dp, modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = "${item.serverLabel} (${if (item.viaVpn) "VPN" else "Direct"})",
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                    Text(
                                        text = Formatters.formatDateTime(item.timestampMillis),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = String.format(Locale.US, "↓ %.1f  ↑ %.1f Mbps", item.downloadMbps, item.uploadMbps),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = ext.cyanGlow
                                    )
                                    Text(
                                        text = "Ping ${item.pingMs} ms",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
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
private fun MetricBox(label: String, value: String, color: Color, modifier: Modifier = Modifier) {
    GlassCard(modifier = modifier, cornerRadius = 18.dp) {
        Column(modifier = Modifier.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(modifier = Modifier.height(4.dp))
            Text(value, style = MaterialTheme.typography.titleMedium, color = color)
        }
    }
}
