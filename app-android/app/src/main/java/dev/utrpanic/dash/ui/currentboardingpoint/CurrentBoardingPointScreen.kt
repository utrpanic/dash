package dev.utrpanic.dash.ui.currentboardingpoint

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import dev.utrpanic.dash.domain.model.UpcomingBus
import dev.utrpanic.dash.ui.components.DashBoardingPointMenu
import dev.utrpanic.dash.ui.components.DashHomeBar
import dev.utrpanic.dash.ui.components.DashIcon
import dev.utrpanic.dash.ui.components.DashIconButton
import dev.utrpanic.dash.ui.components.DashLoadingIndicator
import dev.utrpanic.dash.ui.components.DashShadow
import dev.utrpanic.dash.ui.components.DashSize
import dev.utrpanic.dash.ui.components.DashSpacing
import dev.utrpanic.dash.ui.components.DashTextAction
import dev.utrpanic.dash.ui.components.dashSelectorClickable
import java.time.Duration
import java.time.Instant
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.time.ZoneId
import kotlinx.coroutines.delay
import dev.utrpanic.dash.ui.theme.DashType

@Composable
fun CurrentBoardingPointScreen(
    state: CurrentBoardingPointUiState,
    onSelectPoint: (String) -> Unit,
    onRefresh: () -> Unit,
    onLocate: () -> Unit,
    onRetry: () -> Unit,
    onEdit: () -> Unit,
    onManage: () -> Unit,
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_START) onRefresh() }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val notices = remember { androidx.compose.material3.SnackbarHostState() }
    val points = remember(state.boardingPoints) { state.boardingPoints.filter { it.hasSelectedRoutes } }
    val enabled = !state.isSwitchingPoint && points.isNotEmpty()
    var expanded by remember(enabled) { mutableStateOf(false) }
    val selectorFocus = remember { FocusRequester() }
    var restoreFocus by remember { mutableStateOf(false) }
    val dismiss = {
        expanded = false
        restoreFocus = true
    }
    LaunchedEffect(restoreFocus, enabled, expanded) {
        if (restoreFocus && enabled && !expanded) {
            selectorFocus.requestFocus()
            restoreFocus = false
        }
    }
    Scaffold(
        topBar = {
            HomeNavigationBar(
                notices, state, enabled, expanded, selectorFocus,
                onOpen = { expanded = true },
                onDismiss = dismiss,
                onEdit = onEdit,
                onManage = onManage,
            )
        },
        snackbarHost = { androidx.compose.material3.SnackbarHost(notices) },
        containerColor = MaterialTheme.colorScheme.background,
    ) { insets ->
        val direction = LocalLayoutDirection.current
        Box(Modifier.fillMaxSize()) {
            val content = if (expanded) {
                Modifier.clearAndSetSemantics {}.focusProperties { canFocus = false }
            } else Modifier
            Box(content.fillMaxSize().padding(insets)) {
                HomeContent(state, onRetry, onLocate)
                if (state.currentBoardingPoint != null) {
                    FloatingUtilities(
                        lastUpdatedAt = state.lastUpdatedAt,
                        isRefreshing = state.isRefreshing,
                        hasSelectedRoutes = state.currentBoardingPoint.hasSelectedRoutes,
                        onLocate = onLocate,
                        onRefresh = onRefresh,
                    )
                }
            }
            DashBoardingPointMenu(
                expanded = expanded,
                points = points,
                currentId = state.currentBoardingPoint?.id,
                onSelect = { point ->
                    dismiss()
                    if (point.id != state.currentBoardingPoint?.id) onSelectPoint(point.id)
                },
                onDismiss = dismiss,
                modifier = Modifier.padding(top = insets.calculateTopPadding()),
                contentPadding = PaddingValues(
                    start = insets.calculateStartPadding(direction),
                    end = insets.calculateEndPadding(direction),
                    bottom = insets.calculateBottomPadding(),
                ),
            )
        }
    }
}

