package io.github.snowyen0909.adbinstaller

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// 取自圖示：夜藍的牆、門縫透出的暖黃燈光
private val Light = lightColorScheme(
    primary = Color(0xFF1D2B53), onPrimary = Color.White,
    primaryContainer = Color(0xFFFFDF8F), onPrimaryContainer = Color(0xFF1D2B53),
    background = Color(0xFFF7F7FA), onBackground = Color(0xFF171B28),
    surface = Color(0xFFF7F7FA), onSurface = Color(0xFF171B28),
    surfaceVariant = Color(0xFFE5E7EF), onSurfaceVariant = Color(0xFF565D70),
    surfaceContainerLow = Color.White, surfaceContainer = Color(0xFFEEEFF5),
    surfaceContainerHigh = Color(0xFFE7E9F1), surfaceContainerHighest = Color(0xFFE0E3EC),
    outline = Color(0xFF7D8498), outlineVariant = Color(0xFFD6D9E3),
    error = Color(0xFFB3352B), errorContainer = Color(0xFFFBE3DF), onErrorContainer = Color(0xFF6B1A13),
)
private val Dark = darkColorScheme(
    primary = Color(0xFFFFC94A), onPrimary = Color(0xFF1D2B53),
    primaryContainer = Color(0xFF27376A), onPrimaryContainer = Color(0xFFFFE3A0),
    background = Color(0xFF10131D), onBackground = Color(0xFFE5E7F0),
    surface = Color(0xFF10131D), onSurface = Color(0xFFE5E7F0),
    surfaceVariant = Color(0xFF2A2F40), onSurfaceVariant = Color(0xFFA9B0C3),
    surfaceContainerLow = Color(0xFF181C29), surfaceContainer = Color(0xFF1C2130),
    surfaceContainerHigh = Color(0xFF242A3B), surfaceContainerHighest = Color(0xFF2D3448),
    outline = Color(0xFF828AA0), outlineVariant = Color(0xFF323849),
    error = Color(0xFFFFB0A5), errorContainer = Color(0xFF4A1F1A), onErrorContainer = Color(0xFFFFDAD4),
)

@Composable
fun AppTheme(dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) =
    MaterialTheme(colorScheme = if (dark) Dark else Light, content = content)
