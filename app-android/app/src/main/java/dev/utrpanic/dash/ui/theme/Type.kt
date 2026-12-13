package dev.utrpanic.dash.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

internal object DashType {
    val Metadata = TextStyle(fontSize = 14.sp, lineHeight = 17.sp)
    val Body = TextStyle(fontSize = 16.sp, lineHeight = 19.sp)
    val SectionTitle = TextStyle(fontSize = 17.sp, lineHeight = 21.sp, fontWeight = FontWeight.SemiBold)
    val RowTitle = TextStyle(fontSize = 20.sp, lineHeight = 24.sp, fontWeight = FontWeight.Medium)
    val ArrivalRoute = TextStyle(fontSize = 40.sp, lineHeight = 48.sp, fontWeight = FontWeight.SemiBold)
}

val Typography = Typography()
