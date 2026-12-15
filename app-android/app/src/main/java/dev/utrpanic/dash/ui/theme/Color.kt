package dev.utrpanic.dash.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color

val BrandMint = Color(0xFF2ECCB4)
internal val MintOnLight = Color(0xFF007965)
val DashDestructive = Color(0xFFD82F38)

val DashBackground = Color(0xFFF8FAFC)
val DashSurface = Color(0xFFFFFFFF)
val DashText = Color(0xFF111111)
val DashSecondaryText = Color(0xFF6B7280)

val DashDarkBackground = Color(0xFF0F1216)
val DashDarkSurface = Color(0xFF1D2228)
val DashDarkText = Color(0xFFF4F6F8)
val DashDarkSecondaryText = Color(0xFFB2B9C4)

internal data class StopMarkerColors(val foreground: Color, val background: Color)

internal fun ColorScheme.stopMarkerColors(selected: Boolean) =
    if (selected) StopMarkerColors(DashText, primary) else StopMarkerColors(surface, onSurfaceVariant)
