package dev.utrpanic.dash.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.utrpanic.dash.ui.theme.DashType

private const val SelectionAlpha = 0.08f
private val RowInset = 16.dp
private val RowVerticalPadding = 14.dp
private val TileNumber = TextStyle(fontSize = 23.sp, fontWeight = FontWeight.SemiBold)
private val TileInset = 4.dp
private val TileIndicatorSize = 18.dp
private val TileShape = RoundedCornerShape(16.dp)

/** A null selection denotes a navigation row. Only the summary owns the primary action. */
@Composable
internal fun DashFlatListRow(
    title: String,
    onClick: () -> Unit,
    selected: Boolean? = null,
    minHeight: Dp = 88.dp,
    summaryModifier: Modifier = Modifier,
    leading: (@Composable () -> Unit)? = null,
    accessory: (@Composable () -> Unit)? = null,
    actions: (@Composable () -> Unit)? = null,
    details: (@Composable () -> Unit)? = null,
    supportingContent: @Composable () -> Unit,
) {
    val brand = MaterialTheme.colorScheme.primary
    val active = selected == true
    val textSpacing = with(LocalDensity.current) { 8.sp.toDp() }
    val interaction = if (selected == null) {
        Modifier.clickable(role = Role.Button, onClick = onClick)
    } else {
        Modifier.selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
    }
    Column(
        Modifier.fillMaxWidth().drawBehind {
            if (active) {
                drawRect(brand.copy(alpha = SelectionAlpha))
                drawRect(brand, size = Size(4.dp.toPx(), size.height))
            }
        },
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Row(
                modifier = summaryModifier.weight(1f).then(interaction)
                    .heightIn(min = minHeight)
                    .padding(horizontal = RowInset, vertical = RowVerticalPadding),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(RowInset),
            ) {
                leading?.invoke()
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(textSpacing),
                ) {
                    Text(
                        text = title,
                        style = DashType.RowTitle,
                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    supportingContent()
                }
                accessory?.invoke()
            }
            if (actions != null) {
                Row(Modifier.padding(end = 14.dp), verticalAlignment = Alignment.CenterVertically) { actions() }
            }
        }
        if (active && details != null) {
            Box(Modifier.padding(start = RowInset, end = RowInset, bottom = RowVerticalPadding)) {
                details()
            }
        }
    }
}

/** Keep the 96 dp grid until an actual route label needs more horizontal space. */
@Composable
internal fun dashTileMinWidth(labels: List<String>): Dp {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    return remember(labels, measurer, density) {
        val widest = labels.maxOfOrNull { measurer.measure(it, style = TileNumber, softWrap = false).size.width } ?: 0
        maxOf(96.dp, with(density) { widest.toDp() } + TileInset * 2)
    }
}

@Composable
internal fun DashSelectableTile(number: String, selected: Boolean, onToggle: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Box(
        modifier = Modifier.fillMaxWidth().heightIn(min = 68.dp)
            .clip(TileShape)
            .background(colors.surface)
            .background(if (selected) colors.primary.copy(alpha = SelectionAlpha) else Color.Transparent)
            .border(1.dp, colors.onSurfaceVariant.copy(alpha = 0.25f), TileShape)
            .toggleable(value = selected, role = Role.Checkbox, onValueChange = { onToggle() }),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            number,
            style = TileNumber,
            color = colors.onSurface,
            modifier = Modifier.padding(horizontal = TileInset).layout { measurable, constraints ->
                val label = measurable.measure(constraints)
                val sideSpace = (constraints.maxWidth - label.width) / 2
                // Reserve the check's footprint even when unselected so toggling never shifts the grid.
                val indicator = TileIndicatorSize.roundToPx()
                val clearance = TileInset.roundToPx() + if (sideSpace < indicator) indicator else 0
                val height = constraints.constrainHeight(label.height + 2 * clearance)
                layout(label.width, height) {
                    label.placeRelative(0, (height - label.height) / 2)
                }
            },
        )
        if (selected) {
            Icon(
                Icons.Rounded.Check,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.align(Alignment.TopEnd).padding(TileInset)
                    .size(TileIndicatorSize).background(colors.primary, CircleShape).padding(2.dp),
            )
        }
    }
}
