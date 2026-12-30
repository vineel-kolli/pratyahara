package org.pratyahara.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

private val LightColorScheme = lightColorScheme(
    primary = ForestGreen,
    onPrimary = WarmSurface,
    secondary = SageGreen,
    onSecondary = DeepForest,
    tertiary = SageGreen,
    background = WarmBackground,
    onBackground = PrimaryText,
    surface = WarmSurface,
    onSurface = PrimaryText,
    surfaceVariant = SoftSage,
    onSurfaceVariant = SecondaryText,
    outline = DividerColor
)

private val DarkColorScheme = darkColorScheme(
    primary = SageGreen,
    onPrimary = DeepForest,
    secondary = ForestGreen,
    onSecondary = WarmSurface,
    tertiary = SageGreen,
    background = DarkBackground,
    onBackground = DarkPrimaryText,
    surface = DarkSurface,
    onSurface = DarkPrimaryText,
    surfaceVariant = ForestGreen,
    onSurfaceVariant = DarkSecondaryText
)

@Composable
fun PratyaharaTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
