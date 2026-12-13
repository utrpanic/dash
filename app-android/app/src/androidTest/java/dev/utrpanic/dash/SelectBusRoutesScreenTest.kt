package dev.utrpanic.dash

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import dev.utrpanic.dash.data.local.InitialBoardingPoints
import dev.utrpanic.dash.ui.selectbusroutes.SelectBusRoutesScreen
import dev.utrpanic.dash.ui.selectbusroutes.SelectBusRoutesUiState
import dev.utrpanic.dash.ui.theme.DashTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class SelectBusRoutesScreenTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun savedRoutesShowContentOnlyAfterLoadingSucceeds() {
        val (stop, saved) = InitialBoardingPoints.configuration.boardingPoints.first().routes.entries.first()
        val state = mutableStateOf(SelectBusRoutesUiState(stop, saved.toList(), saved))
        val countLabel = "${saved.size}개 선택"
        var retries = 0
        compose.setContent {
            DashTheme { SelectBusRoutesScreen(state.value, {}, {}, { retries++ }, {}) }
        }
        compose.onNode(SemanticsMatcher.expectValue(
            SemanticsProperties.ProgressBarRangeInfo, ProgressBarRangeInfo.Indeterminate,
        )).assertIsDisplayed()
        compose.onNodeWithText(countLabel).assertDoesNotExist()
        compose.onNodeWithText(saved.first().number).assertDoesNotExist()
        compose.onNodeWithText("완료").assertIsEnabled()

        compose.runOnIdle {
            state.value = state.value.copy(isLoadingRoutes = false, routeLoadErrorMessage = "조회 실패")
        }
        compose.onNodeWithText("노선 정보를 불러오지 못했습니다.").assertIsDisplayed()
        compose.onNodeWithText("다시 시도").performClick()
        compose.onNodeWithText(countLabel).assertDoesNotExist()
        compose.onNodeWithText(saved.first().number).assertDoesNotExist()
        compose.runOnIdle {
            assertEquals(1, retries)
            state.value = state.value.copy(routeLoadErrorMessage = null)
        }
        compose.onNodeWithText(countLabel).assertIsDisplayed()
        compose.onNodeWithText(saved.first().number).assertIsDisplayed()
    }
}
