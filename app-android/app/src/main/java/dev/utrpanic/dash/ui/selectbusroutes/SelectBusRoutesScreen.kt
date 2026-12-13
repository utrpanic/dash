package dev.utrpanic.dash.ui.selectbusroutes

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.utrpanic.dash.domain.model.BusRoute
import dev.utrpanic.dash.ui.components.DashLoadingIndicator
import dev.utrpanic.dash.ui.components.DashScreenBar
import dev.utrpanic.dash.ui.components.DashSectionHeader
import dev.utrpanic.dash.ui.components.DashSelectableTile
import dev.utrpanic.dash.ui.components.DashTextAction
import dev.utrpanic.dash.ui.components.dashTileMinWidth
import dev.utrpanic.dash.ui.theme.DashType

@Composable
fun SelectBusRoutesScreen(
    state: SelectBusRoutesUiState,
    onBack: () -> Unit,
    onToggle: (BusRoute) -> Unit,
    onRetry: () -> Unit,
    onComplete: () -> Unit,
) {
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            DashScreenBar("버스 노선 선택", onBack) {
                DashTextAction("완료", onComplete, enabled = state.selectedRoutes.isNotEmpty())
            }
        },
    ) { insets ->
        val hasRoutes = !state.isLoadingRoutes && state.routeLoadErrorMessage == null && state.routeOptions.isNotEmpty()
        LazyVerticalGrid(
            columns = GridCells.Adaptive(dashTileMinWidth(state.routeOptions.map { it.number })),
            modifier = Modifier.fillMaxSize().padding(insets).testTag("select-bus-routes-screen"),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Column(Modifier.fillMaxWidth()) {
                    Text(
                        state.busStop.name,
                        color = MaterialTheme.colorScheme.onSurface,
                        style = DashType.RowTitle,
                    )
                    Text(
                        "정류장 번호 ${state.busStop.id.stopId}",
                        modifier = Modifier.padding(top = with(LocalDensity.current) { 8.sp.toDp() }),
                        style = DashType.Metadata,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (hasRoutes) {
                        DashSectionHeader("노선", "${state.selectedRoutes.size}개 선택", Modifier.padding(top = 24.dp))
                    } else {
                        DashRouteStateView(state, onRetry)
                    }
                }
            }
            if (hasRoutes) {
                items(state.routeOptions, key = { "${it.region}-${it.id}" }) { route ->
                    DashSelectableTile(
                        number = route.number,
                        selected = route in state.selectedRoutes,
                        onToggle = { onToggle(route) },
                    )
                }
            }
        }
    }
}

@Composable
private fun DashRouteStateView(state: SelectBusRoutesUiState, onRetry: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(top = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (state.isLoadingRoutes) {
            DashLoadingIndicator()
        } else {
            val failed = state.routeLoadErrorMessage != null
            Text(
                if (failed) "노선 정보를 불러오지 못했습니다." else "이 정류장의 노선 정보가 없습니다.",
                fontSize = 16.sp,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (failed) DashTextAction("다시 시도", onRetry)
        }
    }
}
