package com.example.ui.screens.onboarding

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.example.ui.components.SafeNetBackground
import com.example.ui.theme.LocalSafeNetColors
import kotlinx.coroutines.launch
import kotlin.math.cos
import kotlin.math.sin

private data class OnboardingPageData(
    val badge: String,
    val title: String,
    val description: String
)

private val onboardingPages = listOf(
    OnboardingPageData(
        badge = "ZERO-EXPOSURE TUNNEL",
        title = "Encrypted Privacy Everywhere",
        description = "Shield your browsing on public Wi-Fi with one-tap OpenVPN tunneling, Kill Switch protection, and strict split-tunnel control."
    ),
    OnboardingPageData(
        badge = "INTELLIGENT ROUTING",
        title = "Blazing Global Speeds",
        description = "Automatically connects to high-score low-ping relay servers worldwide, with real-time throughput graphs and built-in speed diagnostics."
    ),
    OnboardingPageData(
        badge = "ADGUARD DNS SHIELD",
        title = "Block Ads & Trackers at DNS Level",
        description = "Intercept intrusive ads, telemetry trackers, and malicious domains before a single byte ever reaches your apps."
    )
)

@Composable
fun OnboardingScreen(
    onFinished: () -> Unit,
    viewModel: OnboardingViewModel = hiltViewModel()
) {
    val pagerState = rememberPagerState(pageCount = { onboardingPages.size })
    val scope = rememberCoroutineScope()
    val ext = LocalSafeNetColors.current

    LaunchedEffect(Unit) {
        viewModel.effect.collect { effect ->
            when (effect) {
                OnboardingEffect.NavigateHome -> onFinished()
            }
        }
    }

    LaunchedEffect(pagerState.currentPage) {
        viewModel.onEvent(OnboardingEvent.PageChanged(pagerState.currentPage))
    }

    SafeNetBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(
                    onClick = { viewModel.onEvent(OnboardingEvent.CompleteOnboarding) },
                    modifier = Modifier.testTag("onboarding_skip_button")
                ) {
                    Text("Skip", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) { page ->
                val data = onboardingPages[page]
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 520.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    OnboardingIllustration(
                        pageIndex = page,
                        modifier = Modifier.size(250.dp)
                    )
                    Spacer(modifier = Modifier.height(32.dp))
                    Text(
                        text = data.badge,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = ext.cyanGlow
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = data.title,
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = data.description,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 8.dp)
                    )
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                repeat(onboardingPages.size) { idx ->
                    val width by animateDpAsState(
                        targetValue = if (pagerState.currentPage == idx) 28.dp else 8.dp,
                        label = "dot_width"
                    )
                    Box(
                        modifier = Modifier
                            .height(8.dp)
                            .width(width)
                            .clip(CircleShape)
                            .background(
                                if (pagerState.currentPage == idx) ext.cyanGlow
                                else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.3f)
                            )
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            val isLast = pagerState.currentPage == onboardingPages.lastIndex
            Button(
                onClick = {
                    if (isLast) {
                        viewModel.onEvent(OnboardingEvent.CompleteOnboarding)
                    } else {
                        scope.launch {
                            pagerState.animateScrollToPage(pagerState.currentPage + 1)
                        }
                    }
                },
                modifier = Modifier
                    .widthIn(max = 460.dp)
                    .fillMaxWidth()
                    .height(56.dp)
                    .testTag("onboarding_next_button"),
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = ext.violetGlow,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            ) {
                Text(
                    text = if (isLast) "Get Started" else "Continue",
                    style = MaterialTheme.typography.titleMedium
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@Composable
private fun OnboardingIllustration(
    pageIndex: Int,
    modifier: Modifier = Modifier
) {
    val ext = LocalSafeNetColors.current
    val transition = rememberInfiniteTransition(label = "onboarding_canvas")
    val angle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(9000, easing = LinearEasing)),
        label = "orbit"
    )
    val pulse by transition.animateFloat(
        initialValue = 0.85f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(tween(1800), RepeatMode.Reverse),
        label = "pulse"
    )

                val needleColor = MaterialTheme.colorScheme.onBackground
                Canvas(modifier = modifier) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val r = size.minDimension * 0.42f

        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(ext.violetGlow.copy(alpha = 0.25f), Color.Transparent),
                center = Offset(cx, cy),
                radius = r * 1.25f * pulse
            )
        )

        when (pageIndex) {
            0 -> {
                // Privacy: Orbiting encryption rings + central lock shield
                rotate(angle, pivot = Offset(cx, cy)) {
                    drawArc(
                        brush = Brush.sweepGradient(listOf(ext.violetGlow, ext.cyanGlow, Color.Transparent)),
                        startAngle = 0f,
                        sweepAngle = 250f,
                        useCenter = false,
                        topLeft = Offset(cx - r, cy - r),
                        size = Size(r * 2, r * 2),
                        style = Stroke(width = 6f, cap = StrokeCap.Round)
                    )
                }
                rotate(-angle * 0.7f, pivot = Offset(cx, cy)) {
                    drawArc(
                        color = ext.cyanGlow.copy(alpha = 0.5f),
                        startAngle = 40f,
                        sweepAngle = 190f,
                        useCenter = false,
                        topLeft = Offset(cx - r * 0.74f, cy - r * 0.74f),
                        size = Size(r * 1.48f, r * 1.48f),
                        style = Stroke(width = 4f, cap = StrokeCap.Round)
                    )
                }
                // Central Lock
                drawRoundRect(
                    brush = Brush.linearGradient(listOf(ext.violetGlow, ext.cyanGlow)),
                    topLeft = Offset(cx - r * 0.26f, cy - r * 0.06f),
                    size = Size(r * 0.52f, r * 0.40f),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(16f, 16f)
                )
                drawArc(
                    color = ext.cyanGlow,
                    startAngle = 180f,
                    sweepAngle = 180f,
                    useCenter = false,
                    topLeft = Offset(cx - r * 0.16f, cy - r * 0.30f),
                    size = Size(r * 0.32f, r * 0.36f),
                    style = Stroke(width = 8f, cap = StrokeCap.Round)
                )
            }
            1 -> {
                // Speed: Sweeping speedometer arc + velocity nodes
                drawArc(
                    color = ext.glassBorder,
                    startAngle = 140f,
                    sweepAngle = 260f,
                    useCenter = false,
                    topLeft = Offset(cx - r, cy - r),
                    size = Size(r * 2, r * 2),
                    style = Stroke(width = 12f, cap = StrokeCap.Round)
                )
                val sweep = 130f + 95f * ((pulse - 0.85f) / 0.23f)
                drawArc(
                    brush = Brush.linearGradient(listOf(ext.violetGlow, ext.cyanGlow)),
                    startAngle = 140f,
                    sweepAngle = sweep,
                    useCenter = false,
                    topLeft = Offset(cx - r, cy - r),
                    size = Size(r * 2, r * 2),
                    style = Stroke(width = 14f, cap = StrokeCap.Round)
                )
                val needleRad = Math.toRadians((140f + sweep).toDouble())
                val nx = cx + cos(needleRad).toFloat() * r * 0.72f
                val ny = cy + sin(needleRad).toFloat() * r * 0.72f
                drawLine(
                    color = needleColor,
                    start = Offset(cx, cy),
                    end = Offset(nx, ny),
                    strokeWidth = 7f,
                    cap = StrokeCap.Round
                )
                drawCircle(color = ext.cyanGlow, radius = 12f, center = Offset(cx, cy))
            }
            else -> {
                // Ad Blocking: Hexagonal shield + deflected tracker dots
                val hex = Path().apply {
                    for (i in 0 until 6) {
                        val rad = Math.toRadians((i * 60 - 90).toDouble())
                        val px = cx + cos(rad).toFloat() * r * 0.72f
                        val py = cy + sin(rad).toFloat() * r * 0.72f
                        if (i == 0) moveTo(px, py) else lineTo(px, py)
                    }
                    close()
                }
                drawPath(
                    path = hex,
                    brush = Brush.linearGradient(listOf(ext.violetGlow.copy(alpha = 0.35f), ext.connected.copy(alpha = 0.28f)))
                )
                drawPath(
                    path = hex,
                    brush = Brush.linearGradient(listOf(ext.cyanGlow, ext.connected)),
                    style = Stroke(width = 7f)
                )
                // Checkmark inside hexagon
                val check = Path().apply {
                    moveTo(cx - r * 0.22f, cy + r * 0.02f)
                    lineTo(cx - r * 0.04f, cy + r * 0.20f)
                    lineTo(cx + r * 0.26f, cy - r * 0.16f)
                }
                drawPath(
                    path = check,
                    color = ext.connected,
                    style = Stroke(width = 10f, cap = StrokeCap.Round)
                )
                // Deflected outer nodes
                for (i in 0 until 5) {
                    val rad = Math.toRadians((angle + i * 72).toDouble())
                    val px = cx + cos(rad).toFloat() * r * 1.05f
                    val py = cy + sin(rad).toFloat() * r * 1.05f
                    drawCircle(
                        color = ext.softError.copy(alpha = 0.8f),
                        radius = 7f,
                        center = Offset(px, py)
                    )
                }
            }
        }
    }
}
