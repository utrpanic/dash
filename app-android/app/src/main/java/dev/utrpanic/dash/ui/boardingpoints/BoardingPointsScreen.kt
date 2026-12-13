package dev.utrpanic.dash.ui.boardingpoints

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.utrpanic.dash.domain.model.BoardingPoint
import dev.utrpanic.dash.domain.model.BusRouteNaturalComparator
import dev.utrpanic.dash.ui.components.DashActionDialog
import dev.utrpanic.dash.ui.components.DashDivider
import dev.utrpanic.dash.ui.components.DashFlatListRow
import dev.utrpanic.dash.ui.components.DashIcon
import dev.utrpanic.dash.ui.components.DashIconButton
import dev.utrpanic.dash.ui.components.DashScreenBar
import dev.utrpanic.dash.ui.components.DashTextAction
import dev.utrpanic.dash.ui.theme.DashType

@Composable
fun BoardingPointsScreen(
    points: List<BoardingPoint>,
    currentId: String?,
    onBack: () -> Unit,
    onSelect: (BoardingPoint) -> Unit,
    onEdit: (BoardingPoint) -> Unit,
    onDelete: (BoardingPoint) -> Unit,
    onAdd: () -> Unit,
) {
    var deleteConfirmation by remember { mutableStateOf<BoardingPoint?>(null) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            DashScreenBar("탑승 지점 목록", onBack) {
                DashIconButton(DashIcon.Plus, "탑승 지점 추가", onAdd, tint = MaterialTheme.colorScheme.primary)
            }
        },
    ) { insets ->
        if (points.isEmpty()) {
            EmptyBoardingPoints(
                modifier = Modifier.fillMaxSize().padding(insets),
                onAdd = onAdd,
            )
        } else {
            LazyColumn(Modifier.fillMaxSize().padding(insets)) {
                items(points, key = BoardingPoint::id) { point ->
                    BoardingPointRow(
                        point = point,
                        selected = point.id == currentId,
                        canDelete = points.size > 1,
                        onSelect = { onSelect(point) },
                        onEdit = { onEdit(point) },
                        onDelete = { deleteConfirmation = point },
                    )
                    DashDivider()
                }
            }
        }
    }

    deleteConfirmation?.let { point ->
        DashActionDialog(
            name = point.name,
            onCancel = { deleteConfirmation = null },
            onDelete = {
                deleteConfirmation = null
                onDelete(point)
            },
        )
    }
}

@Composable
private fun BoardingPointRow(
    point: BoardingPoint,
    selected: Boolean,
    canDelete: Boolean,
    onSelect: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    DashFlatListRow(
        title = point.name,
        selected = selected,
        onClick = onSelect,
        actions = {
            DashIconButton(DashIcon.Edit, "${point.name} 편집", onEdit)
            DashIconButton(DashIcon.Trash, "${point.name} 삭제", onDelete, enabled = canDelete)
        },
    ) {
        val routes = point.routes.values.flatten().distinct().sortedWith(BusRouteNaturalComparator)
        Text(
            "${routes.size}개 노선 · ${routes.joinToString(", ") { it.number }}",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = DashType.Body,
        )
    }
}

@Composable
private fun EmptyBoardingPoints(
    modifier: Modifier,
    onAdd: () -> Unit,
) {
    Column(
        modifier = modifier.padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            DashIcon.Bus, modifier = Modifier.size(24.dp),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            "등록된 탑승 지점이 없습니다",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = DashType.Body,
            textAlign = TextAlign.Center,
        )
        DashTextAction("탑승 지점 추가", onAdd)
    }
}
