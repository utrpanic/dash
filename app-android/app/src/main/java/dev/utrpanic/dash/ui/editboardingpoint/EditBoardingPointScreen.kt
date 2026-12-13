package dev.utrpanic.dash.ui.editboardingpoint

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.utrpanic.dash.domain.model.BusRouteNaturalComparator
import dev.utrpanic.dash.domain.model.BusStop
import dev.utrpanic.dash.ui.components.DashActionDialog
import dev.utrpanic.dash.ui.components.DashDivider
import dev.utrpanic.dash.ui.components.DashFlatListRow
import dev.utrpanic.dash.ui.components.DashIcon
import dev.utrpanic.dash.ui.components.DashIconButton
import dev.utrpanic.dash.ui.components.DashScreenBar
import dev.utrpanic.dash.ui.components.DashSectionHeader
import dev.utrpanic.dash.ui.components.DashSize
import dev.utrpanic.dash.ui.components.DashTextAction
import dev.utrpanic.dash.ui.theme.DashType

@Composable
fun EditBoardingPointScreen(
    draft: BoardingPointDraft,
    canDelete: Boolean,
    isSaving: Boolean,
    errorMessage: String?,
    onBack: () -> Unit,
    onNameChange: (String) -> Unit,
    onRemoveStop: (BusStop) -> Unit,
    onSave: () -> Unit,
    onDelete: () -> Unit,
    onAddStop: () -> Unit,
    onSelectRoutes: (BusStop) -> Unit,
) {
    var confirmingDelete by remember { mutableStateOf(false) }
    val canSave = draft.name.trim().isNotEmpty() && !isSaving
    val stops = draft.routes.keys.sortedWith(
        compareBy<BusStop> { it.name }.thenBy { it.id.stopId },
    )
    val selectedRouteCount = draft.routes.values.sumOf { it.size }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            DashScreenBar(if (draft.originalId == null) "탑승 지점 추가" else "탑승 지점 편집", onBack) {
                DashTextAction("저장", onSave, enabled = canSave)
            }
        },
    ) { insets ->
        Column(Modifier.fillMaxSize().padding(insets)) {
            LazyColumn(Modifier.weight(1f)) {
                item {
                    NameSection(
                        name = draft.name,
                        onNameChange = onNameChange,
                    )
                }
                item {
                    DashSectionHeader(
                        "정류장",
                        "${stops.size}개 · ${selectedRouteCount}개 노선",
                        Modifier.padding(start = 16.dp, end = 16.dp, top = 24.dp, bottom = 12.dp),
                    )
                }
                item { DashDivider() }
                items(stops, key = { it.id.storageKey }) { stop ->
                    BusStopRow(
                        stop = stop,
                        routeSummary = draft.routes[stop].orEmpty()
                            .sortedWith(BusRouteNaturalComparator)
                            .joinToString(", ") { it.number }
                            .ifEmpty { "없음" },
                        onClick = { onSelectRoutes(stop) },
                        onRemove = { onRemoveStop(stop) },
                    )
                    DashDivider()
                }
                item {
                    TextButton(
                        onClick = onAddStop,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                    ) {
                        Icon(DashIcon.Plus, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text(
                            "정류장 추가",
                            modifier = Modifier.padding(start = 4.dp),
                            fontSize = 17.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
                item { DashDivider() }
                errorMessage?.let { message ->
                    item {
                        Text(
                            message,
                            color = MaterialTheme.colorScheme.error,
                            fontSize = 16.sp,
                            modifier = Modifier.padding(16.dp),
                        )
                    }
                }
            }
            if (draft.originalId != null) {
                TextButton(
                    onClick = { confirmingDelete = true },
                    enabled = canDelete && !isSaving,
                    modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 22.dp)
                        .heightIn(min = 48.dp),
                ) {
                    Text(
                        "탑승 지점 삭제",
                        color = MaterialTheme.colorScheme.error.copy(
                            alpha = if (canDelete && !isSaving) 1f else 0.45f,
                        ),
                        fontSize = 16.sp,
                    )
                }
            }
        }
    }

    if (confirmingDelete) {
        DashActionDialog(
            name = draft.name.trim().ifEmpty { draft.originalName },
            onCancel = { confirmingDelete = false },
            onDelete = {
                confirmingDelete = false
                onDelete()
            },
        )
    }
}

@Composable
private fun NameSection(
    name: String,
    onNameChange: (String) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val shape = RoundedCornerShape(12.dp)
    Column(
        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 24.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text("이름", color = colors.onSurfaceVariant, style = DashType.Metadata)
        BasicTextField(
            value = name,
            onValueChange = onNameChange,
            singleLine = true,
            interactionSource = interaction,
            textStyle = TextStyle(color = colors.onSurface, fontSize = 20.sp, lineHeight = 28.sp),
            cursorBrush = SolidColor(colors.primary),
            modifier = Modifier.fillMaxWidth()
                .background(colors.surface, shape)
                .border(1.dp, if (focused) colors.primary else colors.onSurfaceVariant.copy(alpha = 0.25f), shape)
                .semantics { contentDescription = "탑승 지점 이름" },
            decorationBox = { input ->
                Box(
                    Modifier.heightIn(min = 52.dp).padding(horizontal = 16.dp, vertical = 12.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (name.isEmpty()) Text("탑승 지점 이름", fontSize = 20.sp, color = colors.onSurfaceVariant)
                    input()
                }
            },
        )
    }
}

@Composable
private fun BusStopRow(
    stop: BusStop,
    routeSummary: String,
    onClick: () -> Unit,
    onRemove: () -> Unit,
) {
    DashFlatListRow(
        title = stop.name,
        minHeight = DashSize.EditStopRowMinHeight,
        onClick = onClick,
        summaryModifier = Modifier.testTag("edit-stop-${stop.id.storageKey}"),
        accessory = {
            Icon(
                DashIcon.Next,
                modifier = Modifier.size(16.dp),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
        actions = {
            DashIconButton(DashIcon.Trash, "${stop.name} 정류장 삭제", onRemove)
        },
    ) {
        Text(
            "정류장 번호 ${stop.id.stopId}",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = DashType.Metadata,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                "선택 노선",
                color = MaterialTheme.colorScheme.primary,
                style = DashType.Metadata,
                fontWeight = FontWeight.Medium,
            )
            Text(
                routeSummary,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = DashType.Metadata,
                modifier = Modifier.weight(1f, fill = false),
            )
        }
    }
}
