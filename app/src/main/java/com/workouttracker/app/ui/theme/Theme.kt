package com.workouttracker.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val EmeraldPrimary = Color(0xFF10B981)
private val EmeraldDarkPrimary = Color(0xFF34D399)
private val SlateBgDark = Color(0xFF0F1413)
private val SlateSurfaceDark = Color(0xFF18201E)
private val SlateSurfaceVariantDark = Color(0xFF222D2A)
private val TextOnDark = Color(0xFFE6F0ED)
private val MutedOnDark = Color(0xFF9FB0AA)

private val LightBg = Color(0xFFF5F7F6)
private val LightSurface = Color(0xFFFFFFFF)
private val LightSurfaceVariant = Color(0xFFE8EEEC)
private val TextOnLight = Color(0xFF121A18)
private val MutedOnLight = Color(0xFF53635E)

private val DarkColorScheme = darkColorScheme(
    primary = EmeraldDarkPrimary,
    onPrimary = Color(0xFF062118),
    background = SlateBgDark,
    onBackground = TextOnDark,
    surface = SlateSurfaceDark,
    onSurface = TextOnDark,
    surfaceVariant = SlateSurfaceVariantDark,
    onSurfaceVariant = MutedOnDark
)

private val LightColorScheme = lightColorScheme(
    primary = EmeraldPrimary,
    onPrimary = Color(0xFFFFFFFF),
    background = LightBg,
    onBackground = TextOnLight,
    surface = LightSurface,
    onSurface = TextOnLight,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = MutedOnLight
)

@Composable
fun WorkoutTrackerTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme,
        content = content
    )
}