@Composable
private fun HomeNavigationBar(
    notices: androidx.compose.material3.SnackbarHostState,
    state: CurrentBoardingPointUiState,
    enabled: Boolean,
    expanded: Boolean,
    selectorFocus: FocusRequester,
    onOpen: () -> Unit,
    onDismiss: () -> Unit,
    onEdit: () -> Unit,
    onManage: () -> Unit,
) {
    val title = when {
        state.currentBoardingPoint != null -> state.currentBoardingPoint.name
        state.isLoadingConfiguration -> "위치 확인 중…"
        else -> "탑승 지점 없음"
    }
    val colors = MaterialTheme.colorScheme
    DashHomeBar(
        menuExpanded = expanded,
        onDismissMenu = onDismiss,
        selector = {
            Row(
                modifier = Modifier.widthIn(max = 220.dp)
                    .focusRequester(selectorFocus)
                    .semantics { stateDescription = if (expanded) "펼쳐짐" else "접힘" }
                    .dashSelectorClickable(enabled, if (expanded) onDismiss else onOpen)
                    .padding(start = 6.dp, end = 12.dp, top = 5.dp, bottom = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(32.dp).background(colors.primary, CircleShape), contentAlignment = Alignment.Center) {
                    Icon(DashIcon.Location, null, modifier = Modifier.size(18.dp), tint = Color.White)
                }
                Spacer(Modifier.width(DashSpacing.XSmall))
                Text(
                    title,
                    modifier = Modifier.weight(1f, fill = false),
                    color = if (state.currentBoardingPoint == null) colors.onSurfaceVariant else colors.onSurface,
                    fontSize = 24.sp,
                    lineHeight = 32.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (enabled) {
                    Spacer(Modifier.width(4.dp))
                    Icon(
                        DashIcon.Next, null,
                        modifier = Modifier.size(16.dp).rotate(if (expanded) -90f else 90f),
                        tint = colors.onSurfaceVariant,
                    )
                }
            }
        },
        actions = {
            BoardObservation(state, notices)
            DashIconButton(DashIcon.Edit, "현재 탑승 지점 편집", onEdit, enabled = state.currentBoardingPoint != null)
            DashIconButton(DashIcon.List, "탑승 지점 목록", onManage)
        },
    )
}

@Composable
private fun HomeContent(
    state: CurrentBoardingPointUiState,
    onRetry: () -> Unit,
    onLocate: () -> Unit,
) {
    val errorMessage = state.errorMessage
    when {
        state.isLoadingConfiguration || state.isRefreshing -> LoadingState()
        errorMessage != null -> MessageState(errorMessage, "다시 시도", onRetry)
        state.currentBoardingPoint == null -> EmptyHome(onLocate)
        !state.currentBoardingPoint.hasSelectedRoutes -> {
            MessageState("선택한 버스 노선이 없습니다.\n탑승 지점을 편집해 노선을 선택하세요.")
        }
        state.upcomingBuses.isEmpty() -> MessageState("도착 예정인 버스가 없습니다.")
        else -> ArrivalList(state.upcomingBuses, state.lastUpdatedAt)
    }
}

@Composable
private fun LoadingState() {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        DashLoadingIndicator()
    }
}

@Composable
private fun ArrivalList(buses: List<UpcomingBus>, lastUpdatedAt: Instant?) {
    val application = androidx.compose.ui.platform.LocalContext.current.applicationContext
    androidx.compose.runtime.LaunchedEffect(Unit) {
        (application as? dev.utrpanic.dash.DashApplication)?.amplitude?.track("Upcoming Buses Viewed")
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = DashSpacing.Medium, top = DashSpacing.Medium, end = DashSpacing.Medium, bottom = 176.dp),
        verticalArrangement = Arrangement.spacedBy(DashSpacing.Small),
    ) {
        items(buses, key = UpcomingBus::id) { ArrivalCard(it, lastUpdatedAt) }
    }
}

internal class HomeArrivalEstimate(remainingSeconds: Long, lastUpdatedAt: Instant?) {
    val minutes = remainingSeconds.coerceAtLeast(0) / 60
    val arrivalTime: Instant? = lastUpdatedAt?.plusSeconds(remainingSeconds.coerceAtLeast(0))
    val valueText = if (minutes == 0L) "곧 도착" else minutes.toString()
    val spokenText = if (minutes == 0L) valueText else "${minutes}분"
}

@Composable
private fun ArrivalCard(bus: UpcomingBus, lastUpdatedAt: Instant?) {
    val estimate = HomeArrivalEstimate(bus.timeUntilArrival.inWholeSeconds, lastUpdatedAt)
    val weight = when (estimate.minutes) {
        in 0L..3L -> FontWeight.Bold
        in 4L..10L -> FontWeight.Normal
        else -> FontWeight.Light
    }
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.25f)),
        shape = RoundedCornerShape(16.dp),
    ) {
        FlowRow(
            modifier = Modifier.fillMaxWidth().heightIn(min = DashSize.ArrivalCardMinHeight).padding(24.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier.padding(end = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    bus.busRoute.number,
                    color = MaterialTheme.colorScheme.onSurface,
                    style = DashType.ArrivalRoute,
                )
                estimate.arrivalTime?.let { arrivalTime ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            DashIcon.Clock,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            DateTimeFormatter.ofPattern("a h:mm", Locale.KOREAN)
                                .format(arrivalTime.atZone(ZoneId.systemDefault())),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = DashType.Body,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
            }
            Row(
                modifier = Modifier.widthIn(min = 72.dp).clearAndSetSemantics { contentDescription = estimate.spokenText },
                horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.End),
            ) {
                Text(
                    estimate.valueText,
                    modifier = Modifier.alignByBaseline(),
                    color = MaterialTheme.colorScheme.primary,
                    fontSize = 48.sp,
                    lineHeight = 56.sp,
                    fontWeight = weight,
                )
                if (estimate.minutes > 0) {
                    Text(
                        "분",
                        modifier = Modifier.alignByBaseline(),
                        color = MaterialTheme.colorScheme.primary,
                        fontSize = 24.sp,
                        lineHeight = 32.sp,
                        fontWeight = weight,
                    )
                }
            }
        }
    }
}

