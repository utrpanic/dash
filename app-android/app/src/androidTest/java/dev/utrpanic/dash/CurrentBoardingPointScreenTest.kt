package dev.utrpanic.dash

import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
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
    fun selectorShowsFeedbackDuringTouchAndOnlySelectsOnRelease() {
        val points = InitialBoardingPoints.configuration.boardingPoints
        val state = CurrentBoardingPointUiState(
            isLoadingConfiguration = false,
            currentBoardingPoint = points.first(),
            boardingPoints = points,
        )
        var selections = 0
        compose.setContent {
            DashTheme {
                CurrentBoardingPointScreen(state, { selections++ }, {}, {}, {}, {}, {})
            }
        }
        val selector = compose.onNodeWithText(points.first().name)
        val resting = selector.captureToImage().asAndroidBitmap()
        selector.performTouchInput { down(center) }
        assertFalse(resting.sameAs(selector.captureToImage().asAndroidBitmap()))
        compose.runOnIdle { assertEquals(0, selections) }

        selector.performTouchInput { cancel() }
        assertTrue(resting.sameAs(selector.captureToImage().asAndroidBitmap()))
        compose.runOnIdle { assertEquals(0, selections) }

        selector.performTouchInput {
            down(center)
            up()
        }
        assertTrue(resting.sameAs(selector.captureToImage().asAndroidBitmap()))
        compose.runOnIdle { assertEquals(1, selections) }
    }
}
