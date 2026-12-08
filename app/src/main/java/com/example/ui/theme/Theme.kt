package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.example.domain.model.ThemeMode

@Immutable
data class SafeNetExtendedColors(
    val isDark: Boolean,
    val glassSurface: Color,
    val glassBorder: Color,
    val violetGlow: Color,
    val cyanGlow: Color,
    val connected: Color,
    val warning: Color,
    val softError: Color,
    val gradientStart: Color,
    val gradientEnd: Color
)

val LocalSafeNetColors = staticCompositionLocalOf {
    SafeNetExtendedColors(
        isDark = true,
        glassSurface = DarkGlassSurface,
        glassBorder = DarkGlassBorder,
        violetGlow = ElectricViolet,
        cyanGlow = BrightCyan,
        connected = ConnectedGreen,
        warning = WarningAmber,
        softError = SoftErrorRed,
        gradientStart = ElectricViolet,
        gradientEnd = BrightCyan
    )
}

private val SafeNetDarkColorScheme = darkColorScheme(
    primary = ElectricViolet,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF282159),
    onPrimaryContainer = Color(0xFFE6DEFF),
    secondary = BrightCyan,
    onSecondary = Color(0xFF042630),
    secondaryContainer = Color(0xFF0D3847),
    onSecondaryContainer = Color(0xFFBDF4FF),
    tertiary = ConnectedGreen,
    onTertiary = Color(0xFF052E16),
    background = DeepNavyBackground,
    onBackground = DarkOnBackground,
    surface = DeepNavySurface,
    onSurface = DarkOnBackground,
    surfaceVariant = DeepNavySurfaceVariant,
    onSurfaceVariant = DarkOnSurfaceVariant,
    outline = DarkGlassBorder,
    error = SoftErrorRed,
    onError = Color(0xFF450A0A)
)

private val SafeNetLightColorScheme = lightColorScheme(
    primary = LightElectricViolet,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFEBE6FF),
    onPrimaryContainer = Color(0xFF1F0E66),
    secondary = LightCyan,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD6F5FB),
    onSecondaryContainer = Color(0xFF063642),
    tertiary = LightConnectedGreen,
    onTertiary = Color.White,
    background = LightIceBackground,
    onBackground = LightOnBackground,
    surface = LightSurface,
    onSurface = LightOnBackground,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightOnSurfaceVariant,
    outline = LightGlassBorder,
    error = LightErrorRed,
    onError = Color.White
)

@Composable
fun SafeNetVpnTheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }

    val colorScheme = if (isDark) SafeNetDarkColorScheme else SafeNetLightColorScheme
    val extendedColors = if (isDark) {
        SafeNetExtendedColors(
            isDark = true,
            glassSurface = DarkGlassSurface,
            glassBorder = DarkGlassBorder,
            violetGlow = ElectricViolet,
            cyanGlow = BrightCyan,
            connected = ConnectedGreen,
            warning = WarningAmber,
            softError = SoftErrorRed,
            gradientStart = ElectricViolet,
            gradientEnd = BrightCyan
        )
    } else {
        SafeNetExtendedColors(
            isDark = false,
            glassSurface = LightGlassSurface,
            glassBorder = LightGlassBorder,
            violetGlow = LightElectricViolet,
            cyanGlow = LightCyan,
            connected = LightConnectedGreen,
            warning = WarningAmber,
            softError = LightErrorRed,
            gradientStart = LightElectricViolet,
            gradientEnd = LightCyan
        )
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = !isDark
                    isAppearanceLightNavigationBars = !isDark
                }
            }
        }
    }

    CompositionLocalProvider(LocalSafeNetColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = SafeNetTypography,
            shapes = SafeNetShapes,
            content = content
        )
    }
}
