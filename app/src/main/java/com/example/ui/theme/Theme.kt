package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val LightColorScheme = lightColorScheme(
    primary = CinnabarPrimary,
    onPrimary = ParchmentCard,
    primaryContainer = CinnabarContainer,
    onPrimaryContainer = OnCinnabarContainer,
    secondary = LapisSecondary,
    onSecondary = ParchmentCard,
    secondaryContainer = LapisContainer,
    onSecondaryContainer = OnLapisContainer,
    tertiary = AntiqueGold,
    onTertiary = ParchmentCard,
    tertiaryContainer = AntiqueGoldContainer,
    onTertiaryContainer = InkCharcoal,
    background = ParchmentIvory,
    onBackground = InkCharcoal,
    surface = ParchmentSurface,
    onSurface = InkCharcoal,
    surfaceVariant = ParchmentSurfaceHigh,
    onSurfaceVariant = InkMuted,
    surfaceContainerLowest = ParchmentCard,
    surfaceContainerLow = ParchmentIvory,
    surfaceContainer = ParchmentSurface,
    surfaceContainerHigh = ParchmentSurfaceHigh,
    outline = ParchmentOutline,
    outlineVariant = ParchmentOutline.copy(alpha = 0.5f)
)

private val DarkColorScheme = darkColorScheme(
    primary = CinnabarGlow,
    onPrimary = InkstoneBg,
    primaryContainer = CinnabarDarkContainer,
    onPrimaryContainer = OnCinnabarDarkContainer,
    secondary = LapisGlow,
    onSecondary = InkstoneBg,
    secondaryContainer = LapisDarkContainer,
    onSecondaryContainer = OnLapisDarkContainer,
    tertiary = GoldGlow,
    onTertiary = InkstoneBg,
    tertiaryContainer = GoldDarkContainer,
    onTertiaryContainer = IvoryText,
    background = InkstoneBg,
    onBackground = IvoryText,
    surface = InkstoneSurface,
    onSurface = IvoryText,
    surfaceVariant = InkstoneSurfaceHigh,
    onSurfaceVariant = IvoryMuted,
    surfaceContainerLowest = InkstoneBg,
    surfaceContainerLow = InkstoneSurface,
    surfaceContainer = InkstoneCard,
    surfaceContainerHigh = InkstoneSurfaceHigh,
    outline = InkstoneOutline,
    outlineVariant = InkstoneOutline.copy(alpha = 0.55f)
)

val QochoShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(26.dp)
)

@Composable
fun AncientUyghurTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = QochoShapes,
        content = content
    )
}
