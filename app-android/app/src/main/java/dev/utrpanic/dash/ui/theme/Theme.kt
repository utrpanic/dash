package dev.utrpanic.dash.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

private val DarkColorScheme = darkColorScheme(
    primary = BrandMint,
    background = DashDarkBackground,
    surface = DashDarkSurface,
    onBackground = DashDarkText,
    onSurface = DashDarkText,
    onSurfaceVariant = DashDarkSecondaryText,
    error = DashDestructive,
)

private val LightColorScheme = lightColorScheme(
    primary = BrandMint,
    background = DashBackground,
    surface = DashSurface,
    onBackground = DashText,
    onSurface = DashText,
    onSurfaceVariant = DashSecondaryText,
    error = DashDestructive,
)

@Composable
fun DashTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content,
    )
}
