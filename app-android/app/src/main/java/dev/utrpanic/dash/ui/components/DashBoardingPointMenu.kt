package dev.utrpanic.dash.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.utrpanic.dash.domain.model.BoardingPoint
import dev.utrpanic.dash.ui.theme.DashType

internal const val MenuDim = 0.32f
internal const val MenuDimMillis = 140
internal const val MenuExitMillis = 120
private val MenuEase = CubicBezierEasing(0.18f, 0.8f, 0.22f, 1f)

internal fun Modifier.dismissMenuOnEscape(onDismiss: () -> Unit): Modifier = onPreviewKeyEvent {
    if (it.type == KeyEventType.KeyDown && it.key == Key.Escape) {
        onDismiss()
        true
    } else false
}

@Composable
internal fun DashBoardingPointMenu(
    expanded: Boolean,
    points: List<BoardingPoint>,
    currentId: String?,
    onSelect: (BoardingPoint) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(0.dp),
) {
    BackHandler(enabled = expanded, onBack = onDismiss)
    AnimatedVisibility(
        visible = expanded,
        modifier = modifier.fillMaxSize(),
        enter = EnterTransition.None,
        exit = fadeOut(tween(MenuExitMillis, easing = LinearEasing)),
    ) {
        val focus = remember { FocusRequester() }
        val initial = points.firstOrNull { it.id == currentId } ?: points.firstOrNull()
        Box(
            Modifier.fillMaxSize()
                .dismissMenuOnEscape(onDismiss)
                .pointerInput(onDismiss) { detectTapGestures { onDismiss() } },
        ) {
            Box(
                Modifier.matchParentSize()
                    .animateEnterExit(
                        enter = fadeIn(tween(MenuDimMillis, easing = LinearEasing)),
                        exit = ExitTransition.None,
                    )
                    .background(Color.Black.copy(alpha = MenuDim))
                    .semantics {
                        contentDescription = "탑승 지점 선택 닫기"
                        onClick { onDismiss(); true }
                    },
            )
            Column(
                Modifier.fillMaxWidth().padding(contentPadding).verticalScroll(rememberScrollState())
                    .padding(vertical = DashSpacing.XSmall)
                    .padding(end = DashSpacing.Medium),
                verticalArrangement = Arrangement.spacedBy(DashSpacing.XSmall),
            ) {
                points.forEachIndexed { index, point ->
                    key(point.id) {
                        val selected = currentId == point.id
                        val brand = MaterialTheme.colorScheme.primary
                        Text(
                            point.name,
                            style = DashType.RowTitle,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                            modifier = Modifier
                                .animateEnterExit(
                                    enter = slideInHorizontally(tween(200, index.coerceAtMost(5) * 32, MenuEase)) { -it },
                                    exit = ExitTransition.None,
                                )
                                .then(if (point == initial) Modifier.focusRequester(focus) else Modifier)
                                .clip(RoundedCornerShape(topEnd = 16.dp, bottomEnd = 16.dp))
                                .background(MaterialTheme.colorScheme.surface)
                                .drawBehind {
                                    if (selected) {
                                        drawRect(brand.copy(alpha = 0.08f))
                                        drawRect(brand, size = Size(4.dp.toPx(), size.height))
                                    }
                                }
                                .selectable(selected, enabled = expanded, role = Role.RadioButton) {
                                    if (selected) onDismiss() else onSelect(point)
                                }
                                .padding(start = 18.dp, end = 28.dp, top = 14.dp, bottom = 14.dp),
                        )
                    }
                }
            }
        }
        LaunchedEffect(expanded) {
            if (expanded && initial != null) focus.requestFocus()
        }
    }
}
