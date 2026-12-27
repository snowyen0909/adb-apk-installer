package io.github.snowyen0909.adbinstaller

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val Light = lightColorScheme(
    primary = Color(0xFF1F6F5C), onPrimary = Color.White,
    primaryContainer = Color(0xFFCDEBDF), onPrimaryContainer = Color(0xFF0B3B30),
    background = Color(0xFFF6F9F7), onBackground = Color(0xFF16211D),
    surface = Color(0xFFF6F9F7), onSurface = Color(0xFF16211D),
    surfaceVariant = Color(0xFFE4ECE8), onSurfaceVariant = Color(0xFF50605A),
    surfaceContainerLow = Color.White, surfaceContainer = Color(0xFFEDF3F0),
    surfaceContainerHigh = Color(0xFFE6EEEA), surfaceContainerHighest = Color(0xFFDFE8E4),
    outline = Color(0xFF7B8B85), outlineVariant = Color(0xFFD3DDD8),
    error = Color(0xFFB3352B), errorContainer = Color(0xFFFBE3DF), onErrorContainer = Color(0xFF6B1A13),
)
private val Dark = darkColorScheme(
    primary = Color(0xFF7FD3B8), onPrimary = Color(0xFF06382C),
    primaryContainer = Color(0xFF18493C), onPrimaryContainer = Color(0xFFC3EFDF),
    background = Color(0xFF101614), onBackground = Color(0xFFE2EAE6),
    surface = Color(0xFF101614), onSurface = Color(0xFFE2EAE6),
    surfaceVariant = Color(0xFF2A3431), onSurfaceVariant = Color(0xFFA5B4AE),
    surfaceContainerLow = Color(0xFF18201D), surfaceContainer = Color(0xFF1C2522),
    surfaceContainerHigh = Color(0xFF242E2A), surfaceContainerHighest = Color(0xFF2D3834),
    outline = Color(0xFF80908A), outlineVariant = Color(0xFF33403B),
    error = Color(0xFFFFB0A5), errorContainer = Color(0xFF4A1F1A), onErrorContainer = Color(0xFFFFDAD4),
)

@Composable
fun AppTheme(dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) =
    MaterialTheme(colorScheme = if (dark) Dark else Light, content = content)
