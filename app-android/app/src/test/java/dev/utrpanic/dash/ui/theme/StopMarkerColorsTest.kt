package dev.utrpanic.dash.ui.theme

import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertTrue
import org.junit.Test

class StopMarkerColorsTest {
    @Test
    fun markerLettersRemainLegibleInBothThemesAndSelectionStates() {
        for (dark in listOf(false, true)) {
            for (selected in listOf(false, true)) {
                val colors = dashColorScheme(dark).stopMarkerColors(selected)
                val fg = colors.foreground.luminance()
                val bg = colors.background.luminance()
                val contrast = (maxOf(fg, bg) + 0.05f) / (minOf(fg, bg) + 0.05f)
                assertTrue("dark=$dark, selected=$selected, contrast=$contrast", contrast >= 4.5f)
            }
        }
    }
}
