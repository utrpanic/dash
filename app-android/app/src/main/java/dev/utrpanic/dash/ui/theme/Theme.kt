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

internal fun dashColorScheme(darkTheme: Boolean) = if (darkTheme) DarkColorScheme else LightColorScheme

@Composable
fun DashTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = dashColorScheme(darkTheme),
        typography = Typography,
        content = content,
    )
}