@Composable
private fun FloatingUtilities(
    lastUpdatedAt: Instant?,
    isRefreshing: Boolean,
    hasSelectedRoutes: Boolean,
    onLocate: () -> Unit,
    onRefresh: () -> Unit,
) {
    val buttonsEnabled = !isRefreshing && hasSelectedRoutes
    Box(Modifier.fillMaxSize().padding(end = 32.dp, bottom = 4.dp)) {
        Column(
            modifier = Modifier.align(Alignment.BottomEnd).width(64.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            UtilityButton(
                label = "현재 위치",
                icon = DashIcon.Location,
                containerColor = MaterialTheme.colorScheme.surface,
                contentColor = MaterialTheme.colorScheme.primary,
                action = onLocate,
                enabled = buttonsEnabled,
            )
            Spacer(Modifier.height(16.dp))
            UtilityButton(
                label = "새로고침",
                icon = DashIcon.Refresh,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = Color.White,
                action = onRefresh,
                enabled = buttonsEnabled,
            )
            Spacer(Modifier.height(4.dp))
            Box(Modifier.fillMaxWidth().heightIn(min = 16.dp), contentAlignment = Alignment.Center) {
                ElapsedTimeLabel(lastUpdatedAt, isRefreshing)
            }
        }
    }
}

@Composable
private fun ElapsedTimeLabel(lastUpdatedAt: Instant?, isRefreshing: Boolean) {
    if (lastUpdatedAt == null || isRefreshing) return
    val lifecycleOwner = LocalLifecycleOwner.current
    val now = produceState(initialValue = Instant.now(), lastUpdatedAt, lifecycleOwner) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                value = Instant.now()
                delay(1_000)
            }
        }
    }.value
    if (Duration.between(lastUpdatedAt, now).seconds < 10) return
    val label = elapsedText(lastUpdatedAt, now)
    Text(
        label,
        modifier = Modifier.fillMaxWidth().semantics {
            contentDescription = "마지막 업데이트, $label"
        },
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        textAlign = TextAlign.Center,
    )
}

@Composable
private fun UtilityButton(
    label: String,
    icon: ImageVector,
    containerColor: Color,
    contentColor: Color,
    action: () -> Unit,
    enabled: Boolean,
) {
    Box(
        modifier = Modifier.size(64.dp)
            .alpha(if (enabled) 1f else 0.45f)
            .dropShadow(CircleShape, DashShadow.Utility)
            .background(containerColor, CircleShape)
            .clip(CircleShape)
            .clickable(enabled = enabled, role = Role.Button, onClick = action),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = label, tint = contentColor, modifier = Modifier.size(28.dp))
    }
}

@Composable
private fun MessageState(
    message: String,
    actionTitle: String? = null,
    action: (() -> Unit)? = null,
) {
    Column(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (action == null) {
            Icon(
                DashIcon.Bus, modifier = Modifier.size(24.dp),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(8.dp))
        }
        Text(
            message,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 16.sp,
            lineHeight = 24.sp,
            textAlign = TextAlign.Center,
        )
        if (actionTitle != null && action != null) {
            Spacer(Modifier.height(8.dp))
            DashTextAction(actionTitle, action)
        }
    }
}

@Composable
private fun EmptyHome(onLocate: () -> Unit) {
    MessageState("표시할 탑승 지점이 없습니다.", "다시 시도", onLocate)
}

private fun elapsedText(updatedAt: Instant, now: Instant): String {
    val seconds = Duration.between(updatedAt, now).seconds.coerceAtLeast(0)
    return when {
        seconds < 60 -> "${seconds}초 전"
        seconds < 3600 -> "${seconds / 60}분 전"
        else -> "${seconds / 3600}시간 전"
    }
}
