package dev.utrpanic.dash.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.progressSemantics
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import dev.utrpanic.dash.ui.theme.DashType

internal object DashSpacing {
    val XSmall = 8.dp
    val Small = 12.dp
}

internal object DashSize {
    val EditStopRowMinHeight = 116.dp
    val ArrivalCardMinHeight = 132.dp
    val DialogMinHeight = 176.dp
}

internal object DashShadow {
    val Search = shadow(radius = 8, opacity = 0.10f, y = 2)
    val Utility = shadow(radius = 8, opacity = 0.12f, y = 3)
    val Selector = shadow(radius = 5, opacity = 0.08f, y = 2)

    // Compose's blur falls off faster than SwiftUI's at the same nominal radius.
    private fun shadow(radius: Int, opacity: Float, y: Int) = Shadow(
        radius = radius.dp * 1.6f,
        color = Color.Black.copy(alpha = opacity),
        offset = DpOffset(0.dp, y.dp),
    )
}

@Composable
internal fun DashScreenBar(
    title: String,
    onBack: () -> Unit,
    action: @Composable () -> Unit = {},
) {
    val colors = MaterialTheme.colorScheme
    Box(
        modifier = Modifier.fillMaxWidth().background(colors.background)
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
            .heightIn(min = 56.dp),
        contentAlignment = Alignment.Center,
    ) {
        // Reserve equal space at both ends, including a two-character action at large font scales.
        val side = with(LocalDensity.current) { maxOf(64.dp, 34.sp.toDp() + 30.dp) }
        DashIconButton(
            DashIcon.Back,
            "뒤로",
            onBack,
            modifier = Modifier.align(Alignment.CenterStart).padding(start = 3.dp),
            tint = colors.onSurface,
        )
        Text(
            title,
            modifier = Modifier.padding(horizontal = side, vertical = 8.dp),
            color = colors.onSurface,
            fontSize = 24.sp,
            lineHeight = 32.sp,
            textAlign = TextAlign.Center,
        )
        Box(Modifier.align(Alignment.CenterEnd).padding(end = 14.dp)) { action() }
        DashDivider(Modifier.align(Alignment.BottomCenter))
    }
}

@Composable
internal fun DashDivider(modifier: Modifier = Modifier) {
    HorizontalDivider(modifier = modifier, color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.25f))
}

@Composable
internal fun DashIconButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    enabled: Boolean = true,
) {
    IconButton(onClick = onClick, modifier = modifier, enabled = enabled) {
        Icon(icon, label, tint = tint.copy(alpha = if (enabled) 1f else 0.45f))
    }
}

@Composable
internal fun DashTextAction(
    label: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    color: Color = MaterialTheme.colorScheme.primary,
) {
    Box(
        modifier = Modifier.clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
            .padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            style = DashType.SectionTitle,
            color = color.copy(alpha = if (enabled) 1f else 0.45f),
        )
    }
}

@Composable
internal fun DashSectionHeader(title: String, summary: String, modifier: Modifier = Modifier) {
    FlowRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, color = MaterialTheme.colorScheme.onSurface, style = DashType.SectionTitle)
        Text(summary, color = MaterialTheme.colorScheme.onSurfaceVariant, style = DashType.Metadata)
    }
}

@Composable
internal fun DashLoadingIndicator() {
    val rotation = rememberInfiniteTransition(label = "loading").animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(1000, easing = LinearEasing)),
        label = "rotation",
    )
    val brand = MaterialTheme.colorScheme.primary
    Canvas(Modifier.size(24.dp).progressSemantics().semantics { contentDescription = "불러오는 중" }) {
        val stroke = 3.dp.toPx()
        drawArc(
            color = brand,
            startAngle = rotation.value,
            sweepAngle = 270f,
            useCenter = false,
            topLeft = Offset(stroke / 2, stroke / 2),
            size = Size(size.width - stroke, size.height - stroke),
            style = Stroke(stroke),
        )
    }
}

@Composable
internal fun DashActionDialog(name: String, onCancel: () -> Unit, onDelete: () -> Unit) {
    Dialog(onDismissRequest = onCancel, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        val window = (LocalView.current.parent as? DialogWindowProvider)?.window
        SideEffect { window?.setDimAmount(0.32f) }
        Surface(
            modifier = Modifier.padding(horizontal = 16.dp).widthIn(max = 320.dp).fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
        ) {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()).heightIn(min = DashSize.DialogMinHeight).padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
            ) {
                Text("탑승 지점을 삭제할까요?", style = DashType.RowTitle, fontWeight = FontWeight.SemiBold)
                Text("‘$name’ 탑승 지점이 삭제됩니다.", style = DashType.Body, color = MaterialTheme.colorScheme.onSurfaceVariant)
                FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    DashTextAction("취소", onCancel, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    DashTextAction("탑승 지점 삭제", onDelete, color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}
