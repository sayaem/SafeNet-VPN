package com.example.ui.screens.splash

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.domain.model.ThemeMode
import com.example.ui.theme.BrightCyan
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.SafeNetVpnTheme
import kotlinx.coroutines.delay

@Composable
fun SplashScreen(
    onNavigateToOnboarding: () -> Unit,
    onNavigateToHome: () -> Unit,
    viewModel: SplashViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        viewModel.effect.collect { effect ->
            when (effect) {
                SplashEffect.NavigateToOnboarding -> onNavigateToOnboarding()
                SplashEffect.NavigateToHome -> onNavigateToHome()
            }
        }
    }

    SplashScreenContent(isExiting = uiState is SplashUiState.Exiting)
}

@Composable
fun SplashScreenContent(
    isExiting: Boolean = false
) {
    var logoStarted by remember { mutableStateOf(false) }
    var textStarted by remember { mutableStateOf(false) }
    var progressStarted by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        logoStarted = true
        progressStarted = true
        delay(150L)
        textStarted = true
    }

    val exitAlpha by animateFloatAsState(
        targetValue = if (isExiting) 0f else 1f,
        animationSpec = tween(durationMillis = 250, easing = FastOutSlowInEasing),
        label = "splash_exit_alpha"
    )

    val logoAlpha by animateFloatAsState(
        targetValue = if (logoStarted) 1f else 0f,
        animationSpec = tween(durationMillis = 600, easing = FastOutSlowInEasing),
        label = "logo_alpha"
    )
    val logoScale by animateFloatAsState(
        targetValue = if (logoStarted) 1f else 0.85f,
        animationSpec = tween(durationMillis = 600, easing = FastOutSlowInEasing),
        label = "logo_scale"
    )

    val textAlpha by animateFloatAsState(
        targetValue = if (textStarted) 1f else 0f,
        animationSpec = tween(durationMillis = 500, easing = FastOutSlowInEasing),
        label = "text_alpha"
    )
    val textSlideY by animateFloatAsState(
        targetValue = if (textStarted) 0f else 12f,
        animationSpec = tween(durationMillis = 500, easing = FastOutSlowInEasing),
        label = "text_slide"
    )

    val progressFraction by animateFloatAsState(
        targetValue = if (progressStarted) 1f else 0f,
        animationSpec = tween(durationMillis = 1400, easing = FastOutSlowInEasing),
        label = "splash_progress"
    )

    val infiniteTransition = rememberInfiniteTransition(label = "splash_ambient")
    val glowAlpha by infiniteTransition.animateFloat(
        initialValue = 0.12f,
        targetValue = 0.22f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "glow_breathing"
    )
    val shimmerOffset by infiniteTransition.animateFloat(
        initialValue = -0.4f,
        targetValue = 1.4f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1100, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "progress_shimmer"
    )

    val bgColor = MaterialTheme.colorScheme.background
    val onBg = MaterialTheme.colorScheme.onBackground
    val onSurfaceVar = MaterialTheme.colorScheme.onSurfaceVariant

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .alpha(exitAlpha)
            .background(bgColor)
            .drawBehind {
                // Subtle top violet glow (< 12% alpha) and bottom cyan glow (< 12% alpha)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(ElectricViolet.copy(alpha = 0.11f), Color.Transparent),
                        center = Offset(size.width * 0.5f, size.height * 0.08f),
                        radius = size.maxDimension * 0.45f
                    )
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(BrightCyan.copy(alpha = 0.10f), Color.Transparent),
                        center = Offset(size.width * 0.5f, size.height * 0.94f),
                        radius = size.maxDimension * 0.45f
                    )
                )
            }
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        val maxLogoSize = (maxWidth * 0.24f).coerceAtMost(88.dp).coerceAtMost(maxHeight * 0.22f)
        val glowSize = maxLogoSize * (120f / 88f)
        val gapLogoToName = if (maxHeight < 500.dp) 12.dp else 24.dp

        // Centered emblem + title + tagline
        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier.size(glowSize),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                ElectricViolet.copy(alpha = glowAlpha),
                                BrightCyan.copy(alpha = glowAlpha * 0.7f),
                                Color.Transparent
                            ),
                            center = Offset(size.width / 2f, size.height / 2f),
                            radius = size.minDimension / 2f
                        )
                    )
                }
                Image(
                    painter = painterResource(id = R.drawable.ic_splash_shield),
                    contentDescription = "SafeNet VPN Logo",
                    modifier = Modifier
                        .size(maxLogoSize)
                        .scale(logoScale)
                        .alpha(logoAlpha)
                )
            }

            Spacer(modifier = Modifier.height(gapLogoToName))

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .offset(y = textSlideY.dp)
                    .alpha(textAlpha)
            ) {
                Text(
                    text = "SafeNet VPN",
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.5.sp
                    ),
                    color = onBg,
                    maxLines = 1
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Secure. Private. Fast.",
                    style = MaterialTheme.typography.bodySmall,
                    color = onSurfaceVar,
                    maxLines = 1
                )
            }
        }

        // Bottom thin progress line + version label (48dp above nav bar inset)
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = if (maxHeight < 500.dp) 18.dp else 48.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .width(120.dp)
                    .height(2.dp)
                    .clip(RoundedCornerShape(1.dp))
                    .background(onSurfaceVar.copy(alpha = 0.16f))
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth(progressFraction)
                        .height(2.dp)
                ) {
                    drawRect(
                        brush = Brush.horizontalGradient(
                            colors = listOf(
                                ElectricViolet,
                                BrightCyan,
                                Color.White.copy(alpha = 0.85f),
                                BrightCyan
                            ),
                            startX = (shimmerOffset - 0.3f) * size.width,
                            endX = (shimmerOffset + 0.3f) * size.width
                        )
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "v1.0",
                style = MaterialTheme.typography.labelSmall,
                color = onSurfaceVar.copy(alpha = 0.5f),
                maxLines = 1
            )
        }
    }
}

@Preview(name = "Splash Dark", showBackground = true)
@Composable
private fun SplashDarkPreview() {
    SafeNetVpnTheme(themeMode = ThemeMode.DARK) {
        SplashScreenContent()
    }
}

@Preview(name = "Splash Light", showBackground = true)
@Composable
private fun SplashLightPreview() {
    SafeNetVpnTheme(themeMode = ThemeMode.LIGHT) {
        SplashScreenContent()
    }
}
