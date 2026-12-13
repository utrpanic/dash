package dev.utrpanic.dash.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

/** The shared artwork uses a 24-unit viewport and rounded 1.7-unit strokes. */
internal object DashIcon {
    val Bus = icon(
        "Bus",
        "M5 17V6Q5 3 12 3Q19 3 19 6V17Q19 19 17 19H7Q5 19 5 17ZM5 7H19M5 13H19M8 16H9M15 16H16M7 19V21M17 19V21",
    )
    val Back = icon("Back", "M15 5L8 12l7 7")
    val Next = icon("Next", "M9 5l7 7-7 7")
    val Plus = icon("Plus", "M12 4v16M4 12h16")
    val Edit = icon("Edit", "M4 16L16 4l4 4L8 20H4zM14 6l4 4")
    val Trash = icon("Trash", "M4 6h16M6 6l1 15h10l1-15M9 6V3h6v3M10 10v7M14 10v7")
    val List = icon("List", "M4 6h1m4 0h12M4 12h1m4 0h12M4 18h1m4 0h12")
    val Location = icon("Location", "M3 11L21 3l-8 18-2-8z", filled = true)
    val Refresh = icon("Refresh", "M20 9A8 8 0 1 0 20 15M20 4v5h-5")
    val Search = icon("Search", "M17 17l5 5M18 11a7 7 0 1 1-14 0 7 7 0 1 1 14 0")
    val Clock = icon("Clock", "M12 6v6l4 2M21 12a9 9 0 1 1-18 0 9 9 0 1 1 18 0")

    private fun icon(name: String, path: String, filled: Boolean = false): ImageVector {
        val ink = SolidColor(Color.Black)
        return ImageVector.Builder(name, 22.dp, 22.dp, 24f, 24f)
            .addPath(
                pathData = PathParser().parsePathString(path).toNodes(),
                fill = if (filled) ink else null,
                stroke = ink,
                strokeLineWidth = 1.7f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            )
            .build()
    }
}
