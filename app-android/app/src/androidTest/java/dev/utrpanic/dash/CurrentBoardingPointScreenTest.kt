package dev.utrpanic.dash

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.click
import androidx.compose.ui.test.performClick
import androidx.test.espresso.Espresso
import androidx.compose.ui.test.performTouchInput
import dev.utrpanic.dash.data.local.InitialBoardingPoints
import dev.utrpanic.dash.ui.currentboardingpoint.CurrentBoardingPointScreen
import dev.utrpanic.dash.ui.currentboardingpoint.CurrentBoardingPointUiState
import dev.utrpanic.dash.ui.theme.DashTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class CurrentBoardingPointScreenTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun selectorShowsFeedbackDuringTouchAndOpensMenuOnRelease() {
        val points = InitialBoardingPoints.configuration.boardingPoints
        val state = CurrentBoardingPointUiState(
            isLoadingConfiguration = false,
            currentBoardingPoint = points.first(),
            boardingPoints = points,
        )
        val selections = mutableListOf<String>()
        compose.setContent {
            DashTheme {
                CurrentBoardingPointScreen(state, { selections += it }, {}, {}, {}, {}, {})
            }
        }
        val selector = compose.onNodeWithText(points.first().name)
        val resting = selector.captureToImage().asAndroidBitmap()
        selector.performTouchInput { down(center) }
        assertFalse(resting.sameAs(selector.captureToImage().asAndroidBitmap()))
        compose.runOnIdle { assertTrue(selections.isEmpty()) }

        selector.performTouchInput { cancel() }
        assertTrue(resting.sameAs(selector.captureToImage().asAndroidBitmap()))
        compose.runOnIdle { assertTrue(selections.isEmpty()) }

        selector.performTouchInput {
            down(center)
            up()
        }
        compose.onNodeWithText(points.last().name).assertIsDisplayed()
        compose.runOnIdle { assertTrue(selections.isEmpty()) }
        compose.onNodeWithText(points.last().name).performClick()
        compose.onNodeWithText(points.last().name).assertDoesNotExist()
        compose.runOnIdle { assertEquals(listOf(points.last().id), selections) }
    }

    @Test
    fun selectorRemainsAvailableWhileLocationIsPending() {
        val points = InitialBoardingPoints.configuration.boardingPoints
        val state = CurrentBoardingPointUiState(
            isLoadingConfiguration = true,
            currentBoardingPoint = points.first(),
            boardingPoints = points,
        )
        val selections = mutableListOf<String>()
        compose.setContent {
            DashTheme {
                CurrentBoardingPointScreen(state, { selections += it }, {}, {}, {}, {}, {})
            }
        }
        compose.onNodeWithText(points.first().name).performClick()
        compose.onNodeWithText(points.last().name).performClick()
        compose.runOnIdle { assertEquals(listOf(points.last().id), selections) }
    }

    @Test
    fun locationResponseUpdatesSelectionWithoutClosingOpenMenu() {
        val points = InitialBoardingPoints.configuration.boardingPoints
        val state = mutableStateOf(
            CurrentBoardingPointUiState(
                isLoadingConfiguration = true,
                currentBoardingPoint = points.first(),
                boardingPoints = points,
            ),
        )
        val selections = mutableListOf<String>()
        compose.setContent {
            DashTheme {
                CurrentBoardingPointScreen(state.value, { selections += it }, {}, {}, {}, {}, {})
            }
        }
        compose.onNodeWithText(points.first().name).performClick()
        compose.onNode(hasText(points.first().name) and isSelected()).assertIsDisplayed()
        compose.runOnIdle {
            state.value = state.value.copy(isLoadingConfiguration = false, currentBoardingPoint = points.last())
        }
        compose.onNode(hasText(points.last().name) and isSelected()).assertIsDisplayed()
        compose.onNodeWithText(points.first().name).performClick()
        compose.runOnIdle { assertEquals(listOf(points.first().id), selections) }
    }

    @Test
    fun currentPointBackgroundAndBackDismissWithoutSelecting() {
        val points = InitialBoardingPoints.configuration.boardingPoints
        val empty = points.last().copy(id = "empty", name = "노선 없음", routes = emptyMap())
        val state = CurrentBoardingPointUiState(
            isLoadingConfiguration = false,
            currentBoardingPoint = points.first(),
            boardingPoints = points + empty,
        )
        compose.setContent {
            DashTheme {
                CurrentBoardingPointScreen(state, { error("Unexpected selection") }, {}, {}, {}, {}, {})
            }
        }
        fun open() {
            compose.onNodeWithText(points.first().name).performClick()
            compose.onNodeWithText(points.last().name).assertIsDisplayed()
            compose.onNodeWithText(empty.name).assertDoesNotExist()
        }
        open()
        compose.onNode(hasText(points.first().name) and isSelected()).performClick()
        compose.onNodeWithText(points.last().name).assertDoesNotExist()
        open()
        compose.onNodeWithContentDescription("탑승 지점 선택 닫기").performTouchInput {
            click(Offset(width * 0.9f, height * 0.8f))
        }
        compose.onNodeWithText(points.last().name).assertDoesNotExist()
        open()
        Espresso.pressBack()
        compose.onNodeWithText(points.last().name).assertDoesNotExist()
    }
}
