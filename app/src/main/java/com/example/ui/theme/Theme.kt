package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

private val DarkColorScheme = darkColorScheme(
    primary = CelestialPrimary,
    secondary = MintSecondary,
    tertiary = CosmicTertiary,
    background = ObsidianBg,
    surface = DeepSurface,
    onBackground = TextPrimary,
    onSurface = TextPrimary,
    onPrimary = ObsidianBg,
    onSecondary = ObsidianBg,
    onTertiary = ObsidianBg
)

private val LightColorScheme = lightColorScheme(
    primary = CelestialPrimary,
    secondary = MintSecondary,
    tertiary = CosmicTertiary,
    background = ObsidianBg,
    surface = DeepSurface,
    onBackground = TextPrimary,
    onSurface = TextPrimary,
    onPrimary = ObsidianBg,
    onSecondary = ObsidianBg,
    onTertiary = ObsidianBg
)

@Composable
fun MyApplicationTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    // Keep it always eye-safe Obsidian Dark for premium consistent UI styling
    val colorScheme = DarkColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
