package com.example.ui.screens.splash

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.example.ui.components.SafeNetBackground
import com.example.ui.theme.LocalSafeNetColors

@Composable
fun SplashScreen(
    onNavigateToOnboarding: () -> Unit,
    onNavigateToHome: () -> Unit,
    viewModel: SplashViewModel = hiltViewModel()
) {
    val ext = LocalSafeNetColors.current
    var visible by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        visible = true
        viewModel.effect.collect { effect ->
            when (effect) {
                SplashEffect.NavigateToOnboarding -> onNavigateToOnboarding()
                SplashEffect.NavigateToHome -> onNavigateToHome()
            }
        }
    }

    val logoScale by animateFloatAsState(
        targetValue = if (visible) 1f else 0.72f,
        animationSpec = tween(durationMillis = 700, easing = FastOutSlowInEasing),
        label = "splash_scale"
    )
    val logoAlpha by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(durationMillis = 650),
        label = "splash_alpha"
    )

    val infiniteTransition = rememberInfiniteTransition(label = "splash_glow")
    val pulse by infiniteTransition.animateFloat(
        initialValue = 0.88f,
        targetValue = 1.15f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse"
    )

    SafeNetBackground {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier
                    .scale(logoScale)
                    .alpha(logoAlpha)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(168.dp)
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val cx = size.width / 2f
                        val cy = size.height / 2f
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    ext.violetGlow.copy(alpha = 0.45f),
                                    ext.cyanGlow.copy(alpha = 0.2f),
                                    Color.Transparent
                                ),
                                center = Offset(cx, cy),
                                radius = (size.minDimension / 2f) * pulse
                            )
                        )
                        val w = size.width
                        val h = size.height
                        val shieldPath = Path().apply {
                            moveTo(w * 0.5f, h * 0.16f)
                            lineTo(w * 0.80f, h * 0.28f)
                            lineTo(w * 0.80f, h * 0.54f)
                            cubicTo(w * 0.80f, h * 0.72f, w * 0.64f, h * 0.82f, w * 0.5f, h * 0.88f)
                            cubicTo(w * 0.36f, h * 0.82f, w * 0.20f, h * 0.72f, w * 0.20f, h * 0.54f)
                            lineTo(w * 0.20f, h * 0.28f)
                            close()
                        }
                        drawPath(
                            path = shieldPath,
                            brush = Brush.linearGradient(
                                colors = listOf(ext.gradientStart, ext.gradientEnd),
                                start = Offset(w * 0.2f, h * 0.16f),
                                end = Offset(w * 0.8f, h * 0.88f)
                            ),
                            style = Stroke(width = 10f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                        )
                        drawPath(
                            path = shieldPath,
                            brush = Brush.linearGradient(
                                colors = listOf(
                                    ext.gradientStart.copy(alpha = 0.26f),
                                    ext.gradientEnd.copy(alpha = 0.18f)
                                )
                            )
                        )
                        // Keyhole inner emblem
                        drawCircle(
                            color = Color.White,
                            radius = w * 0.065f,
                            center = Offset(w * 0.5f, h * 0.47f)
                        )
                        drawLine(
                            color = Color.White,
                            start = Offset(w * 0.5f, h * 0.50f),
                            end = Offset(w * 0.5f, h * 0.63f),
                            strokeWidth = 10f,
                            cap = StrokeCap.Round
                        )
                    }
                }
                Spacer(modifier = Modifier.height(20.dp))
                Text(
                    text = "SafeNet VPN",
                    style = MaterialTheme.typography.displayLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "ENCRYPTED · AD-FREE · ONE TAP",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = ext.cyanGlow
                )
            }
        }
    }
}
