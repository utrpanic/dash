package dev.utrpanic.dash

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import dev.utrpanic.dash.data.local.InitialBoardingPoints
import dev.utrpanic.dash.ui.addbusstop.AddBusStopScreen
import dev.utrpanic.dash.ui.addbusstop.AddBusStopUiState
import dev.utrpanic.dash.ui.theme.DashTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class AddBusStopScreenTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun selectedStopCanBeAddedWhileLoadingOrEmptyAndRetriedAfterFailure() {
        val stop = InitialBoardingPoints.configuration.boardingPoints.first().routes.keys.first()
        val state = mutableStateOf(AddBusStopUiState(
            availableStops = listOf(stop),
            selectedStop = stop,
            isLoadingStopRoutes = true,
        ))
        var additions = 0
        var retries = 0
        compose.setContent {
            DashTheme { AddBusStopScreen(state.value, {}, {}, {}, { retries++ }, { additions++ }) }
        }

        compose.onNodeWithText("경유 노선을 불러오는 중…").assertIsDisplayed()
        compose.onNodeWithText("이 정류장 추가").assertIsEnabled().performClick()
        compose.runOnIdle { state.value = state.value.copy(isLoadingStopRoutes = false) }
        compose.onNodeWithText("운행 노선 없음").assertIsDisplayed()
        compose.onNodeWithText("이 정류장 추가").assertIsEnabled().performClick()
        compose.onNodeWithText("다시 시도").assertDoesNotExist()
        compose.runOnIdle { state.value = state.value.copy(didStopRoutesFail = true) }
        compose.onNodeWithText("경유 노선을 불러오지 못했습니다.").assertIsDisplayed()
        compose.onNodeWithText("이 정류장 추가").assertDoesNotExist()
        compose.onNodeWithText("다시 시도").performClick()
        compose.runOnIdle {
            assertEquals(2, additions)
            assertEquals(1, retries)
        }
    }
}
